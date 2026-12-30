package com.zenkit.video.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.video.domain.VideoFolder
import com.zenkit.video.domain.VideoFolderGrouper
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.VideoPreferences
import com.zenkit.video.domain.VideoRepository
import com.zenkit.video.domain.VideoSort
import com.zenkit.video.domain.VideoSorter
import com.zenkit.video.domain.VideoTimeline
import com.zenkit.video.domain.gesture.GestureMath
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.PlaybackHistory
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.ResumePolicy
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleFontScale
import com.zenkit.video.domain.subtitle.SubtitleOffset
import com.zenkit.video.domain.subtitle.SubtitleOutline
import com.zenkit.video.domain.subtitle.SubtitleParser
import com.zenkit.video.domain.subtitle.SubtitleTextColor
import com.zenkit.video.playback.PlaybackPhase
import com.zenkit.video.playback.PlayerSnapshot
import com.zenkit.video.playback.VideoPlayer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlin.math.abs

/**
 * 视频库与播放器的唯一 ViewModel：
 * - 扫描与分组（全部 / 目录 / 最近 / 搜索）
 * - 把播放内核快照合并进界面状态，处理新视频的续播、字幕加载与播放历史落盘
 * - 持有倍速设置（跨视频保留并持久化）
 *
 * 构造参数可注入 IO 调度器 / 时钟 / 时区 / 外部协程作用域，便于 JVM 单测同步驱动。
 */
