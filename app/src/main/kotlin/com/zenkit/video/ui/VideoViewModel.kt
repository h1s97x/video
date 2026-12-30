package com.zenkit.video.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.video.domain.FolderLockPolicy
import com.zenkit.video.domain.RenameCheck
import com.zenkit.video.domain.VideoEditOutcome
import com.zenkit.video.domain.VideoFolder
import com.zenkit.video.domain.VideoFolderGrouper
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.VideoPreferences
import com.zenkit.video.domain.VideoRename
import com.zenkit.video.domain.VideoRepository
import com.zenkit.video.domain.VideoSort
import com.zenkit.video.domain.VideoSorter
import com.zenkit.video.domain.VideoTimeline
import com.zenkit.video.domain.VideoTitles
import com.zenkit.video.domain.gesture.GestureMath
import com.zenkit.video.domain.playback.AbLoopMark
import com.zenkit.video.domain.playback.AbLoopPolicy
import com.zenkit.video.domain.playback.AbLoopState
import com.zenkit.video.domain.playback.FrameStepPolicy
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.PlaybackHistory
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.ResumePolicy
import com.zenkit.video.domain.playback.SleepTimerOption
import com.zenkit.video.domain.playback.SleepTimerPolicy
import com.zenkit.video.domain.playback.SleepTimerState
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleCue
import com.zenkit.video.domain.subtitle.SubtitleFile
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

    /** 目录加锁记录：目录 key → 密码记录（`盐:摘要`）；[VideoUiState.lockedFolderKeys] 始终与其 key 集合一致。 */
    private val folderLocks: LinkedHashMap<Long, String> =
        LinkedHashMap(runCatching { preferences.loadFolderLocks() }.getOrDefault(emptyMap()))

    /** 最近一次扫描到的完整视频列表（含已加锁目录内的视频），上锁 / 解锁后据此重算界面可见列表。 */
    private var allVideos: List<VideoItem> = emptyList()

    private val _state = MutableStateFlow(
        VideoUiState(
            history = initialHistory,
            sort = initialSort,
            lockedFolderKeys = folderLocks.keys.toSet(),
            showGestureGuide = initialGestureGuide,
        ),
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

    /** 睡眠定时状态（与 [PlayerRoute.sleepTimer] 保持一致）；退出播放器 / 内核清空时收起。 */
    private var sleepTimer: SleepTimerState = SleepTimerState.NONE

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
        _state.update { it.copy(loading = true, selectionMode = false, selectedVideoIds = emptySet()) }
        loadJob = workScope.launch {
            val items = runCatching { withContext(io) { repository.loadVideos() } }.getOrNull()
            _state.update { s ->
                if (items == null) {
                    s.copy(loading = false, scanned = true, error = s.error ?: ERROR_LOAD_VIDEOS)
                } else {
                    allVideos = items
                    rebuildLibrary(s.copy(loading = false, scanned = true), items)
                }
            }
        }
    }

    /**
     * 用完整扫描列表 [all] 重算界面可见状态：
     * 已加锁且本次会话未解锁的目录从全部 / 搜索 / 最近 / 播放队列隐藏；
     * 目录列表仍保留全部目录（含已加锁，界面显示锁标记并提示输入密码）。
     */
    private fun rebuildLibrary(
        s: VideoUiState,
        all: List<VideoItem>,
        history: List<HistoryEntry> = s.history,
    ): VideoUiState {
        val hidden = s.lockedFolderKeys - s.unlockedFolderKeys
        val visible = all.filter { VideoFolderGrouper.folderKey(it) !in hidden }
        return s.copy(
            videos = visible,
            sections = VideoTimeline.group(visible, zone, clock()),
            folders = VideoFolderGrouper.group(all),
            recent = recentOf(visible, history),
            folderVideos = s.folderOpen?.let { route ->
                VideoSorter.sort(VideoFolderGrouper.videosIn(all, route.folderKey), s.sort)
            } ?: emptyList(),
        )
    }

    fun selectTab(tab: VideoTab) {
        if (_state.value.tab == tab && _state.value.folderOpen == null) return
        _state.update { s ->
            rebuildLibrary(
                s.copy(
                    tab = tab,
                    folderOpen = null,
                    folderVideos = emptyList(),
                    selectionMode = false,
                    selectedVideoIds = emptySet(),
                    // 离开目录详情即重新上锁：解锁只在本次目录浏览期间有效
                    unlockedFolderKeys = emptySet(),
                ),
                allVideos,
            )
        }
    }

    fun toggleSearch() {
        _state.update { s ->
            if (s.searchActive) {
                s.copy(searchActive = false, query = "", selectionMode = false, selectedVideoIds = emptySet())
            } else {
                s.copy(searchActive = true, selectionMode = false, selectedVideoIds = emptySet())
            }
        }
    }

    fun closeSearch() {
        _state.update { it.copy(searchActive = false, query = "", selectionMode = false, selectedVideoIds = emptySet()) }
    }

    fun setQuery(query: String) {
        _state.update { s ->
            if (s.query == query) s else s.copy(query = query, selectionMode = false, selectedVideoIds = emptySet())
        }
    }

    /** 打开目录详情；目录已加锁且本次会话尚未解锁时不进入，改为弹出访问密码对话框。 */
    fun openFolder(folder: VideoFolder) {
        val s = _state.value
        if (folder.key in s.hiddenFolderKeys) {
            _state.update {
                it.copy(folderPinPrompt = FolderPinPrompt(folder.key, folder.name, FolderPinMode.UNLOCK))
            }
            return
        }
        openFolderDetail(folder.key, folder.name)
    }

    private fun openFolderDetail(folderKey: Long, folderName: String) {
        _state.update { s ->
            s.copy(
                folderOpen = FolderRoute(folderKey, folderName),
                folderVideos = VideoSorter.sort(VideoFolderGrouper.videosIn(allVideos, folderKey), s.sort),
                selectionMode = false,
                selectedVideoIds = emptySet(),
            )
        }
    }

    /** 关闭目录详情并重新上锁本次会话解锁过的目录。 */
    fun closeFolder() {
        _state.update { s ->
            rebuildLibrary(
                s.copy(
                    folderOpen = null,
                    folderVideos = emptyList(),
                    selectionMode = false,
                    selectedVideoIds = emptySet(),
                    unlockedFolderKeys = emptySet(),
                ),
                allVideos,
            )
        }
    }

    /** 切换视频库排序方式并持久化；当前打开的目录详情列表同步重排。 */
    fun setSort(sort: VideoSort) {
        if (_state.value.sort == sort) return
        _state.update { s ->
            s.copy(
                sort = sort,
                folderVideos = s.folderOpen?.let { route ->
                    VideoSorter.sort(VideoFolderGrouper.videosIn(allVideos, route.folderKey), sort)
                } ?: emptyList(),
            )
        }
        runCatching { preferences.saveSort(sort) }
    }

    // ---------- 目录单独加锁（PIN） ----------

    /** 关闭目录访问密码对话框；不改变解锁状态。 */
    fun cancelFolderPin() {
        if (_state.value.folderPinPrompt == null) return
        _state.update { it.copy(folderPinPrompt = null) }
    }

    /** 为当前打开的目录设置访问密码：仅在目录详情内、且该目录尚未加锁时弹窗。 */
    fun requestSetFolderPin() {
        val s = _state.value
        val route = s.folderOpen ?: return
        if (route.folderKey in s.lockedFolderKeys) return
        _state.update {
            it.copy(folderPinPrompt = FolderPinPrompt(route.folderKey, route.name, FolderPinMode.SET_LOCK))
        }
    }

    /**
     * 提交目录访问密码。
     * - 解锁模式：校验通过后把目录记入本次会话已解锁并进入目录详情，密码错误时在对话框内提示；
     * - 设锁模式：要求 4 位数字且 [confirmPin] 与 [pin] 一致，保存新盐摘要并保持本次会话解锁。
     */
    fun submitFolderPin(pin: String, confirmPin: String = pin) {
        val prompt = _state.value.folderPinPrompt ?: return
        when (prompt.mode) {
            FolderPinMode.UNLOCK -> submitUnlockPin(prompt, pin)
            FolderPinMode.SET_LOCK -> submitSetFolderPin(prompt, pin, confirmPin)
        }
    }

    private fun submitUnlockPin(prompt: FolderPinPrompt, pin: String) {
        val record = folderLocks[prompt.folderKey]
        if (record != null && !FolderLockPolicy.verify(pin, record)) {
            updateFolderPinError(prompt, ERROR_FOLDER_PIN_WRONG)
            return
        }
        _state.update { s ->
            rebuildLibrary(
                s.copy(
                    folderPinPrompt = null,
                    unlockedFolderKeys = if (record != null) s.unlockedFolderKeys + prompt.folderKey else s.unlockedFolderKeys,
                ),
                allVideos,
            )
        }
        openFolderDetail(prompt.folderKey, prompt.folderName)
    }

    private fun submitSetFolderPin(prompt: FolderPinPrompt, pin: String, confirmPin: String) {
        if (!FolderLockPolicy.isValidPin(pin)) {
            updateFolderPinError(prompt, ERROR_FOLDER_PIN_FORMAT)
            return
        }
        if (pin != confirmPin) {
            updateFolderPinError(prompt, ERROR_FOLDER_PIN_MISMATCH)
            return
        }
        val record = FolderLockPolicy.create(pin)
        if (record == null) {
            updateFolderPinError(prompt, ERROR_FOLDER_PIN_FORMAT)
            return
        }
        folderLocks[prompt.folderKey] = record
        runCatching { preferences.saveFolderLocks(folderLocks.toMap()) }
        _state.update { s ->
            s.copy(
                folderPinPrompt = null,
                lockedFolderKeys = folderLocks.keys.toSet(),
                unlockedFolderKeys = s.unlockedFolderKeys + prompt.folderKey,
            )
        }
    }

    private fun updateFolderPinError(prompt: FolderPinPrompt, message: String) {
        _state.update { s ->
            val current = s.folderPinPrompt
            if (current == null || current.folderKey != prompt.folderKey || current.mode != prompt.mode) {
                s
            } else {
                s.copy(folderPinPrompt = prompt.copy(error = message))
            }
        }
    }

    /** 解除当前打开目录的加锁并清除密码记录；目录必须先处于已解锁状态（不能绕过密码直接解除）。 */
    fun removeFolderLock() {
        val s = _state.value
        val route = s.folderOpen ?: return
        if (route.folderKey !in s.lockedFolderKeys || route.folderKey !in s.unlockedFolderKeys) return
        folderLocks.remove(route.folderKey)
        runCatching { preferences.saveFolderLocks(folderLocks.toMap()) }
        _state.update { current ->
            rebuildLibrary(
                current.copy(
                    lockedFolderKeys = folderLocks.keys.toSet(),
                    unlockedFolderKeys = current.unlockedFolderKeys - route.folderKey,
                ),
                allVideos,
            )
        }
    }

    /** 关闭首次进入播放器的手势引导层并记住已读状态。 */
    fun dismissGestureGuide() {
        if (!_state.value.showGestureGuide) return
        _state.update { it.copy(showGestureGuide = false) }
        runCatching { preferences.saveGestureGuideSeen(true) }
    }

    // ---------- 视频库管理（多选 / 删除 / 重命名） ----------

    /** 进入多选管理；[videoId] 非空时同时选中该视频（长按卡片进入），为空时进入待选状态（顶栏管理按钮）。 */
    fun enterSelectionMode(videoId: Long? = null) {
        val state = _state.value
        if (state.videos.isEmpty() || state.pendingEdit != null) return
        if (videoId != null && state.videos.none { it.id == videoId }) return
        _state.update { s ->
            s.copy(
                selectionMode = true,
                selectedVideoIds = if (videoId == null) s.selectedVideoIds else s.selectedVideoIds + videoId,
            )
        }
    }

    /** 退出多选管理并清空选中的视频。 */
    fun exitSelectionMode() {
        val state = _state.value
        if (!state.selectionMode && state.selectedVideoIds.isEmpty()) return
        _state.update { it.copy(selectionMode = false, selectedVideoIds = emptySet()) }
    }

    /** 点击卡片切换选中状态；不在多选态时自动进入多选并选中该视频。 */
    fun toggleVideoSelection(videoId: Long) {
        val state = _state.value
        if (state.videos.none { it.id == videoId } || state.pendingEdit != null) return
        _state.update { s ->
            when {
                !s.selectionMode -> s.copy(selectionMode = true, selectedVideoIds = setOf(videoId))
                videoId in s.selectedVideoIds -> s.copy(selectedVideoIds = s.selectedVideoIds - videoId)
                else -> s.copy(selectedVideoIds = s.selectedVideoIds + videoId)
            }
        }
    }

    /** 全选 / 取消全选当前页面的视频列表（目录页签没有可多选视频时忽略）。 */
    fun toggleSelectAll() {
        _state.update { s ->
            if (!s.selectionMode) return@update s
            val candidateIds = s.selectionCandidates.map { it.id }.toSet()
            if (candidateIds.isEmpty()) return@update s
            val allSelected = candidateIds.all { it in s.selectedVideoIds }
            s.copy(selectedVideoIds = if (allSelected) emptySet() else candidateIds)
        }
    }

    /** 请求删除当前选中的视频：先弹确认对话框，确认后再请求系统删除。 */
    fun requestDeleteSelected() {
        val ids = _state.value.selectedVideoIds.toList()
        if (ids.isEmpty()) return
        requestDeleteVideos(ids)
    }

    /** 请求删除指定视频：仅打开确认对话框，不改动文件。 */
    fun requestDeleteVideos(ids: List<Long>) {
        val state = _state.value
        if (state.pendingEdit != null) return
        val valid = ids.filter { id -> state.videos.any { it.id == id } }.distinct()
        if (valid.isEmpty()) return
        _state.update { it.copy(deleteConfirmIds = valid) }
    }

    /** 关闭删除确认对话框。 */
    fun cancelDelete() {
        if (_state.value.deleteConfirmIds == null) return
        _state.update { it.copy(deleteConfirmIds = null) }
    }

    /** 用户在删除确认对话框点「删除」：调用数据源删除，Android 11+ 再交给系统确认弹窗。 */
    fun confirmDelete() {
        val ids = _state.value.deleteConfirmIds ?: return
        _state.update { it.copy(deleteConfirmIds = null) }
        workScope.launch {
            val outcome = runCatching { withContext(io) { repository.requestDeleteVideos(ids) } }
                .getOrElse { VideoEditOutcome.Failed(ERROR_DELETE_FAILED) }
            handleDeleteOutcome(ids, outcome)
        }
    }

    private fun handleDeleteOutcome(ids: List<Long>, outcome: VideoEditOutcome) {
        when (outcome) {
            VideoEditOutcome.Completed -> applyDeletedLocally(ids)
            is VideoEditOutcome.ConfirmationRequired -> _state.update {
                it.copy(pendingEdit = PendingVideoEdit.Delete(ids, outcome.token))
            }
            is VideoEditOutcome.Failed -> _state.update { it.copy(error = outcome.message) }
        }
    }

    /** 打开重命名输入框；[videoId] 必须存在于当前视频库。 */
    fun startRename(videoId: Long) {
        val state = _state.value
        if (state.pendingEdit != null) return
        val video = state.videos.firstOrNull { it.id == videoId } ?: return
        _state.update {
            it.copy(
                renameTarget = RenameTarget(
                    videoId = videoId,
                    currentName = VideoRename.baseNameOf(video.displayName),
                    extension = VideoRename.extensionOf(video.displayName),
                ),
                renameError = null,
            )
        }
    }

    /** 多选仅选中 1 个视频时，直接打开该视频的重命名输入框。 */
    fun renameSelectedVideo() {
        val ids = _state.value.selectedVideoIds
        if (ids.size != 1) return
        startRename(ids.first())
    }

    /** 关闭重命名输入框并清除错误提示。 */
    fun cancelRename() {
        val state = _state.value
        if (state.renameTarget == null && state.renameError == null) return
        _state.update { it.copy(renameTarget = null, renameError = null) }
    }

    /** 提交新名称：校验合法性与同目录重名后调用数据源；Android 11+ 先请求系统写权限。 */
    fun submitRename(newName: String) {
        val state = _state.value
        val target = state.renameTarget ?: return
        if (state.pendingEdit != null) return
        val video = state.videos.firstOrNull { it.id == target.videoId }
        if (video == null) {
            _state.update { it.copy(renameTarget = null, renameError = null) }
            return
        }
        when (val check = VideoRename.check(newName, video.displayName)) {
            is RenameCheck.Invalid -> {
                _state.update { it.copy(renameError = check.message) }
                return
            }
            RenameCheck.Unchanged -> {
                _state.update { it.copy(renameTarget = null, renameError = null) }
                return
            }
            is RenameCheck.Valid -> {
                val duplicate = state.videos.any { other ->
                    other.id != video.id &&
                        other.relativePath.equals(video.relativePath, ignoreCase = true) &&
                        other.displayName.equals(check.displayName, ignoreCase = true)
                }
                if (duplicate) {
                    _state.update { it.copy(renameError = ERROR_RENAME_DUPLICATE) }
                    return
                }
                _state.update { it.copy(renameTarget = null, renameError = null) }
                workScope.launch {
                    val outcome = runCatching {
                        withContext(io) { repository.requestRenameVideo(video.id, check.displayName) }
                    }.getOrElse { VideoEditOutcome.Failed(ERROR_RENAME_FAILED) }
                    when (outcome) {
                        VideoEditOutcome.Completed -> applyRenamedLocally(video.id, check.displayName)
                        is VideoEditOutcome.ConfirmationRequired -> _state.update {
                            it.copy(pendingEdit = PendingVideoEdit.Rename(video.id, check.displayName, outcome.token))
                        }
                        is VideoEditOutcome.Failed -> _state.update { it.copy(error = outcome.message) }
                    }
                }
            }
        }
    }

    /**
     * 界面把系统确认弹窗的结果回传给 ViewModel。
     * 删除确认通过后系统已完成删除，只需同步本地状态；重命名确认通过后还需调用 [VideoRepository.applyRename] 写入新文件名。
     */
    fun onEditConfirmationResult(approved: Boolean) {
        val pending = _state.value.pendingEdit ?: return
        _state.update { it.copy(pendingEdit = null) }
        if (!approved) return
        when (pending) {
            is PendingVideoEdit.Delete -> applyDeletedLocally(pending.ids)
            is PendingVideoEdit.Rename -> workScope.launch {
                val ok = runCatching {
                    withContext(io) { repository.applyRename(pending.videoId, pending.newDisplayName) }
                }.getOrDefault(false)
                if (ok) {
                    applyRenamedLocally(pending.videoId, pending.newDisplayName)
                } else {
                    _state.update { it.copy(error = ERROR_RENAME_FAILED) }
                }
            }
        }
    }

    /** 删除成功后同步本地列表、分组、最近播放与历史；若正在播放被删视频则关闭播放器。 */
    private fun applyDeletedLocally(ids: List<Long>) {
        val deleteIds = ids.toSet()
        if (deleteIds.isEmpty()) return
        val playingId = _state.value.player?.currentVideo?.id
        if (playingId != null && playingId in deleteIds) closePlayer()
        val current = _state.value
        val history = current.history.filterNot { it.videoId in deleteIds }
        if (history.size != current.history.size) runCatching { preferences.saveHistory(history) }
        allVideos = allVideos.filterNot { it.id in deleteIds }
        _state.update { s ->
            rebuildLibrary(
                s.copy(
                    history = history,
                    selectionMode = false,
                    selectedVideoIds = emptySet(),
                    deleteConfirmIds = null,
                    renameTarget = s.renameTarget?.takeIf { it.videoId !in deleteIds },
                ),
                allVideos,
            )
        }
    }

    /** 重命名成功后同步本地列表、历史与播放器队列中的标题。 */
    private fun applyRenamedLocally(videoId: Long, newDisplayName: String) {
        val newTitle = VideoTitles.fromDisplayName(newDisplayName)
        val current = _state.value
        val history = current.history.map { entry ->
            if (entry.videoId == videoId) entry.copy(title = newTitle) else entry
        }
        if (history != current.history) runCatching { preferences.saveHistory(history) }
        allVideos = allVideos.map { video ->
            if (video.id == videoId) video.copy(displayName = newDisplayName, title = newTitle) else video
        }
        _state.update { s ->
            val route = s.player
            val updatedPlayer = if (route != null && route.queue.any { it.id == videoId }) {
                route.copy(
                    queue = route.queue.map { video ->
                        if (video.id == videoId) video.copy(displayName = newDisplayName, title = newTitle) else video
                    },
                )
            } else {
                route
            }
            rebuildLibrary(
                s.copy(
                    history = history,
                    selectionMode = false,
                    selectedVideoIds = emptySet(),
                    renameTarget = null,
                    renameError = null,
                    player = updatedPlayer,
                ),
                allVideos,
            )
        }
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
        clearSleepTimer()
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

    /** 逐帧微调：播放中先暂停，再按视频实际帧率前进 / 后退一帧（内核未提供帧率时回退约 33ms）；没有视频或出错时忽略。 */
    fun stepFrame(forward: Boolean) {
        val route = _state.value.player ?: return
        if (!route.hasQueue || route.error != null) return
        if (route.isPlaying) player.pause()
        val current = player.currentPositionMs()
        val target = FrameStepPolicy.stepByFrameRate(current, forward, route.durationMs, route.frameRate)
        if (target == current) return
        if (route.phase == PlaybackPhase.ENDED) finishedRecordedForId = -1L
        player.seekTo(target)
        onPositionTick(target)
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

    /**
     * A-B 片段循环：未设点时为当前位置设 A 点，已有 A 点时设 B 点（需晚于 A 点至少 1 秒），
     * A、B 都已设好时再点取消。没有视频或出错时忽略并返回 null。
     */
    fun toggleAbLoop(): AbLoopMark? {
        val route = _state.value.player ?: return null
        if (!route.hasQueue || route.error != null) return null
        val pos = player.currentPositionMs().coerceAtLeast(0L)
        val result = AbLoopPolicy.mark(route.abLoop, pos, route.durationMs)
        if (!result.rejected) {
            _state.update { s ->
                val current = s.player ?: return@update s
                s.copy(player = current.copy(abLoop = result.state))
            }
        }
        return result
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

    // ---------- 睡眠定时 ----------

    /**
     * 设置睡眠定时：[SleepTimerOption.OFF] 关闭；限时选项从此刻开始倒计时，到期暂停播放；
     * 「播完本视频」在当前视频结束处暂停而不自动连播。
     */
    fun setSleepTimer(option: SleepTimerOption) {
        if (_state.value.player == null) return
        sleepTimer = SleepTimerPolicy.start(option, clock())
        runCatching { player.setPauseAtEndOfMediaItems(option == SleepTimerOption.END_OF_VIDEO) }
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(sleepTimer = sleepTimer, sleepTimerFired = null))
        }
    }

    /** 睡眠定时触发提示已展示后清除标记。 */
    fun consumeSleepTimerFired() {
        _state.update { s ->
            val route = s.player ?: return@update s
            if (route.sleepTimerFired == null) s else s.copy(player = route.copy(sleepTimerFired = null))
        }
    }

    /** 退出播放器或内核清空时收起睡眠定时，并关闭内核的「播完暂停」开关。 */
    private fun clearSleepTimer() {
        if (!sleepTimer.active) return
        sleepTimer = SleepTimerState.NONE
        runCatching { player.setPauseAtEndOfMediaItems(false) }
    }

    /** 限时睡眠定时到期：暂停播放并通知界面提示一次。 */
    private fun fireTimedSleepTimer() {
        val fired = sleepTimer.option
        if (!fired.isTimed) return
        sleepTimer = SleepTimerState.NONE
        if (_state.value.player?.isPlaying == true) player.pause()
        _state.update { s ->
            val route = s.player ?: return@update s
            s.copy(player = route.copy(sleepTimer = SleepTimerState.NONE, sleepTimerFired = fired))
        }
    }

    /** 当前快照是否处于「本项播完」：最后一项进入 ENDED，或内核按「播完暂停」停在片尾。 */
    private fun isAtMediaEnd(snapshot: PlayerSnapshot): Boolean {
        if (snapshot.phase == PlaybackPhase.ENDED) return true
        if (snapshot.phase != PlaybackPhase.READY || snapshot.isPlaying) return false
        if (snapshot.durationMs <= 0L) return false
        return player.currentPositionMs() >= snapshot.durationMs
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
        // 主动关闭字幕时同时忘掉该视频手动选择的字幕，下次打开不再自动恢复
        route.currentVideo?.let { video ->
            runCatching { preferences.savePickedSubtitle(video.id, null) }
        }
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

    /** 切换内嵌音轨（传 null 恢复内核自动选择）；未知音轨 id 忽略。 */
    fun selectAudioTrack(trackId: String?) {
        val route = _state.value.player ?: return
        if (trackId != null && route.audioTracks.none { it.id == trackId }) return
        runCatching { player.selectAudioTrack(trackId) }
    }

    /** 手动选择字幕文件（系统文件选择器返回的 content URI）：已有外挂轨时追加并选中新轨，并记住该视频的选择。 */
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
                // 读取成功才记忆：失败 / 解析不出字幕时保留上次有效的选择
                runCatching {
                    preferences.savePickedSubtitle(video.id, SubtitleFile(displayName = displayName, relativePath = "", uri = uri))
                }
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
            val picked = runCatching { preferences.loadPickedSubtitle(video.id) }.getOrNull()
            val loaded = runCatching {
                withContext(io) {
                    val sidecars = repository.findSidecarSubtitles(video)
                        .filterNot { it.uri == picked?.uri }
                        .mapNotNull { file ->
                            parseSubtitle(file.uri, file.displayName)?.let { cues ->
                                SubtitleTrackInfo(
                                    id = file.uri,
                                    fileName = file.displayName,
                                    cues = cues,
                                    autoDetected = true,
                                )
                            }
                        }.distinctBy { it.id }
                    // 上次手动选择的字幕（SAF）读得到才恢复，并优先选中
                    val pickedTrack = picked?.let { file ->
                        parseSubtitle(file.uri, file.displayName)?.let { cues ->
                            SubtitleTrackInfo(
                                id = file.uri,
                                fileName = file.displayName,
                                cues = cues,
                                autoDetected = false,
                            )
                        }
                    }
                    sidecars to pickedTrack
                }
            }
            if (_state.value.player?.currentVideo?.id != video.id) return@launch
            val result = loaded.getOrNull()
            // 记住的字幕已失效（文件被删 / 授权失效 / 内容解析不出字幕）：清掉记忆，回退到自动匹配结果
            if (picked != null && loaded.isSuccess && result?.second == null) {
                runCatching { preferences.savePickedSubtitle(video.id, null) }
            }
            val tracks = result?.let { (sidecars, pickedTrack) ->
                (sidecars + listOfNotNull(pickedTrack)).distinctBy { it.id }
            }.orEmpty()
            setSubtitleState(
                if (tracks.isEmpty()) {
                    SubtitleState()
                } else {
                    SubtitleState(
                        tracks = tracks,
                        selectedId = result?.second?.id ?: tracks.first().id,
                        visible = true,
                    )
                },
            )
        }
    }

    /** 读取并解析一份字幕文本；读不到或解析不出字幕时返回 null。 */
    private fun parseSubtitle(uri: String, displayName: String): List<SubtitleCue>? {
        val text = repository.loadSubtitleText(uri) ?: return null
        val cues = runCatching { SubtitleParser.parse(text, displayName) }.getOrDefault(emptyList())
        return cues.ifEmpty { null }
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

    /** 播放器每秒（或每次刷新位置）调用：处理 A-B 循环与睡眠定时，并节流写入播放历史，便于中断后续播。 */
    fun onPositionTick(positionMs: Long) {
        val route = _state.value.player ?: return
        val video = route.currentVideo ?: return
        if (route.error != null) return
        if (SleepTimerPolicy.isExpired(sleepTimer, clock())) {
            fireTimedSleepTimer()
            return
        }
        if (route.phase == PlaybackPhase.IDLE || route.phase == PlaybackPhase.ENDED) return
        val pos = positionMs.coerceAtLeast(0L)
        val loopTarget = AbLoopPolicy.loopTarget(route.abLoop, pos)
        if (loopTarget != null) {
            player.seekTo(loopTarget)
            return
        }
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
            clearSleepTimer()
            return
        }
        val video = snapshot.currentVideo ?: return
        val prev = _state.value.player
        val sameAsPrev = prev?.currentVideo?.id == video.id
        val isNewVideo = video.id != appliedVideoId
        var resumeFromMs = if (sameAsPrev) prev.resumeFromMs else 0L
        var subtitle = if (sameAsPrev) prev.subtitle else SubtitleState()
        var sleepTimerFired = if (sameAsPrev) prev.sleepTimerFired else null

        if (sleepTimer.option == SleepTimerOption.END_OF_VIDEO && isAtMediaEnd(snapshot)) {
            // 睡眠定时「播完本视频」：最后一项进入 ENDED，或内核在片尾暂停（多集队列不再自动连播）
            sleepTimerFired = SleepTimerOption.END_OF_VIDEO
            sleepTimer = SleepTimerState.NONE
            runCatching { player.setPauseAtEndOfMediaItems(false) }
        }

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
            frameRate = snapshot.frameRate,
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
            audioTracks = snapshot.audioTracks,
            abLoop = if (isNewVideo) AbLoopState.NONE else prev?.abLoop ?: AbLoopState.NONE,
            sleepTimer = sleepTimer,
            sleepTimerFired = sleepTimerFired,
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
        const val ERROR_DELETE_FAILED = "删除视频失败，请稍后重试"
        const val ERROR_RENAME_FAILED = "重命名失败，请稍后重试"
        const val ERROR_RENAME_DUPLICATE = "同一目录下已有同名视频"
        const val ERROR_FOLDER_PIN_WRONG = "密码错误，请重试"
        const val ERROR_FOLDER_PIN_FORMAT = "请输入 4 位数字密码"
        const val ERROR_FOLDER_PIN_MISMATCH = "两次输入的密码不一致"

        /** 播放位置每变化至少 1 秒才写一次历史。 */
        const val PERSIST_STEP_MS = 1_000L
    }
}