class VideoViewModel(
    private val repository: VideoRepository,
    private val preferences: VideoPreferences,
    private val player: VideoPlayer,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    scope: CoroutineScope? = null,
) : ViewModel() {

    private val workScope: CoroutineScope = scope ?: viewModelScope

    private val initialHistory: List<HistoryEntry> =
        PlaybackHistory.sortRecent(runCatching { preferences.loadHistory() }.getOrDefault(emptyList()))

    private var playbackSpeed: Float =
        PlaybackSpeed.sanitize(runCatching { preferences.loadPlaybackSpeed() }.getOrDefault(PlaybackSpeed.DEFAULT))

    private val initialRepeatMode: RepeatMode =
        runCatching { preferences.loadRepeatMode() }.getOrDefault(RepeatMode.DEFAULT)

    private var subtitleFontScale: SubtitleFontScale =
        runCatching { preferences.loadSubtitleScale() }.getOrDefault(SubtitleFontScale.DEFAULT)

    private var subtitleTextColor: SubtitleTextColor =
        runCatching { preferences.loadSubtitleTextColor() }.getOrDefault(SubtitleTextColor.DEFAULT)

    private var subtitleBackground: SubtitleBackground =
        runCatching { preferences.loadSubtitleBackground() }.getOrDefault(SubtitleBackground.DEFAULT)

    private var subtitleOutline: SubtitleOutline =
        runCatching { preferences.loadSubtitleOutline() }.getOrDefault(SubtitleOutline.DEFAULT)

    private var scaleMode: VideoScaleMode =
        runCatching { preferences.loadScaleMode() }.getOrDefault(VideoScaleMode.DEFAULT)

    /** 长按临时倍速是否生效；生效时松开要恢复 [playbackSpeed]。 */
    private var boostActive: Boolean = false

    private val initialSort: VideoSort =
        runCatching { preferences.loadSort() }.getOrDefault(VideoSort.DEFAULT)

    /** 首次进入播放器时显示手势引导；用户关闭后持久化，后续不再显示。 */
    private val initialGestureGuide: Boolean =
        !runCatching { preferences.loadGestureGuideSeen() }.getOrDefault(false)

    private val _state = MutableStateFlow(
        VideoUiState(history = initialHistory, sort = initialSort, showGestureGuide = initialGestureGuide),
    )
    val state: StateFlow<VideoUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var subtitleJob: Job? = null

    /** 已经为哪个视频做过「续播 / 字幕」初始化。 */
    private var appliedVideoId: Long = -1L

    /** 已经为哪个视频记录过「看完」历史，避免连续 ENDED 快照重复写入。 */
    private var finishedRecordedForId: Long = -1L

    /** 上次持久化播放位置对应的视频与位置（用于节流）。 */
    private var lastPersistedId: Long = -1L
    private var lastPersistedPos: Long = 0L

    /** 是否正在等待外部界面（系统文件选择器等）返回；期间切后台不暂停播放。 */
    private var externalPickerOpen: Boolean = false

    /** 当前视频已选中的内嵌字幕轨 id；切换视频 / 退出播放器时重置。 */
    private var embeddedTrackId: String? = null

    private val playerListener: (PlayerSnapshot) -> Unit = { onPlayerSnapshot(it) }

    init {
        player.addListener(playerListener)
        // 恢复上次选择的循环模式（默认顺序播放无需下发，内核初始即为 OFF）
        if (initialRepeatMode != RepeatMode.DEFAULT) {
            runCatching { player.setRepeatMode(initialRepeatMode) }
        }
    }

    // ---------- 扫描与浏览 ----------

    /** 权限就绪或手动刷新时调用：重新扫描本地视频并重算分组。 */
    fun refresh() {
        loadJob?.cancel()
        _state.update { it.copy(loading = true) }
        loadJob = workScope.launch {
            val items = runCatching { withContext(io) { repository.loadVideos() } }.getOrNull()
            _state.update { s ->
                if (items == null) {
                    s.copy(loading = false, scanned = true, error = s.error ?: ERROR_LOAD_VIDEOS)
                } else {
                    s.copy(
                        loading = false,
                        scanned = true,
                        videos = items,
                        sections = VideoTimeline.group(items, zone, clock()),
                        folders = VideoFolderGrouper.group(items),
                        recent = recentOf(items, s.history),
                        folderVideos = s.folderOpen?.let { route ->
                            VideoSorter.sort(VideoFolderGrouper.videosIn(items, route.folderKey), s.sort)
                        } ?: emptyList(),
                    )
                }
            }
        }
    }

    fun selectTab(tab: VideoTab) {
        if (_state.value.tab == tab && _state.value.folderOpen == null) return
        _state.update { it.copy(tab = tab, folderOpen = null, folderVideos = emptyList()) }
    }

    fun toggleSearch() {
        _state.update { s ->
            if (s.searchActive) s.copy(searchActive = false, query = "") else s.copy(searchActive = true)
        }
    }

    fun closeSearch() {
        _state.update { it.copy(searchActive = false, query = "") }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun openFolder(folder: VideoFolder) {
        _state.update { s ->
            s.copy(
                folderOpen = FolderRoute(folder.key, folder.name),
                folderVideos = VideoSorter.sort(VideoFolderGrouper.videosIn(s.videos, folder.key), s.sort),
            )
        }
    }

    fun closeFolder() {
        _state.update { it.copy(folderOpen = null, folderVideos = emptyList()) }
    }

    /** 切换视频库排序方式并持久化；当前打开的目录详情列表同步重排。 */
    fun setSort(sort: VideoSort) {
        if (_state.value.sort == sort) return
        _state.update { s ->
            s.copy(
                sort = sort,
                folderVideos = s.folderOpen?.let { route ->
                    VideoSorter.sort(VideoFolderGrouper.videosIn(s.videos, route.folderKey), sort)
                } ?: emptyList(),
            )
        }
        runCatching { preferences.saveSort(sort) }
    }

    /** 关闭首次进入播放器的手势引导层并记住已读状态。 */
    fun dismissGestureGuide() {
        if (!_state.value.showGestureGuide) return
        _state.update { it.copy(showGestureGuide = false) }
        runCatching { preferences.saveGestureGuideSeen(true) }
    }

    // ---------- 播放器 ----------

    /**
     * 以 [queue] 为播放队列、从 [startVideoId] 对应项开始播放。
     * 播放内核会同步回调首帧快照，续播位置与字幕在快照处理里统一完成。
     */
    fun openPlayer(queue: List<VideoItem>, startVideoId: Long) {
        if (queue.isEmpty()) return
        val index = queue.indexOfFirst { it.id == startVideoId }.let { if (it < 0) 0 else it }
        appliedVideoId = -1L
        boostActive = false
        player.play(queue, index, playbackSpeed)
    }

    fun closePlayer() {
        if (_state.value.player == null) return
        persistCurrentPosition()
        subtitleJob?.cancel()
        appliedVideoId = -1L
        finishedRecordedForId = -1L
        boostActive = false
        embeddedTrackId = null
        _state.update { it.copy(player = null) }
        player.stop()
    }

    fun togglePlayPause() {
        val route = _state.value.player ?: return
        if (route.phase == PlaybackPhase.ENDED) {
            // 播完后再点播放：内核会从头重播，重置看完标记与节流起点
            finishedRecordedForId = -1L
            lastPersistedId = route.currentVideo?.id ?: -1L
            lastPersistedPos = 0L
        }
        player.togglePlayPause()
    }

    fun next() {
        if (_state.value.player == null) return
        player.next()
    }

    fun previous() {
        if (_state.value.player == null) return
        player.previous()
    }

    /** 跳到队列第 [index] 项；点当前项等同从头重播。 */
    fun selectQueueItem(index: Int) {
        val route = _state.value.player ?: return
        if (index !in route.queue.indices) return
        if (index == route.index) {
            restartCurrent()
        } else {
            player.jumpTo(index)
        }
    }

    fun seekTo(positionMs: Long) {
        val route = _state.value.player ?: return
        if (!route.hasQueue) return
        val target = ResumePolicy.clampPosition(positionMs, route.durationMs)
        if (route.phase == PlaybackPhase.ENDED) finishedRecordedForId = -1L
        player.seekTo(target)
    }

    fun seekBy(deltaMs: Long) {
        if (_state.value.player == null) return
        player.seekBy(deltaMs)
    }

    /** 从头重播当前视频，并收起续播提示。 */
    fun restartCurrent() {
        val route = _state.value.player ?: return
        if (!route.hasQueue) return
        finishedRecordedForId = -1L
        lastPersistedId = route.currentVideo?.id ?: -1L
        lastPersistedPos = 0L
        player.seekTo(0L)
        _state.update { s -> s.copy(player = s.player?.copy(resumeFromMs = 0L)) }
    }

    fun dismissResumeHint() {
        _state.update { s ->
            val route = s.player ?: return@update s
            if (route.resumeFromMs == 0L) s else s.copy(player = route.copy(resumeFromMs = 0L))
        }
    }

    /** 设置倍速：吸附到最近档位，应用到当前播放并持久化（下一次打开视频沿用）。 */
    fun setSpeed(speed: Float) {
        val sanitized = PlaybackSpeed.sanitize(speed)
        playbackSpeed = sanitized
        runCatching { preferences.savePlaybackSpeed(sanitized) }
        player.setSpeed(sanitized)
    }

    /** 在 顺序播放 → 列表循环 → 单曲循环 间切换，并持久化以便下次启动沿用。 */
    fun cycleRepeat() {
        val current = _state.value.player?.repeatMode ?: player.snapshot.repeatMode
        val next = current.next()
        player.setRepeatMode(next)
        runCatching { preferences.saveRepeatMode(next) }
    }

    /** 长按屏幕临时切到 2× 倍速（不修改并持久化用户倍速设置）。 */
    fun startBoostSpeed() {
        val route = _state.value.player ?: return
        if (route.error != null || route.speed >= GestureMath.BOOST_SPEED) return
        boostActive = true
        player.setSpeed(GestureMath.BOOST_SPEED)
    }

    /** 松开长按：恢复用户设置的倍速。 */
    fun stopBoostSpeed() {
        if (!boostActive) return
        boostActive = false
        player.setSpeed(playbackSpeed)
    }

    /** 切换画面比例模式（原始 → 裁剪 → 铺满）并持久化。 */
    fun cycleScaleMode() {
        setScaleMode(scaleMode.next())
    }

    fun setScaleMode(mode: VideoScaleMode) {
        scaleMode = mode
        runCatching { preferences.saveScaleMode(mode) }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(scaleMode = mode))
        }
    }

    // ---------- 字幕 ----------

    fun toggleSubtitle() {
        if (_state.value.player == null) return
        if (embeddedTrackId != null) {
            selectEmbeddedTrack(null)
            return
        }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(subtitle = route.subtitle.copy(visible = !route.subtitle.visible)))
        }
    }

    fun clearSubtitle() {
        val route = _state.value.player ?: return
        if (!route.subtitle.hasTrack && route.subtitle.fileName == null && !route.subtitle.loading &&
            embeddedTrackId == null
        ) {
            return
        }
        subtitleJob?.cancel()
        deactivateEmbeddedTrack()
        setSubtitleState(SubtitleState())
    }

    /** 当前视频已加载的外挂字幕轨之间切换；未知轨道忽略，切换后自动显示字幕并关闭内嵌字幕。 */
    fun selectSubtitleTrack(trackId: String) {
        val route = _state.value.player ?: return
        val subtitle = route.subtitle
        if (subtitle.tracks.none { it.id == trackId }) return
        if (subtitle.selectedId == trackId && subtitle.visible && embeddedTrackId == null) return
        deactivateEmbeddedTrack()
        _state.update { s ->
            val current = s.player ?: return@update s
            s.copy(
                player = current.copy(
                    subtitle = current.subtitle.copy(selectedId = trackId, visible = true),
                    selectedEmbeddedTrackId = null,
                    embeddedCue = null,
                ),
            )
        }
    }

    /**
     * 选择视频容器的内嵌字幕轨（[trackId] 为 null 时关闭内嵌字幕并恢复外挂字幕显示）。
     * 未知轨道忽略。
     */
    fun selectEmbeddedTrack(trackId: String?) {
        val route = _state.value.player ?: return
        if (trackId != null && route.embeddedTracks.none { it.id == trackId }) return
        if (embeddedTrackId == trackId) return
        embeddedTrackId = trackId
        runCatching { player.selectEmbeddedTrack(trackId) }
        _state.update { s ->
            val current = s.player ?: return@update s
            s.copy(
                player = current.copy(
                    selectedEmbeddedTrackId = trackId,
                    embeddedCue = if (trackId == null) null else current.embeddedCue,
                    subtitle = if (trackId != null) {
                        current.subtitle.copy(visible = false)
                    } else {
                        current.subtitle.copy(visible = current.subtitle.hasTrack)
                    },
                ),
            )
        }
    }

    private fun deactivateEmbeddedTrack() {
        if (embeddedTrackId == null) return
        embeddedTrackId = null
        runCatching { player.selectEmbeddedTrack(null) }
    }

    /** 手动选择字幕文件（系统文件选择器返回的 content URI）：已有外挂轨时追加并选中新轨。 */
    fun loadSubtitleFromUri(uri: String, displayName: String) {
        val route = _state.value.player ?: return
        val video = route.currentVideo ?: return
        val previous = route.subtitle
        subtitleJob?.cancel()
        setSubtitleState(previous.copy(loading = true))
        subtitleJob = workScope.launch {
            val text = runCatching { withContext(io) { repository.loadSubtitleText(uri) } }.getOrNull()
            if (_state.value.player?.currentVideo?.id != video.id) return@launch
            if (text == null) {
                setSubtitleState(previous.copy(loading = false))
                _state.update { it.copy(error = ERROR_SUBTITLE_DECODE) }
                return@launch
            }
            val cues = runCatching { SubtitleParser.parse(text, displayName) }.getOrDefault(emptyList())
            if (cues.isEmpty()) {
                setSubtitleState(previous.copy(loading = false))
                _state.update { it.copy(error = ERROR_SUBTITLE_EMPTY) }
            } else {
                val track = SubtitleTrackInfo(id = uri, fileName = displayName, cues = cues, autoDetected = false)
                val tracks = previous.tracks.filterNot { it.id == uri } + track
                deactivateEmbeddedTrack()
                setSubtitleState(
                    SubtitleState(
                        tracks = tracks,
                        selectedId = uri,
                        visible = true,
                        offsetMs = previous.offsetMs,
                    ),
                )
            }
        }
    }

    /**
     * 重新尝试自动匹配当前视频的外挂字幕。
     * 典型场景：Android 11+ 上 .vtt / .ass 等非媒体字幕文件在未授予「所有文件访问权限」时对应用不可见，
     * 用户从系统设置授权返回后调用本方法重新扫描；已有字幕（自动或手动）时不覆盖。
     */
    fun retryAutoSubtitle() {
        val route = _state.value.player ?: return
        if (route.subtitle.hasTrack || route.subtitle.loading) return
        val video = route.currentVideo ?: return
        startAutoSubtitle(video)
    }

    private fun startAutoSubtitle(video: VideoItem) {
        subtitleJob?.cancel()
        subtitleJob = workScope.launch {
            val tracks = runCatching {
                withContext(io) {
                    repository.findSidecarSubtitles(video).mapNotNull { file ->
                        val text = repository.loadSubtitleText(file.uri) ?: return@mapNotNull null
                        val cues = runCatching { SubtitleParser.parse(text, file.displayName) }
                            .getOrDefault(emptyList())
                        if (cues.isEmpty()) {
                            null
                        } else {
                            SubtitleTrackInfo(
                                id = file.uri,
                                fileName = file.displayName,
                                cues = cues,
                                autoDetected = true,
                            )
                        }
                    }.distinctBy { it.id }
                }
            }.getOrNull().orEmpty()
            if (_state.value.player?.currentVideo?.id != video.id) return@launch
            setSubtitleState(
                if (tracks.isEmpty()) {
                    SubtitleState()
                } else {
                    SubtitleState(tracks = tracks, selectedId = tracks.first().id, visible = true)
                },
            )
        }
    }

    private fun setSubtitleState(subtitle: SubtitleState) {
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(
                player = route.copy(
                    subtitle = subtitle,
                    selectedEmbeddedTrackId = embeddedTrackId,
                    embeddedCue = if (embeddedTrackId == null) null else route.embeddedCue,
                ),
            )
        }
    }

    /** 调整字幕时间偏移（[steps] 个 0.5 秒步进：正数延后、负数提前）；没有字幕时忽略。 */
    fun shiftSubtitleOffset(steps: Int) {
        _state.update { s ->
            val route = s.player ?: return@update s
            val subtitle = route.subtitle
            if (!subtitle.hasTrack) return@update s
            s.copy(
                player = route.copy(
                    subtitle = subtitle.copy(offsetMs = SubtitleOffset.shift(subtitle.offsetMs, steps)),
                ),
            )
        }
    }

    /** 字幕时间偏移归零。 */
    fun resetSubtitleOffset() {
        _state.update { s ->
            val route = s.player ?: return@update s
            val subtitle = route.subtitle
            if (!subtitle.hasTrack || subtitle.offsetMs == SubtitleOffset.DEFAULT_MS) return@update s
            s.copy(player = route.copy(subtitle = subtitle.copy(offsetMs = SubtitleOffset.DEFAULT_MS)))
        }
    }

    // ---------- 历史与位置持久化 ----------

    /** 设置字幕字号档位（小 / 标准 / 大）并持久化；播放中立即应用到字幕叠加层。 */
    fun setSubtitleScale(scale: SubtitleFontScale) {
        if (subtitleFontScale == scale) return
        subtitleFontScale = scale
        runCatching { preferences.saveSubtitleScale(scale) }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(subtitleFontScale = scale))
        }
    }

    /** 按 小 → 标准 → 大 循环切换字幕字号。 */
    fun cycleSubtitleScale() {
        setSubtitleScale(subtitleFontScale.next())
    }

    /** 设置字幕文字颜色并持久化；播放中立即应用到字幕叠加层。 */
    fun setSubtitleTextColor(color: SubtitleTextColor) {
        if (subtitleTextColor == color) return
        subtitleTextColor = color
        runCatching { preferences.saveSubtitleTextColor(color) }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(subtitleTextColor = color))
        }
    }

    /** 设置字幕背景底色并持久化；播放中立即应用到字幕叠加层。 */
    fun setSubtitleBackground(background: SubtitleBackground) {
        if (subtitleBackground == background) return
        subtitleBackground = background
        runCatching { preferences.saveSubtitleBackground(background) }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(subtitleBackground = background))
        }
    }

    /** 设置字幕描边并持久化；播放中立即应用到字幕叠加层。 */
    fun setSubtitleOutline(outline: SubtitleOutline) {
        if (subtitleOutline == outline) return
        subtitleOutline = outline
        runCatching { preferences.saveSubtitleOutline(outline) }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(subtitleOutline = outline))
        }
    }

    /** 播放器每秒（或每次刷新位置）调用：节流写入播放历史，便于中断后续播。 */
    fun onPositionTick(positionMs: Long) {
        val route = _state.value.player ?: return
        val video = route.currentVideo ?: return
        if (route.error != null || route.phase == PlaybackPhase.IDLE || route.phase == PlaybackPhase.ENDED) return
        val pos = positionMs.coerceAtLeast(0L)
        if (pos <= 0L) return
        val sameVideo = lastPersistedId == video.id
        if (sameVideo && abs(pos - lastPersistedPos) < PERSIST_STEP_MS) return
        recordPosition(video, pos, route.durationMs)
    }

    /** 应用退到后台 / 画中画：立刻保存当前位置；播放继续由前台服务与通知栏控制（不暂停）。 */
    fun onAppBackgrounded() {
        if (externalPickerOpen) return
        if (_state.value.player == null) return
        persistCurrentPosition()
    }

    /** 系统文件选择器即将打开：期间不把 onStop 当作退到后台。 */
    fun beginExternalPicker() {
        externalPickerOpen = true
    }

    /** 当前播放位置（毫秒），供播放界面定时刷新进度与字幕。 */
    fun currentPositionMs(): Long = player.currentPositionMs().coerceAtLeast(0L)

    /** 提示条已展示后清除错误文案。 */
    fun consumeError() {
        _state.update { it.copy(error = null) }
    }

    /** 系统文件选择器已返回（无论是否选中文件）。 */
    fun endExternalPicker() {
        externalPickerOpen = false
    }

    private fun persistCurrentPosition() {
        val route = _state.value.player ?: return
        val video = route.currentVideo ?: return
        if (route.phase == PlaybackPhase.ENDED) {
            recordFinished(video, route.durationMs)
            return
        }
        if (route.error != null) return
        val pos = player.currentPositionMs().coerceAtLeast(0L)
        if (pos <= 0L) return
        recordPosition(video, pos, route.durationMs)
    }

    private fun recordPosition(video: VideoItem, positionMs: Long, durationMs: Long) {
        val duration = durationMs.coerceAtLeast(0L)
        val pos = ResumePolicy.clampPosition(positionMs, duration)
        lastPersistedId = video.id
        lastPersistedPos = pos
        recordHistory(video, pos, duration)
    }

    private fun recordFinished(video: VideoItem, durationMs: Long) {
        if (finishedRecordedForId == video.id) return
        val duration = (if (durationMs > 0L) durationMs else video.durationMs).coerceAtLeast(0L)
        finishedRecordedForId = video.id
        lastPersistedId = video.id
        lastPersistedPos = duration
        recordHistory(video, duration, duration)
    }

    /** 清空全部播放历史（最近播放页与卡片进度条同步清空，下次打开视频从头播放）。 */
    fun clearHistory() {
        if (_state.value.history.isEmpty()) return
        applyHistory(emptyList())
    }

    /** 移除单个视频的播放历史记录；没有该记录时忽略。 */
    fun removeHistory(videoId: Long) {
        val current = _state.value.history
        if (current.none { it.videoId == videoId }) return
        applyHistory(PlaybackHistory.remove(current, videoId))
    }

    private fun applyHistory(history: List<HistoryEntry>) {
        _state.update { s ->
            s.copy(history = history, recent = recentOf(s.videos, history))
        }
        runCatching { preferences.saveHistory(history) }
    }

    private fun recordHistory(video: VideoItem, positionMs: Long, durationMs: Long) {
        val entry = HistoryEntry(
            videoId = video.id,
            title = video.displayTitle,
            positionMs = positionMs,
            durationMs = durationMs,
            playedAtMs = clock(),
        )
        val newHistory = PlaybackHistory.record(_state.value.history, entry)
        applyHistory(newHistory)
    }

    // ---------- 播放内核快照 ----------

    private fun onPlayerSnapshot(snapshot: PlayerSnapshot) {
        if (!snapshot.hasQueue) {
            // 内核被清空（stop）：若界面仍认为在播放则收起播放器
            if (_state.value.player != null) _state.update { it.copy(player = null) }
            appliedVideoId = -1L
            embeddedTrackId = null
            return
        }
        val video = snapshot.currentVideo ?: return
        val prev = _state.value.player
        val sameAsPrev = prev?.currentVideo?.id == video.id
        val isNewVideo = video.id != appliedVideoId
        var resumeFromMs = if (sameAsPrev) prev.resumeFromMs else 0L
        var subtitle = if (sameAsPrev) prev.subtitle else SubtitleState()

        if (isNewVideo) {
            appliedVideoId = video.id
            finishedRecordedForId = -1L
            subtitleJob?.cancel()
            embeddedTrackId = null
            val saved = PlaybackHistory.find(_state.value.history, video.id)
            val resume = if (saved != null) ResumePolicy.resumePosition(saved.positionMs, saved.durationMs) else 0L
            resumeFromMs = resume
            lastPersistedId = video.id
            lastPersistedPos = resume
            subtitle = SubtitleState(loading = true)
            // 先让内核跳到续播位置，再更新界面（此刻 ExoPlayer 已切到目标媒体项）
            if (resume > 0L) player.seekTo(resume)
        }

        val route = PlayerRoute(
            queue = snapshot.queue,
            index = snapshot.index,
            isPlaying = snapshot.isPlaying,
            phase = snapshot.phase,
            durationMs = snapshot.durationMs,
            speed = snapshot.speed,
            repeatMode = snapshot.repeatMode,
            videoAspect = snapshot.videoAspect,
            error = snapshot.error,
            resumeFromMs = resumeFromMs,
            subtitle = subtitle,
            scaleMode = scaleMode,
            subtitleFontScale = subtitleFontScale,
            subtitleTextColor = subtitleTextColor,
            subtitleBackground = subtitleBackground,
            subtitleOutline = subtitleOutline,
            embeddedTracks = snapshot.embeddedTracks,
            selectedEmbeddedTrackId = embeddedTrackId,
            embeddedCue = if (embeddedTrackId != null) snapshot.embeddedCue else null,
        )
        _state.update { it.copy(player = route) }

        if (isNewVideo) startAutoSubtitle(video)
        if (snapshot.phase == PlaybackPhase.ENDED) recordFinished(video, snapshot.durationMs)
    }

    override fun onCleared() {
        player.removeListener(playerListener)
        loadJob?.cancel()
        subtitleJob?.cancel()
    }

    companion object {
        const val ERROR_LOAD_VIDEOS = "读取视频失败，请稍后重试"
        const val ERROR_SUBTITLE_DECODE = "无法读取字幕文件或无法识别字幕编码（支持 UTF-8 / UTF-16 / GBK）"
        const val ERROR_SUBTITLE_EMPTY = "未在文件中识别到字幕内容（支持 SRT / VTT / ASS）"

        /** 播放位置每变化至少 1 秒才写一次历史。 */
        const val PERSIST_STEP_MS = 1_000L
    }
}
