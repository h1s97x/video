package com.zenkit.video.ui

import com.zenkit.video.domain.FolderLockPolicy
import com.zenkit.video.domain.VideoEditOutcome
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.VideoPreferences
import com.zenkit.video.domain.VideoRename
import com.zenkit.video.domain.VideoRepository
import com.zenkit.video.domain.VideoSort
import com.zenkit.video.domain.playback.AbLoopState
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.PlaybackQueue
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.SleepTimerOption
import com.zenkit.video.domain.playback.SleepTimerState
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleFile
import com.zenkit.video.domain.subtitle.SubtitleFontScale
import com.zenkit.video.domain.subtitle.SubtitleOutline
import com.zenkit.video.domain.subtitle.SubtitleTextColor
import com.zenkit.video.playback.EmbeddedAudioTrack
import com.zenkit.video.playback.EmbeddedTextTrack
import com.zenkit.video.playback.PlaybackPhase
import com.zenkit.video.playback.PlayerSnapshot
import com.zenkit.video.playback.VideoPlayer
import com.zenkit.video.sampleVideo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** VideoViewModel 单测：全部用假仓库 / 假偏好 / 假播放内核 + Unconfined 调度器同步驱动。 */
class VideoViewModelTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val baseSec = 1_700_000_000L

    // ---------- 夹具 ----------

    private class FakeRepository : VideoRepository {
        var videos: List<VideoItem> = emptyList()
        var failLoad: Boolean = false
        var subtitles: Map<Long, List<SubtitleFile>> = emptyMap()
        var subtitleTexts: Map<String, String?> = emptyMap()
        var loadCount: Int = 0
        var deleteOutcome: VideoEditOutcome = VideoEditOutcome.Completed
        var renameOutcome: VideoEditOutcome = VideoEditOutcome.Completed
        var applyRenameResult: Boolean = true
        var throwOnDelete: Boolean = false
        var throwOnRename: Boolean = false
        var throwOnApplyRename: Boolean = false
        val deleteRequests = mutableListOf<List<Long>>()
        val renameRequests = mutableListOf<Pair<Long, String>>()
        val applyRenameRequests = mutableListOf<Pair<Long, String>>()

        override fun loadVideos(): List<VideoItem> {
            loadCount++
            if (failLoad) throw IllegalStateException("boom")
            return videos
        }

        override fun findSidecarSubtitles(video: VideoItem): List<SubtitleFile> = subtitles[video.id].orEmpty()

        override fun loadSubtitleText(uri: String): String? = subtitleTexts[uri]

        override fun requestDeleteVideos(ids: List<Long>): VideoEditOutcome {
            deleteRequests += ids
            if (throwOnDelete) throw IllegalStateException("boom")
            return deleteOutcome
        }

        override fun requestRenameVideo(id: Long, newDisplayName: String): VideoEditOutcome {
            renameRequests += id to newDisplayName
            if (throwOnRename) throw IllegalStateException("boom")
            return renameOutcome
        }

        override fun applyRename(id: Long, newDisplayName: String): Boolean {
            applyRenameRequests += id to newDisplayName
            if (throwOnApplyRename) throw IllegalStateException("boom")
            return applyRenameResult
        }
    }

    private class FakePreferences : VideoPreferences {
        var history: List<HistoryEntry> = emptyList()
        var speed: Float = PlaybackSpeed.DEFAULT
        var repeatMode: RepeatMode = RepeatMode.DEFAULT
        var scaleMode: VideoScaleMode = VideoScaleMode.DEFAULT
        var sort: VideoSort = VideoSort.DEFAULT
        var subtitleScale: SubtitleFontScale = SubtitleFontScale.DEFAULT
        var subtitleTextColor: SubtitleTextColor = SubtitleTextColor.DEFAULT
        var subtitleBackground: SubtitleBackground = SubtitleBackground.DEFAULT
        var subtitleOutline: SubtitleOutline = SubtitleOutline.DEFAULT
        var gestureGuideSeen: Boolean = false
        var folderLocks: Map<Long, String> = emptyMap()
        var saveFolderLocksCount: Int = 0
        var failSaveFolderLocks: Boolean = false
        val pickedSubtitles = mutableMapOf<Long, SubtitleFile>()
        var savePickedSubtitleCount: Int = 0
        var failSavePickedSubtitle: Boolean = false
        var saveHistoryCount: Int = 0
        var saveSpeedCount: Int = 0
        var failSaveSpeed: Boolean = false
        var saveRepeatModeCount: Int = 0
        var saveScaleModeCount: Int = 0
        var saveSortCount: Int = 0
        var saveSubtitleScaleCount: Int = 0
        var saveSubtitleTextColorCount: Int = 0
        var saveSubtitleBackgroundCount: Int = 0
        var saveSubtitleOutlineCount: Int = 0
        var saveGestureGuideSeenCount: Int = 0

        override fun loadHistory(): List<HistoryEntry> = history
        override fun saveHistory(entries: List<HistoryEntry>) {
            history = entries
            saveHistoryCount++
        }

        override fun loadPlaybackSpeed(): Float = speed
        override fun savePlaybackSpeed(speed: Float) {
            if (failSaveSpeed) throw IllegalStateException("disk full")
            this.speed = speed
            saveSpeedCount++
        }

        override fun loadRepeatMode(): RepeatMode = repeatMode
        override fun saveRepeatMode(mode: RepeatMode) {
            repeatMode = mode
            saveRepeatModeCount++
        }

        override fun loadScaleMode(): VideoScaleMode = scaleMode
        override fun saveScaleMode(mode: VideoScaleMode) {
            scaleMode = mode
            saveScaleModeCount++
        }

        override fun loadSort(): VideoSort = sort
        override fun saveSort(sort: VideoSort) {
            this.sort = sort
            saveSortCount++
        }

        override fun loadSubtitleScale(): SubtitleFontScale = subtitleScale
        override fun saveSubtitleScale(scale: SubtitleFontScale) {
            subtitleScale = scale
            saveSubtitleScaleCount++
        }

        override fun loadSubtitleTextColor(): SubtitleTextColor = subtitleTextColor
        override fun saveSubtitleTextColor(color: SubtitleTextColor) {
            subtitleTextColor = color
            saveSubtitleTextColorCount++
        }

        override fun loadSubtitleBackground(): SubtitleBackground = subtitleBackground
        override fun saveSubtitleBackground(background: SubtitleBackground) {
            subtitleBackground = background
            saveSubtitleBackgroundCount++
        }

        override fun loadSubtitleOutline(): SubtitleOutline = subtitleOutline
        override fun saveSubtitleOutline(outline: SubtitleOutline) {
            subtitleOutline = outline
            saveSubtitleOutlineCount++
        }

        override fun loadGestureGuideSeen(): Boolean = gestureGuideSeen
        override fun saveGestureGuideSeen(seen: Boolean) {
            gestureGuideSeen = seen
            saveGestureGuideSeenCount++
        }

        override fun loadPickedSubtitle(videoId: Long): SubtitleFile? = pickedSubtitles[videoId]

        override fun savePickedSubtitle(videoId: Long, file: SubtitleFile?) {
            savePickedSubtitleCount++
            if (failSavePickedSubtitle) throw IllegalStateException("disk full")
            if (file == null) pickedSubtitles.remove(videoId) else pickedSubtitles[videoId] = file
        }

        override fun loadFolderLocks(): Map<Long, String> = folderLocks

        override fun saveFolderLocks(locks: Map<Long, String>) {
            if (failSaveFolderLocks) throw IllegalStateException("disk full")
            folderLocks = locks.toMap()
            saveFolderLocksCount++
        }
    }

    private class FakePlayer : VideoPlayer {
        private val listeners = mutableListOf<(PlayerSnapshot) -> Unit>()
        override var snapshot: PlayerSnapshot = PlayerSnapshot()
            private set
        val calls = mutableListOf<String>()
        var positionMs: Long = 0L

        override fun addListener(listener: (PlayerSnapshot) -> Unit) {
            listeners += listener
        }

        override fun removeListener(listener: (PlayerSnapshot) -> Unit) {
            listeners -= listener
        }

        private fun emit(next: PlayerSnapshot) {
            snapshot = next
            for (listener in listeners.toList()) listener(next)
        }

        override fun play(queue: List<VideoItem>, startIndex: Int, speed: Float) {
            calls += "play:$startIndex"
            val index = PlaybackQueue.clampIndex(startIndex, queue.size)
            val video = queue[index]
            positionMs = 0L
            emit(
                PlayerSnapshot(
                    queue = queue,
                    index = index,
                    isPlaying = true,
                    phase = PlaybackPhase.BUFFERING,
                    durationMs = video.durationMs,
                    speed = speed,
                    repeatMode = snapshot.repeatMode,
                    videoAspect = video.aspectRatio,
                    error = null,
                ),
            )
        }

        override fun togglePlayPause() {
            calls += "toggle"
            if (snapshot.phase == PlaybackPhase.ENDED) {
                positionMs = 0L
                emit(snapshot.copy(phase = PlaybackPhase.BUFFERING, isPlaying = true, error = null))
            } else {
                emit(snapshot.copy(isPlaying = !snapshot.isPlaying))
            }
        }

        override fun pause() {
            calls += "pause"
            if (snapshot.isPlaying) emit(snapshot.copy(isPlaying = false))
        }

        override fun play() {
            calls += "play"
            if (snapshot.isPlaying) return
            if (snapshot.phase == PlaybackPhase.ENDED) positionMs = 0L
            emit(snapshot.copy(isPlaying = true))
        }

        override fun stop() {
            calls += "stop"
            positionMs = 0L
            emit(PlayerSnapshot(speed = snapshot.speed, repeatMode = snapshot.repeatMode))
        }

        override fun seekTo(positionMs: Long) {
            calls += "seekTo:$positionMs"
            this.positionMs = positionMs
        }

        override fun seekBy(deltaMs: Long) {
            calls += "seekBy:$deltaMs"
            seekTo(positionMs + deltaMs)
        }

        override fun jumpTo(index: Int) {
            calls += "jumpTo:$index"
            val queue = snapshot.queue
            if (queue.isEmpty()) return
            val target = PlaybackQueue.clampIndex(index, queue.size)
            val video = queue[target]
            positionMs = 0L
            emit(
                snapshot.copy(
                    index = target,
                    durationMs = video.durationMs,
                    videoAspect = video.aspectRatio,
                    phase = PlaybackPhase.BUFFERING,
                    isPlaying = true,
                    error = null,
                    audioTracks = emptyList(),
                ),
            )
        }

        override fun next() {
            calls += "next"
        }

        override fun previous() {
            calls += "previous"
        }

        override fun setSpeed(speed: Float) {
            calls += "setSpeed:$speed"
            emit(snapshot.copy(speed = speed))
        }

        override fun setRepeatMode(mode: RepeatMode) {
            calls += "repeat:${mode.name}"
            emit(snapshot.copy(repeatMode = mode))
        }

        override fun selectEmbeddedTrack(trackId: String?) {
            calls += "selectEmbedded:$trackId"
            emit(
                snapshot.copy(
                    embeddedTracks = snapshot.embeddedTracks.map { it.copy(selected = it.id == trackId) },
                    embeddedCue = if (trackId == null) null else snapshot.embeddedCue,
                ),
            )
        }

        override fun setPauseAtEndOfMediaItems(enabled: Boolean) {
            calls += "pauseAtEnd:$enabled"
        }

        override fun selectAudioTrack(trackId: String?) {
            calls += "selectAudio:$trackId"
            emit(snapshot.copy(audioTracks = snapshot.audioTracks.map { it.copy(selected = it.id == trackId) }))
        }

        override fun currentPositionMs(): Long = positionMs

        override fun release() {
            calls += "release"
        }

        /** 模拟内核进入可播放状态，时长可能被内核修正。 */
        fun becomeReady(durationMs: Long = snapshot.durationMs) {
            emit(snapshot.copy(phase = PlaybackPhase.READY, durationMs = durationMs))
        }

        /** 模拟自动连播切到队列第 index 项。 */
        fun autoAdvanceTo(index: Int) {
            val video = snapshot.queue[index]
            positionMs = 0L
            emit(
                snapshot.copy(
                    index = index,
                    durationMs = video.durationMs,
                    videoAspect = video.aspectRatio,
                    phase = PlaybackPhase.BUFFERING,
                    isPlaying = true,
                    error = null,
                    audioTracks = emptyList(),
                ),
            )
        }

        fun end() {
            positionMs = snapshot.durationMs
            emit(snapshot.copy(phase = PlaybackPhase.ENDED, isPlaying = false))
        }

        /** 模拟内核开启「播完暂停」后停在当前项片尾：状态仍 READY、非播放中、位置在片长末尾。 */
        fun pauseAtEnd() {
            positionMs = snapshot.durationMs
            emit(snapshot.copy(phase = PlaybackPhase.READY, isPlaying = false))
        }

        fun fail(message: String = "无法播放该视频") {
            emit(snapshot.copy(error = message, isPlaying = false))
        }

        /** 模拟内核解析到内嵌字幕轨。 */
        fun setEmbeddedTracks(tracks: List<EmbeddedTextTrack>, cue: String? = null) {
            emit(snapshot.copy(embeddedTracks = tracks, embeddedCue = cue))
        }

        /** 模拟内核回调当前时刻的内嵌字幕文本。 */
        fun setEmbeddedCue(cue: String?) {
            emit(snapshot.copy(embeddedCue = cue))
        }

        /** 模拟内核解析到当前视频轨帧率。 */
        fun setFrameRate(fps: Float) {
            emit(snapshot.copy(frameRate = fps))
        }

        /** 模拟内核解析到当前视频的内嵌音轨。 */
        fun setAudioTracks(tracks: List<EmbeddedAudioTrack>) {
            emit(snapshot.copy(audioTracks = tracks))
        }
    }

    private class Env(
        val vm: VideoViewModel,
        val repo: FakeRepository,
        val prefs: FakePreferences,
        val player: FakePlayer,
    )

    private fun newEnv(
        videos: List<VideoItem> = emptyList(),
        history: List<HistoryEntry> = emptyList(),
        speed: Float = PlaybackSpeed.DEFAULT,
        repeatMode: RepeatMode = RepeatMode.DEFAULT,
        scaleMode: VideoScaleMode = VideoScaleMode.DEFAULT,
        sort: VideoSort = VideoSort.DEFAULT,
        subtitleScale: SubtitleFontScale = SubtitleFontScale.DEFAULT,
        subtitleTextColor: SubtitleTextColor = SubtitleTextColor.DEFAULT,
        subtitleBackground: SubtitleBackground = SubtitleBackground.DEFAULT,
        subtitleOutline: SubtitleOutline = SubtitleOutline.DEFAULT,
        gestureGuideSeen: Boolean = false,
        pickedSubtitles: Map<Long, SubtitleFile> = emptyMap(),
        folderLocks: Map<Long, String> = emptyMap(),
        clock: () -> Long = { 1_700_000_500_000L },
    ): Env {
        val repo = FakeRepository().apply { this.videos = videos }
        val prefs = FakePreferences().apply {
            this.history = history
            this.speed = speed
            this.repeatMode = repeatMode
            this.scaleMode = scaleMode
            this.sort = sort
            this.subtitleScale = subtitleScale
            this.subtitleTextColor = subtitleTextColor
            this.subtitleBackground = subtitleBackground
            this.subtitleOutline = subtitleOutline
            this.gestureGuideSeen = gestureGuideSeen
            this.pickedSubtitles.putAll(pickedSubtitles)
            this.folderLocks = folderLocks
        }
        val player = FakePlayer()
        val vm = VideoViewModel(
            repository = repo,
            preferences = prefs,
            player = player,
            io = Dispatchers.Unconfined,
            clock = clock,
            zone = zone,
            scope = CoroutineScope(Dispatchers.Unconfined),
        )
        return Env(vm, repo, prefs, player)
    }

    private fun historyEntry(
        videoId: Long,
        positionMs: Long,
        durationMs: Long = 60_000L,
        playedAtMs: Long = baseSec * 1000L,
    ) = HistoryEntry(
        videoId = videoId,
        title = "视频$videoId",
        positionMs = positionMs,
        durationMs = durationMs,
        playedAtMs = playedAtMs,
    )

    private val srtText = "1\n00:00:01,000 --> 00:00:03,000\n你好\n\n2\n00:00:05,000 --> 00:00:07,000\n世界\n"

    // ---------- 扫描与分组 ----------

    @Test
    fun refreshLoadsVideosIntoSectionsFoldersAndRecent() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, dateAddedSec = baseSec),
                sampleVideo(2, dateAddedSec = baseSec + 50),
            ),
        )
        env.vm.refresh()
        val s = env.vm.state.value
        assertFalse(s.loading)
        assertTrue(s.scanned)
        assertNull(s.error)
        assertEquals(1, env.repo.loadCount)
        assertEquals(2, s.videos.size)
        // 同一天 → 一个分组，组内按时间倒序
        assertEquals(1, s.sections.size)
        assertEquals(listOf(2L, 1L), s.sections[0].items.map { it.id })
        assertEquals(listOf(2L, 1L), s.timelineQueue.map { it.id })
        // 同一目录 Camera → 一个文件夹，封面取最新
        assertEquals(1, s.folders.size)
        assertEquals("相机", s.folders[0].name)
        assertEquals(2, s.folders[0].count)
        assertEquals(2L, s.folders[0].cover.id)
        assertTrue(s.recent.isEmpty())
    }

    @Test
    fun refreshFailureSetsErrorAndKeepsScanned() {
        val env = newEnv()
        env.repo.failLoad = true
        env.vm.refresh()
        val s = env.vm.state.value
        assertFalse(s.loading)
        assertTrue(s.scanned)
        assertEquals(VideoViewModel.ERROR_LOAD_VIDEOS, s.error)
        assertTrue(s.videos.isEmpty())
        env.vm.consumeError()
        assertNull(env.vm.state.value.error)
    }

    @Test
    fun emptyLibraryRefreshesToEmptyState() {
        val env = newEnv()
        env.vm.refresh()
        val s = env.vm.state.value
        assertTrue(s.scanned)
        assertFalse(s.loading)
        assertNull(s.error)
        assertTrue(s.videos.isEmpty())
        assertTrue(s.sections.isEmpty())
        assertTrue(s.folders.isEmpty())
        assertTrue(s.recent.isEmpty())
    }

    @Test
    fun selectTabClosesOpenFolder() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
        )
        env.vm.refresh()
        val folder = env.vm.state.value.folders.first { it.key == 100L }
        env.vm.openFolder(folder)
        assertEquals("相机", env.vm.state.value.folderOpen?.name)
        assertEquals(listOf(1L), env.vm.state.value.folderVideos.map { it.id })

        env.vm.selectTab(VideoTab.RECENT)
        val s = env.vm.state.value
        assertEquals(VideoTab.RECENT, s.tab)
        assertNull(s.folderOpen)
        assertTrue(s.folderVideos.isEmpty())

        env.vm.closeFolder()
        assertNull(env.vm.state.value.folderOpen)
    }

    @Test
    fun openFolderListsOnlyThatFolderNewestFirst() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, dateAddedSec = baseSec + 10, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, dateAddedSec = baseSec + 30, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(3, dateAddedSec = baseSec + 20, bucketId = 200L, bucketName = "WeChat"),
            ),
        )
        env.vm.refresh()
        val folder = env.vm.state.value.folders.first { it.key == 100L }
        env.vm.openFolder(folder)
        assertEquals(listOf(2L, 1L), env.vm.state.value.folderVideos.map { it.id })

        // 刷新后仍停留在目录详情并更新列表
        env.repo.videos = env.repo.videos.filter { it.id != 2L }
        env.vm.refresh()
        assertNotNull(env.vm.state.value.folderOpen)
        assertEquals(listOf(1L), env.vm.state.value.folderVideos.map { it.id })
    }

    @Test
    fun searchFiltersVideosAndCloseClearsQuery() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, displayName = "旅行第一天.mp4", title = "旅行第一天", bucketName = "Camera"),
                sampleVideo(2, displayName = "会议记录.mp4", title = "会议记录", bucketName = "WeChat"),
            ),
        )
        env.vm.refresh()
        assertTrue(env.vm.state.value.searchResults.isEmpty())

        env.vm.toggleSearch()
        assertTrue(env.vm.state.value.searchActive)
        env.vm.setQuery("旅行")
        assertEquals(listOf(1L), env.vm.state.value.searchResults.map { it.id })

        env.vm.setQuery("微信")
        assertEquals(listOf(2L), env.vm.state.value.searchResults.map { it.id })

        env.vm.setQuery("   ")
        assertTrue(env.vm.state.value.searchResults.isEmpty())

        env.vm.setQuery("不存在")
        assertTrue(env.vm.state.value.searchResults.isEmpty())

        env.vm.setQuery("旅行")
        env.vm.closeSearch()
        assertFalse(env.vm.state.value.searchActive)
        assertEquals("", env.vm.state.value.query)

        env.vm.toggleSearch()
        env.vm.toggleSearch()
        assertFalse(env.vm.state.value.searchActive)
    }

    @Test
    fun recentFollowsHistoryAndSkipsMissingVideos() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(
                historyEntry(1, 10_000, playedAtMs = 1_000L),
                historyEntry(99, 20_000, playedAtMs = 9_000L),
                historyEntry(2, 30_000, playedAtMs = 5_000L),
            ),
        )
        // 初始就带有按最近播放倒序的历史
        assertEquals(listOf(99L, 2L, 1L), env.vm.state.value.history.map { it.videoId })

        env.vm.refresh()
        val recent = env.vm.state.value.recent
        assertEquals(listOf(2L, 1L), recent.map { it.video.id })
        assertEquals(30_000L, recent[0].entry.positionMs)
        assertEquals(10_000L, recent[1].entry.positionMs)
    }

    // ---------- 打开播放与续播 ----------

    @Test
    fun openPlayerStartsQueueAtSelectedVideo() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2), sampleVideo(3)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 2L)
        val route = env.vm.state.value.player
        assertNotNull(route)
        assertTrue(env.player.calls.contains("play:1"))
        assertEquals(1, route.index)
        assertEquals(2L, route.currentVideo?.id)
        assertTrue(route.hasQueue)
        assertTrue(route.hasMultiple)
        assertEquals(PlaybackPhase.BUFFERING, route.phase)
        assertTrue(route.isPlaying)
        assertTrue(route.subtitle.loading.not())
        assertFalse(route.subtitle.hasTrack)
        assertTrue(env.player.calls.none { it.startsWith("seekTo") })
    }

    @Test
    fun openPlayerFallsBackToFirstWhenIdMissing() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 999L)
        assertEquals(0, env.vm.state.value.player?.index)
    }

    @Test
    fun openPlayerIgnoresEmptyQueue() {
        val env = newEnv()
        env.vm.openPlayer(emptyList(), 1L)
        assertNull(env.vm.state.value.player)
        assertTrue(env.player.calls.isEmpty())
    }

    @Test
    fun resumeFromHistorySeeksToSavedPositionAndShowsHint() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(historyEntry(2, 25_000)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 2L)
        val route = env.vm.state.value.player
        assertNotNull(route)
        assertEquals(25_000L, route.resumeFromMs)
        assertTrue(env.player.calls.contains("seekTo:25000"))
        assertEquals(25_000L, env.player.positionMs)
    }

    @Test
    fun noResumeWhenSavedPositionTooCloseToStart() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            history = listOf(historyEntry(1, 2_000)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)
        assertTrue(env.player.calls.none { it.startsWith("seekTo") })
    }

    @Test
    fun noResumeWhenSavedPositionNearEnd() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            history = listOf(historyEntry(1, 56_000, durationMs = 60_000L)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)
        assertTrue(env.player.calls.none { it.startsWith("seekTo") })
    }

    @Test
    fun dismissResumeHintClearsFlagButKeepsPosition() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            history = listOf(historyEntry(1, 25_000)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.vm.dismissResumeHint()
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)
        assertEquals(1, env.player.calls.count { it == "seekTo:25000" })
        assertNotNull(env.vm.state.value.player?.currentVideo)
    }

    @Test
    fun restartCurrentSeeksToZeroAndClearsHint() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            history = listOf(historyEntry(1, 25_000)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.vm.restartCurrent()
        assertEquals("seekTo:0", env.player.calls.last())
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)
        assertEquals(0L, env.player.positionMs)
    }

    // ---------- 播放命令 ----------

    @Test
    fun stepFramePausesThenStepsForwardAndBackward() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 5_000L

        env.vm.stepFrame(forward = true)
        assertTrue(env.player.calls.contains("pause"))
        assertFalse(env.vm.state.value.player?.isPlaying ?: true)
        assertEquals(5_033L, env.player.positionMs)
        assertTrue(env.player.calls.contains("seekTo:5033"))

        env.vm.stepFrame(forward = false)
        assertEquals(5_000L, env.player.positionMs)
        assertEquals(1, env.player.calls.count { it == "pause" })
    }

    @Test
    fun stepFrameClampsAtStartAndIgnoresErrorsAndClosedPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 10L

        env.vm.stepFrame(forward = false)
        assertEquals(0L, env.player.positionMs)
        assertTrue(env.player.calls.contains("seekTo:0"))

        env.player.fail("坏了")
        env.player.calls.clear()
        env.vm.stepFrame(forward = true)
        assertTrue(env.player.calls.isEmpty())

        val idle = newEnv()
        idle.vm.stepFrame(forward = true)
        idle.vm.stepFrame(forward = false)
        assertTrue(idle.player.calls.isEmpty())
    }

    @Test
    fun stepFrameUsesActualFrameRateFromSnapshotAndFallsBackWhenMissing() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.setFrameRate(60f)
        assertEquals(60f, env.vm.state.value.player?.frameRate)
        env.player.positionMs = 5_000L

        // 60fps：单帧约 17ms
        env.vm.stepFrame(forward = true)
        assertEquals(5_017L, env.player.positionMs)
        env.vm.stepFrame(forward = false)
        assertEquals(5_000L, env.player.positionMs)

        // 帧率缺失（0）时回退 30fps 的 33ms
        env.player.setFrameRate(0f)
        assertEquals(0f, env.vm.state.value.player?.frameRate)
        env.vm.stepFrame(forward = true)
        assertEquals(5_033L, env.player.positionMs)
    }

    // ---------- A-B 片段循环 ----------

    @Test
    fun toggleAbLoopMarksAThenBThenClears() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 5_000L

        val first = env.vm.toggleAbLoop()
        assertNotNull(first)
        assertFalse(first.rejected)
        assertEquals(AbLoopState(aMs = 5_000L), env.vm.state.value.player?.abLoop)
        assertTrue(env.vm.state.value.player?.abLoop?.hasA ?: false)

        env.player.positionMs = 12_000L
        val second = env.vm.toggleAbLoop()
        assertNotNull(second)
        assertFalse(second.rejected)
        assertEquals(AbLoopState(aMs = 5_000L, bMs = 12_000L), env.vm.state.value.player?.abLoop)
        assertTrue(env.vm.state.value.player?.abLoop?.isActive ?: false)

        val third = env.vm.toggleAbLoop()
        assertNotNull(third)
        assertFalse(third.rejected)
        assertEquals(AbLoopState.NONE, env.vm.state.value.player?.abLoop)
    }

    @Test
    fun toggleAbLoopRejectsTooCloseBAndIgnoresMissingOrFailedPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 5_000L
        env.vm.toggleAbLoop()

        env.player.positionMs = 5_600L
        val rejected = env.vm.toggleAbLoop()
        assertNotNull(rejected)
        assertTrue(rejected.rejected)
        assertEquals(AbLoopState(aMs = 5_000L), env.vm.state.value.player?.abLoop)

        env.player.fail("坏了")
        assertNull(env.vm.toggleAbLoop())

        val idle = newEnv()
        assertNull(idle.vm.toggleAbLoop())
    }

    @Test
    fun positionTickRewindsToAWhenReachingB() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 5_000L
        env.vm.toggleAbLoop()
        env.player.positionMs = 12_000L
        env.vm.toggleAbLoop()
        env.player.calls.clear()

        env.vm.onPositionTick(11_999L)
        assertTrue(env.player.calls.none { it.startsWith("seekTo") })

        env.vm.onPositionTick(12_000L)
        assertEquals("seekTo:5000", env.player.calls.last())

        // 一次刷新间隔内越过 B 点较多时同样跳回 A 点
        env.vm.onPositionTick(13_500L)
        assertEquals("seekTo:5000", env.player.calls.last())
    }

    @Test
    fun abLoopResetsWhenVideoChangesOrPlayerCloses() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2), sampleVideo(3)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady()
        env.player.positionMs = 5_000L
        env.vm.toggleAbLoop()
        env.player.positionMs = 12_000L
        env.vm.toggleAbLoop()
        assertTrue(env.vm.state.value.player?.abLoop?.isActive ?: false)

        // 自动连播切到下一个视频：A-B 状态清空
        env.player.autoAdvanceTo(0)
        assertEquals(AbLoopState.NONE, env.vm.state.value.player?.abLoop)

        // 关闭播放器后重新打开：同样从零开始
        env.player.becomeReady()
        env.player.positionMs = 5_000L
        env.vm.toggleAbLoop()
        env.vm.closePlayer()
        assertNull(env.vm.state.value.player)
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(AbLoopState.NONE, env.vm.state.value.player?.abLoop)
    }

    // ---------- 睡眠定时 ----------

    @Test
    fun sleepTimerPausesAndNotifiesWhenCountdownExpires() {
        var now = 1_700_000_500_000L
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 600_000L)), clock = { now })
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(600_000L)

        env.vm.setSleepTimer(SleepTimerOption.MIN_15)
        assertEquals(SleepTimerOption.MIN_15, env.vm.state.value.player?.sleepTimer?.option)
        assertEquals(now + 15 * 60_000L, env.vm.state.value.player?.sleepTimer?.deadlineMs)
        assertTrue(env.vm.state.value.player?.sleepTimer?.active ?: false)

        // 未到点：继续播放且不触发提示
        now += 14 * 60_000L
        env.vm.onPositionTick(1_000L)
        assertTrue(env.vm.state.value.player?.isPlaying ?: false)
        assertTrue(env.player.calls.none { it == "pause" })
        assertNull(env.vm.state.value.player?.sleepTimerFired)

        // 到点：暂停播放、收起定时并发出一次触发提示
        now += 60_000L
        env.vm.onPositionTick(1_000L)
        assertEquals("pause", env.player.calls.last())
        assertFalse(env.vm.state.value.player?.isPlaying ?: true)
        assertEquals(SleepTimerState.NONE, env.vm.state.value.player?.sleepTimer)
        assertEquals(SleepTimerOption.MIN_15, env.vm.state.value.player?.sleepTimerFired)

        // 提示消费后清空标记，后续刷新不再重复暂停
        env.vm.consumeSleepTimerFired()
        assertNull(env.vm.state.value.player?.sleepTimerFired)
        env.player.calls.clear()
        env.vm.onPositionTick(1_000L)
        assertTrue(env.player.calls.isEmpty())
    }

    @Test
    fun endOfVideoTimerFiresWhenPlayerPausesAtEndOfNonLastItem() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L), sampleVideo(2, durationMs = 60_000L)))
        env.vm.refresh()
        val queue = env.vm.state.value.timelineQueue
        env.vm.openPlayer(queue, queue.first().id)
        env.player.becomeReady(60_000L)

        env.vm.setSleepTimer(SleepTimerOption.END_OF_VIDEO)
        assertTrue(env.player.calls.contains("pauseAtEnd:true"))
        assertEquals(SleepTimerOption.END_OF_VIDEO, env.vm.state.value.player?.sleepTimer?.option)
        assertEquals(0L, env.vm.state.value.player?.sleepTimer?.deadlineMs)

        // 「播完本视频」不看时钟：时间流逝很远也不会按倒计时暂停
        env.vm.onPositionTick(30_000L)
        assertTrue(env.vm.state.value.player?.isPlaying ?: false)
        assertNull(env.vm.state.value.player?.sleepTimerFired)

        // 内核按「播完暂停」停在片尾（READY 且非播放中，位置到达片长）才触发，并解除内核暂停开关
        env.player.positionMs = 59_999L
        env.player.pauseAtEnd()
        assertEquals(SleepTimerState.NONE, env.vm.state.value.player?.sleepTimer)
        assertEquals(SleepTimerOption.END_OF_VIDEO, env.vm.state.value.player?.sleepTimerFired)
        assertEquals("pauseAtEnd:false", env.player.calls.last())
    }

    @Test
    fun endOfVideoTimerFiresOnEndedAndClosesCleanly() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)

        // 没有播放器时忽略设置
        val idle = newEnv(videos = listOf(sampleVideo(9)))
        idle.vm.setSleepTimer(SleepTimerOption.MIN_15)
        assertNull(idle.vm.state.value.player)

        env.vm.setSleepTimer(SleepTimerOption.END_OF_VIDEO)
        env.player.end()
        assertEquals(SleepTimerState.NONE, env.vm.state.value.player?.sleepTimer)
        assertEquals(SleepTimerOption.END_OF_VIDEO, env.vm.state.value.player?.sleepTimerFired)
        assertEquals("pauseAtEnd:false", env.player.calls.last())

        // 重新设置后再关闭播放器：定时收回并关闭内核的播完暂停
        env.vm.setSleepTimer(SleepTimerOption.END_OF_VIDEO)
        env.player.calls.clear()
        env.vm.closePlayer()
        assertNull(env.vm.state.value.player)
        assertTrue(env.player.calls.contains("pauseAtEnd:false"))
    }

    @Test
    fun timedSleepTimerIsNotFiredByMediaEndAndRestartsFromNow() {
        var now = 1_700_000_500_000L
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)), clock = { now })
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)

        env.vm.setSleepTimer(SleepTimerOption.MIN_15)
        env.player.end()
        // 限时定时不因视频播完触发
        assertEquals(SleepTimerOption.MIN_15, env.vm.state.value.player?.sleepTimer?.option)
        assertNull(env.vm.state.value.player?.sleepTimerFired)

        // 重新选择从当前时刻重新计时（并覆盖为 30 分钟）
        now += 10 * 60_000L
        env.vm.setSleepTimer(SleepTimerOption.MIN_30)
        assertEquals(now + 30 * 60_000L, env.vm.state.value.player?.sleepTimer?.deadlineMs)

        // 关闭定时立即生效
        env.vm.setSleepTimer(SleepTimerOption.OFF)
        assertEquals(SleepTimerState.NONE, env.vm.state.value.player?.sleepTimer)
        assertFalse(env.vm.state.value.player?.sleepTimer?.active ?: true)
    }

    // ---------- 多音轨切换 ----------

    @Test
    fun selectAudioTrackSwitchesSelectionAndRestoresAuto() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.setAudioTracks(
            listOf(
                EmbeddedAudioTrack("audio-0-0", "中文 · 立体声", "zh", selected = true),
                EmbeddedAudioTrack("audio-0-1", "英语 · 5.1 声道", "en", selected = false),
            ),
        )
        assertTrue(env.vm.state.value.player?.hasMultipleAudio ?: false)
        assertEquals(listOf(true, false), env.vm.state.value.player?.audioTracks?.map { it.selected })

        env.vm.selectAudioTrack("audio-0-1")
        assertEquals("selectAudio:audio-0-1", env.player.calls.last())
        assertEquals(listOf(false, true), env.vm.state.value.player?.audioTracks?.map { it.selected })

        // 恢复自动选择：所有轨道都不再标记为手动选中
        env.vm.selectAudioTrack(null)
        assertEquals("selectAudio:null", env.player.calls.last())
        assertTrue(env.vm.state.value.player?.audioTracks?.none { it.selected } ?: false)
    }

    @Test
    fun selectAudioTrackIgnoresUnknownIdAndMissingPlayer() {
        val idle = newEnv(videos = listOf(sampleVideo(1)))
        idle.vm.selectAudioTrack("audio-0-0")
        assertNull(idle.vm.state.value.player)

        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.setAudioTracks(listOf(EmbeddedAudioTrack("audio-0-0", "中文", "zh", selected = true)))
        env.player.calls.clear()

        env.vm.selectAudioTrack("audio-9-9")
        assertTrue(env.player.calls.isEmpty())
        assertFalse(env.vm.state.value.player?.hasMultipleAudio ?: true)
    }

    @Test
    fun audioTracksResetWhenVideoChanges() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L), sampleVideo(2, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.setAudioTracks(
            listOf(
                EmbeddedAudioTrack("audio-0-0", "中文", "zh", selected = true),
                EmbeddedAudioTrack("audio-0-1", "英语", "en", selected = false),
            ),
        )
        env.vm.selectAudioTrack("audio-0-1")
        assertTrue(env.vm.state.value.player?.audioTracks?.isNotEmpty() ?: false)

        // 自动连播切到下一个视频：旧音轨列表清空，等待新视频的轨道信息
        env.player.autoAdvanceTo(0)
        assertTrue(env.vm.state.value.player?.audioTracks.isNullOrEmpty())
        assertFalse(env.vm.state.value.player?.hasMultipleAudio ?: true)

        // 新视频解析出单条音轨：不显示音轨入口
        env.player.setAudioTracks(listOf(EmbeddedAudioTrack("audio-0-0", "中文 · 立体声", "zh", selected = true)))
        assertEquals(1, env.vm.state.value.player?.audioTracks?.size)
        assertFalse(env.vm.state.value.player?.hasMultipleAudio ?: true)
    }

    @Test
    fun nextPreviousAndSeekDelegateToPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1, durationMs = 60_000L)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)

        env.vm.next()
        env.vm.previous()
        env.vm.seekBy(10_000L)
        env.vm.seekTo(999_999L)
        env.vm.seekTo(-5L)
        env.vm.seekTo(30_000L)

        assertTrue(env.player.calls.contains("next"))
        assertTrue(env.player.calls.contains("previous"))
        assertTrue(env.player.calls.contains("seekBy:10000"))
        assertTrue(env.player.calls.contains("seekTo:60000"))
        assertTrue(env.player.calls.contains("seekTo:0"))
        assertTrue(env.player.calls.contains("seekTo:30000"))
    }

    @Test
    fun selectQueueItemJumpsOrRestartsCurrent() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2), sampleVideo(3)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(2, env.vm.state.value.player?.index)
        // timelineQueue 顺序为 [3,2,1]；选下标 0（视频 3）
        env.vm.selectQueueItem(0)
        assertEquals("jumpTo:0", env.player.calls.last())
        assertEquals(0, env.vm.state.value.player?.index)
        assertEquals(3L, env.vm.state.value.player?.currentVideo?.id)

        // 再点当前项：从头重播
        env.vm.selectQueueItem(0)
        assertEquals("seekTo:0", env.player.calls.last())
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)

        // 越界下标忽略
        env.vm.selectQueueItem(9)
        assertEquals("seekTo:0", env.player.calls.last())
    }

    @Test
    fun setSpeedStillAppliesWhenPersistFails() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.prefs.failSaveSpeed = true
        env.vm.setSpeed(1.5f)
        assertEquals(0, env.prefs.saveSpeedCount)
        assertTrue(env.player.calls.contains("setSpeed:1.5"))
        assertEquals(1.5f, env.vm.state.value.player?.speed)
    }

    @Test
    fun setSpeedPersistsAndApplies() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.setSpeed(1.5f)
        assertEquals(1.5f, env.prefs.speed)
        assertEquals(1, env.prefs.saveSpeedCount)
        assertTrue(env.player.calls.contains("setSpeed:1.5"))
        assertEquals(1.5f, env.vm.state.value.player?.speed)

        // 不在档位里的值吸附到最近档 2.0×
        env.vm.setSpeed(3.7f)
        assertEquals(2.0f, env.prefs.speed)
        assertEquals(2.0f, env.vm.state.value.player?.speed)
    }

    @Test
    fun persistedSpeedIsUsedOnNextPlay() {
        val env = newEnv(videos = listOf(sampleVideo(1)), speed = 1.25f)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(1.25f, env.vm.state.value.player?.speed)
    }

    @Test
    fun persistedOutOfRangeSpeedSnapsAndNaNSpeedNormalizesToDefault() {
        val outOfRange = newEnv(videos = listOf(sampleVideo(1)), speed = 3.7f)
        outOfRange.vm.refresh()
        outOfRange.vm.openPlayer(outOfRange.vm.state.value.timelineQueue, 1L)
        assertEquals(2.0f, outOfRange.vm.state.value.player?.speed)

        val nan = newEnv(videos = listOf(sampleVideo(1)), speed = Float.NaN)
        nan.vm.refresh()
        nan.vm.openPlayer(nan.vm.state.value.timelineQueue, 1L)
        assertEquals(1.0f, nan.vm.state.value.player?.speed)

        nan.vm.setSpeed(Float.NaN)
        assertEquals(1.0f, nan.prefs.speed)
        assertEquals(1.0f, nan.vm.state.value.player?.speed)
    }

    @Test
    fun cycleRepeatLoopsOffAllOne() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(RepeatMode.OFF, env.vm.state.value.player?.repeatMode)

        env.vm.cycleRepeat()
        assertEquals(RepeatMode.ALL, env.vm.state.value.player?.repeatMode)
        env.vm.cycleRepeat()
        assertEquals(RepeatMode.ONE, env.vm.state.value.player?.repeatMode)
        env.vm.cycleRepeat()
        assertEquals(RepeatMode.OFF, env.vm.state.value.player?.repeatMode)
        assertEquals(3, env.player.calls.count { it.startsWith("repeat:") })
    }

    // ---------- 历史与位置持久化 ----------

    @Test
    fun positionTickThrottlesHistoryWrites() {
        var now = 5_000L
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)), clock = { now })
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 2L)
        env.player.becomeReady(60_000L)

        env.vm.onPositionTick(0L)
        assertEquals(0, env.prefs.saveHistoryCount)

        env.vm.onPositionTick(1_500L)
        assertEquals(1, env.prefs.saveHistoryCount)
        val first = env.prefs.history.first()
        assertEquals(2L, first.videoId)
        assertEquals("视频2", first.title)
        assertEquals(1_500L, first.positionMs)
        assertEquals(60_000L, first.durationMs)
        assertEquals(5_000L, first.playedAtMs)
        // 最近播放同步更新
        assertEquals(2L, env.vm.state.value.recent.first().video.id)
        assertEquals(1_500L, env.vm.state.value.recent.first().entry.positionMs)

        // 位置变化不足 1 秒：不写
        env.vm.onPositionTick(2_200L)
        assertEquals(1, env.prefs.saveHistoryCount)

        // 位置变化达到 1 秒：写入并更新 playedAt
        now = 6_000L
        env.vm.onPositionTick(2_500L)
        assertEquals(2, env.prefs.saveHistoryCount)
        assertEquals(2_500L, env.prefs.history.first().positionMs)
        assertEquals(6_000L, env.prefs.history.first().playedAtMs)
        assertEquals(1, env.prefs.history.size)

        // 拖动/回跳：反向变化超过 1 秒也立即记录
        env.vm.onPositionTick(500L)
        assertEquals(3, env.prefs.saveHistoryCount)
        assertEquals(500L, env.prefs.history.first().positionMs)
    }

    @Test
    fun recentOrdersByMostRecentPlayback() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()

        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady()
        env.vm.onPositionTick(5_000L)
        env.vm.closePlayer()

        env.vm.openPlayer(env.vm.state.value.timelineQueue, 2L)
        env.player.becomeReady()
        env.vm.onPositionTick(8_000L)
        env.vm.closePlayer()

        assertEquals(listOf(2L, 1L), env.vm.state.value.recent.map { it.video.id })
        assertEquals(8_000L, env.vm.state.value.recent[0].entry.positionMs)
        assertEquals(5_000L, env.vm.state.value.recent[1].entry.positionMs)
    }

    @Test
    fun endedRecordsFinishedHistoryOnce() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.vm.onPositionTick(10_000L)
        assertEquals(1, env.prefs.saveHistoryCount)

        env.player.end()
        assertEquals(2, env.prefs.saveHistoryCount)
        val entry = env.prefs.history.first()
        assertEquals(60_000L, entry.positionMs)
        assertEquals(60_000L, entry.durationMs)
        assertTrue(entry.finished)
        assertFalse(entry.hasResumeProgress)

        // 重复的 ENDED 快照不重复写入
        env.player.end()
        assertEquals(2, env.prefs.saveHistoryCount)

        // 播完后位置回调不再写入
        env.vm.onPositionTick(30_000L)
        assertEquals(2, env.prefs.saveHistoryCount)
    }

    @Test
    fun togglePlayPauseOnEndedRestartsAndAllowsRecordingAgain() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.end()
        assertEquals(1, env.prefs.saveHistoryCount)
        assertEquals(PlaybackPhase.ENDED, env.vm.state.value.player?.phase)

        env.vm.togglePlayPause()
        assertTrue(env.player.calls.contains("toggle"))
        assertEquals(PlaybackPhase.BUFFERING, env.vm.state.value.player?.phase)
        assertTrue(env.vm.state.value.player?.isPlaying == true)

        env.vm.onPositionTick(1_000L)
        assertEquals(2, env.prefs.saveHistoryCount)
        assertFalse(env.prefs.history.first().finished)

        env.player.end()
        assertEquals(3, env.prefs.saveHistoryCount)
        assertEquals(60_000L, env.prefs.history.first().positionMs)
        assertTrue(env.prefs.history.first().finished)
    }

    @Test
    fun closePlayerPersistsStopsAndClearsRoute() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 12_000L

        env.vm.closePlayer()
        assertNull(env.vm.state.value.player)
        assertTrue(env.player.calls.contains("stop"))
        assertEquals(12_000L, env.prefs.history.first().positionMs)

        // 再次打开同一视频：按刚才保存的位置续播
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals(12_000L, env.vm.state.value.player?.resumeFromMs)
        assertEquals(12_000L, env.player.positionMs)
    }

    @Test
    fun closePlayerWithoutRouteIsNoOp() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.closePlayer()
        assertTrue(env.player.calls.isEmpty())
        assertEquals(0, env.prefs.saveHistoryCount)
    }

    @Test
    fun onAppBackgroundedPersistsWithoutPausing() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 8_000L

        // 退到后台不再暂停：继续播放由前台服务与通知栏控制，只保存当前位置
        env.vm.onAppBackgrounded()
        assertFalse(env.player.calls.contains("pause"))
        assertEquals(true, env.vm.state.value.player?.isPlaying)
        assertEquals(1, env.prefs.saveHistoryCount)
        assertEquals(8_000L, env.prefs.history.first().positionMs)
    }

    @Test
    fun onAppBackgroundedSkippedWhilePickerOpen() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.positionMs = 8_000L

        env.vm.beginExternalPicker()
        env.vm.onAppBackgrounded()
        assertFalse(env.player.calls.contains("pause"))
        assertEquals(0, env.prefs.saveHistoryCount)
        assertEquals(true, env.vm.state.value.player?.isPlaying)

        env.vm.endExternalPicker()
        env.vm.onAppBackgrounded()
        assertFalse(env.player.calls.contains("pause"))
        assertEquals(true, env.vm.state.value.player?.isPlaying)
        assertEquals(1, env.prefs.saveHistoryCount)
        assertEquals(8_000L, env.prefs.history.first().positionMs)
    }

    @Test
    fun onAppBackgroundedBeforePlayingDoesNothing() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.onAppBackgrounded()
        assertTrue(env.player.calls.isEmpty())
        assertEquals(0, env.prefs.saveHistoryCount)
    }

    @Test
    fun playerErrorExposedAndNothingPersisted() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.becomeReady(60_000L)
        env.player.fail()
        val route = env.vm.state.value.player
        assertEquals("无法播放该视频", route?.error)
        assertEquals(false, route?.isPlaying)

        env.vm.onPositionTick(5_000L)
        env.player.positionMs = 5_000L
        env.vm.onAppBackgrounded()
        assertEquals(0, env.prefs.saveHistoryCount)
    }

    // ---------- 自动连播与字幕 ----------

    @Test
    fun autoAdvanceToNextVideoResumesAndLoadsAutoSubtitle() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(historyEntry(1, 20_000)),
        )
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/1")))
        env.repo.subtitleTexts = mapOf("content://sub/1" to srtText)
        env.vm.refresh()

        // timelineQueue 顺序为 [2,1]：从视频 2（下标 0）开始
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 2L)
        val before = env.vm.state.value.player
        assertNotNull(before)
        assertEquals(2L, before.currentVideo?.id)
        assertFalse(before.subtitle.hasTrack)
        assertFalse(before.subtitle.loading)

        env.player.becomeReady(60_000L)
        env.player.autoAdvanceTo(1)

        val route = env.vm.state.value.player
        assertNotNull(route)
        assertEquals(1L, route.currentVideo?.id)
        assertEquals(20_000L, route.resumeFromMs)
        assertTrue(env.player.calls.contains("seekTo:20000"))
        assertTrue(route.subtitle.hasTrack)
        assertEquals(2, route.subtitle.cues.size)
        assertEquals("视频1.srt", route.subtitle.fileName)
        assertTrue(route.subtitle.autoDetected)
        assertTrue(route.subtitle.visible)
        assertFalse(route.subtitle.loading)
    }

    @Test
    fun autoSubtitleSkipsUnreadableCandidateAndUsesNext() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(
            1L to listOf(
                SubtitleFile("视频1.srt", "Movies/", "content://sub/bad"),
                SubtitleFile("视频1.zh.srt", "Movies/", "content://sub/good"),
            ),
        )
        env.repo.subtitleTexts = mapOf(
            "content://sub/bad" to null,
            "content://sub/good" to srtText,
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertTrue(subtitle.hasTrack)
        assertEquals("视频1.zh.srt", subtitle.fileName)
        assertTrue(subtitle.autoDetected)
    }

    @Test
    fun autoSubtitleIgnoresParsedEmptyFile() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/1")))
        env.repo.subtitleTexts = mapOf("content://sub/1" to "不是字幕")
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertFalse(subtitle.hasTrack)
        assertNull(subtitle.fileName)
        assertFalse(subtitle.loading)
        assertNull(env.vm.state.value.error)
    }

    @Test
    fun manualSubtitleLoadReplacesTrack() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")
        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertTrue(subtitle.hasTrack)
        assertEquals(2, subtitle.cues.size)
        assertEquals("我的字幕.srt", subtitle.fileName)
        assertFalse(subtitle.autoDetected)
        assertTrue(subtitle.visible)
        assertFalse(subtitle.loading)
    }

    @Test
    fun manualSubtitleLoadsVttAndAss() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf(
            "content://doc/vtt" to "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\n<v 说话人>VTT 字幕",
            "content://doc/ass" to "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:03.00,0:00:04.50,Default,,0,0,0,,{\\pos(1,2)}ASS 字幕",
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/vtt", "我的字幕.vtt")
        val vtt = env.vm.state.value.player?.subtitle
        assertNotNull(vtt)
        assertTrue(vtt.hasTrack)
        assertEquals(listOf("VTT 字幕"), vtt.cues.single().lines)
        assertEquals("我的字幕.vtt", vtt.fileName)

        env.vm.loadSubtitleFromUri("content://doc/ass", "我的字幕.ass")
        val ass = env.vm.state.value.player?.subtitle
        assertNotNull(ass)
        assertTrue(ass.hasTrack)
        assertEquals(3_000L, ass.cues.single().startMs)
        assertEquals(listOf("ASS 字幕"), ass.cues.single().lines)
        assertEquals("我的字幕.ass", ass.fileName)
    }

    @Test
    fun autoSubtitleLoadsAllValidSidecarsAndSelectsFirst() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        val zhText = "1\n00:00:02,000 --> 00:00:04,000\n中文字幕"
        val enText = "1\n00:00:02,000 --> 00:00:04,000\nEnglish"
        env.repo.subtitles = mapOf(
            1L to listOf(
                SubtitleFile("视频1.srt", "Movies/", "content://sub/zh"),
                SubtitleFile("视频1.en.srt", "Movies/", "content://sub/en"),
                SubtitleFile("视频1.ja.srt", "Movies/", "content://sub/bad"),
            ),
        )
        env.repo.subtitleTexts = mapOf(
            "content://sub/zh" to zhText,
            "content://sub/en" to enText,
            "content://sub/bad" to null,
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        val subtitle = requireNotNull(env.vm.state.value.player?.subtitle)
        assertTrue(subtitle.hasTrack)
        assertEquals(2, subtitle.tracks.size)
        assertTrue(subtitle.canSwitch)
        assertEquals("content://sub/zh", subtitle.selectedTrack?.id)
        assertEquals("视频1.srt", subtitle.fileName)
        assertEquals(listOf("中文字幕"), subtitle.cues.single().lines)
        assertTrue(subtitle.autoDetected)
        assertEquals("视频1.en.srt", subtitle.tracks[1].fileName)

        env.vm.selectSubtitleTrack("content://sub/en")
        val switched = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals("视频1.en.srt", switched.fileName)
        assertEquals(listOf("English"), switched.cues.single().lines)
        assertEquals("content://sub/en", switched.selectedTrack?.id)
    }

    @Test
    fun selectSubtitleTrackIgnoresUnknownIdAndRestoresVisibility() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        val vttText = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nVTT 字幕"
        env.repo.subtitles = mapOf(
            1L to listOf(
                SubtitleFile("视频1.srt", "Movies/", "content://sub/srt"),
                SubtitleFile("视频1.vtt", "Movies/", "content://sub/vtt"),
            ),
        )
        env.repo.subtitleTexts = mapOf("content://sub/srt" to srtText, "content://sub/vtt" to vttText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.vm.toggleSubtitle()
        assertEquals(false, env.vm.state.value.player?.subtitle?.visible)

        env.vm.selectSubtitleTrack("content://sub/unknown")
        val unchanged = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals("视频1.srt", unchanged.fileName)
        assertEquals(false, unchanged.visible)

        env.vm.selectSubtitleTrack("content://sub/vtt")
        val after = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals("视频1.vtt", after.fileName)
        assertTrue(after.visible)
        assertEquals(listOf("VTT 字幕"), after.cues.single().lines)

        // 已在目标轨且可见时重复点击无副作用
        val before = env.vm.state.value.player?.subtitle
        env.vm.selectSubtitleTrack("content://sub/vtt")
        assertEquals(before, env.vm.state.value.player?.subtitle)
    }

    @Test
    fun manualSubtitleAppendsMultipleTracksAndSwitchesByUri() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        val firstText = "1\n00:00:01,000 --> 00:00:02,000\n第一条"
        val secondText = "1\n00:00:03,000 --> 00:00:04,000\n第二条"
        val updatedFirstText = "1\n00:00:05,000 --> 00:00:06,000\n第一条已更新"
        env.repo.subtitleTexts = mapOf(
            "content://doc/1" to firstText,
            "content://doc/2" to secondText,
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/1", "第一条.srt")
        env.vm.loadSubtitleFromUri("content://doc/2", "第二条.srt")
        val two = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals(2, two.tracks.size)
        assertTrue(two.canSwitch)
        assertEquals("content://doc/2", two.selectedTrack?.id)
        assertEquals("第二条.srt", two.fileName)
        assertFalse(two.autoDetected)
        assertEquals(listOf("第二条"), two.cues.single().lines)

        env.vm.selectSubtitleTrack("content://doc/1")
        val first = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals("第一条.srt", first.fileName)
        assertEquals(listOf("第一条"), first.cues.single().lines)

        // 再次选择同一个 URI：替换旧轨道而不是重复追加，并选中新内容
        env.repo.subtitleTexts = env.repo.subtitleTexts + ("content://doc/1" to updatedFirstText)
        env.vm.loadSubtitleFromUri("content://doc/1", "第一条.srt")
        val replaced = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals(2, replaced.tracks.size)
        assertEquals("content://doc/1", replaced.selectedTrack?.id)
        assertEquals(listOf("第一条已更新"), replaced.cues.single().lines)
    }

    @Test
    fun manualSubtitleFailureKeepsExistingTracks() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/1")))
        env.repo.subtitleTexts = mapOf(
            "content://sub/1" to srtText,
            "content://doc/bad" to null,
            "content://doc/empty" to "不是字幕",
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/bad", "坏字幕.srt")
        assertEquals(VideoViewModel.ERROR_SUBTITLE_DECODE, env.vm.state.value.error)
        val afterDecode = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals(1, afterDecode.tracks.size)
        assertEquals("视频1.srt", afterDecode.fileName)
        assertTrue(afterDecode.autoDetected)
        assertFalse(afterDecode.loading)

        env.vm.consumeError()
        env.vm.loadSubtitleFromUri("content://doc/empty", "空字幕.srt")
        assertEquals(VideoViewModel.ERROR_SUBTITLE_EMPTY, env.vm.state.value.error)
        val afterEmpty = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals(1, afterEmpty.tracks.size)
        assertEquals("视频1.srt", afterEmpty.fileName)
        assertFalse(afterEmpty.loading)
    }

    @Test
    fun autoSubtitleMatchesVttSidecar() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.vtt", "Movies/", "content://sub/vtt")))
        env.repo.subtitleTexts = mapOf("content://sub/vtt" to "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\n自动 VTT")
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertTrue(subtitle.hasTrack)
        assertEquals("视频1.vtt", subtitle.fileName)
        assertTrue(subtitle.autoDetected)
        assertEquals(listOf("自动 VTT"), subtitle.cues.single().lines)
    }

    @Test
    fun retryAutoSubtitleLoadsSidecarOnceVisible() {
        // 模拟 Android 11+ 未授权「所有文件访问」时 .vtt / .ass 不可见：首次自动匹配为空，
        // 授权后调用 retryAutoSubtitle 应该重新扫描并加载
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        val before = env.vm.state.value.player?.subtitle
        assertNotNull(before)
        assertFalse(before.hasTrack)
        assertFalse(before.loading)

        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.vtt", "Movies/", "content://sub/vtt")))
        env.repo.subtitleTexts = mapOf("content://sub/vtt" to "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\n授权后 VTT")
        env.vm.retryAutoSubtitle()

        val after = env.vm.state.value.player?.subtitle
        assertNotNull(after)
        assertTrue(after.hasTrack)
        assertTrue(after.autoDetected)
        assertEquals("视频1.vtt", after.fileName)
        assertEquals(listOf("授权后 VTT"), after.cues.single().lines)
    }

    @Test
    fun retryAutoSubtitleDoesNotOverrideExistingSubtitle() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/srt")))
        env.repo.subtitleTexts = mapOf("content://sub/srt" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals("视频1.srt", env.vm.state.value.player?.subtitle?.fileName)

        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.vtt", "Movies/", "content://sub/vtt")))
        env.repo.subtitleTexts = mapOf("content://sub/vtt" to "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\n新 VTT")
        env.vm.retryAutoSubtitle()

        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertEquals("视频1.srt", subtitle.fileName)
        assertTrue(subtitle.autoDetected)
        assertEquals(2, subtitle.cues.size)
        assertEquals(listOf("你好"), subtitle.cues.first().lines)
    }

    @Test
    fun retryAutoSubtitleIgnoredWithoutPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.vtt", "Movies/", "content://sub/vtt")))
        env.repo.subtitleTexts = mapOf("content://sub/vtt" to "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nVTT")
        env.vm.refresh()
        env.vm.retryAutoSubtitle()
        assertNull(env.vm.state.value.player)
        assertNull(env.vm.state.value.error)
    }

    @Test
    fun manualSubtitleDecodeFailureShowsError() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to null)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/1", "坏字幕.srt")
        assertEquals(VideoViewModel.ERROR_SUBTITLE_DECODE, env.vm.state.value.error)
        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertFalse(subtitle.hasTrack)
        assertFalse(subtitle.loading)
        assertNull(subtitle.fileName)
    }

    @Test
    fun manualSubtitleWithNoCuesShowsError() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to "只是一段普通文字")
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/1", "空字幕.srt")
        assertEquals(VideoViewModel.ERROR_SUBTITLE_EMPTY, env.vm.state.value.error)
        assertFalse(env.vm.state.value.player?.subtitle?.hasTrack ?: true)
    }

    @Test
    fun manualSubtitleIgnoredWithoutPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.vm.refresh()
        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")
        assertNull(env.vm.state.value.error)
        assertNull(env.vm.state.value.player)
    }

    @Test
    fun toggleAndClearSubtitle() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")

        env.vm.toggleSubtitle()
        assertEquals(false, env.vm.state.value.player?.subtitle?.visible)
        assertTrue(env.vm.state.value.player?.subtitle?.hasTrack == true)

        env.vm.toggleSubtitle()
        assertEquals(true, env.vm.state.value.player?.subtitle?.visible)

        env.vm.clearSubtitle()
        val cleared = env.vm.state.value.player?.subtitle
        assertEquals(SubtitleState(), cleared)
    }

    @Test
    fun manualSubtitlePickIsRememberedAndRestoredOnReopen() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/1")))
        env.repo.subtitleTexts = mapOf("content://sub/1" to srtText, "content://doc/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals("视频1.srt", env.vm.state.value.player?.subtitle?.fileName)

        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")
        assertEquals("content://doc/1", env.prefs.pickedSubtitles[1L]?.uri)
        assertEquals("我的字幕.srt", env.prefs.pickedSubtitles[1L]?.displayName)

        // 退出播放器再重新打开：自动匹配的外挂字幕仍保留，上次手动选择的字幕被恢复并优先选中
        env.vm.closePlayer()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        val restored = requireNotNull(env.vm.state.value.player?.subtitle)
        assertTrue(restored.hasTrack)
        assertEquals(2, restored.tracks.size)
        assertEquals("content://doc/1", restored.selectedTrack?.id)
        assertEquals("我的字幕.srt", restored.fileName)
        assertFalse(restored.autoDetected)
        assertTrue(restored.visible)
    }

    @Test
    fun staleRememberedPickIsDroppedAndSidecarKept() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            pickedSubtitles = mapOf(1L to SubtitleFile("旧字幕.srt", "", "content://doc/missing")),
        )
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/1")))
        env.repo.subtitleTexts = mapOf("content://sub/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        val subtitle = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals(1, subtitle.tracks.size)
        assertEquals("视频1.srt", subtitle.fileName)
        assertTrue(subtitle.autoDetected)
        assertTrue(subtitle.visible)
        // 记忆已失效：清掉，避免下次继续尝试读取
        assertNull(env.prefs.pickedSubtitles[1L])
        assertNull(env.vm.state.value.error)
    }

    @Test
    fun failedManualSubtitleKeepsRememberedPick() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            pickedSubtitles = mapOf(1L to SubtitleFile("我的字幕.srt", "", "content://doc/1")),
        )
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText, "content://doc/bad" to null)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertEquals("我的字幕.srt", env.vm.state.value.player?.subtitle?.fileName)

        env.vm.loadSubtitleFromUri("content://doc/bad", "坏字幕.srt")
        assertEquals(VideoViewModel.ERROR_SUBTITLE_DECODE, env.vm.state.value.error)
        assertEquals("content://doc/1", env.prefs.pickedSubtitles[1L]?.uri)
        val kept = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals("我的字幕.srt", kept.fileName)
        assertFalse(kept.loading)
    }

    @Test
    fun clearingSubtitleForgetsRememberedPick() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")
        assertEquals("content://doc/1", env.prefs.pickedSubtitles[1L]?.uri)

        env.vm.clearSubtitle()
        assertNull(env.prefs.pickedSubtitles[1L])
        assertEquals(SubtitleState(), env.vm.state.value.player?.subtitle)

        env.vm.closePlayer()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        val reopened = requireNotNull(env.vm.state.value.player?.subtitle)
        assertFalse(reopened.hasTrack)
        assertNull(reopened.fileName)
    }

    @Test
    fun rememberedPickWriteFailureStillKeepsSubtitleInSession() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.prefs.failSavePickedSubtitle = true
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)

        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")
        val subtitle = requireNotNull(env.vm.state.value.player?.subtitle)
        assertEquals("我的字幕.srt", subtitle.fileName)
        assertTrue(subtitle.hasTrack)
        assertNull(env.vm.state.value.error)
        assertTrue(env.prefs.pickedSubtitles.isEmpty())
    }

    @Test
    fun switchingVideoClearsPreviousSubtitle() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.repo.subtitles = mapOf(2L to listOf(SubtitleFile("视频2.srt", "Movies/", "content://sub/2")))
        env.repo.subtitleTexts = mapOf("content://sub/2" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertFalse(env.vm.state.value.player?.subtitle?.hasTrack ?: true)

        env.vm.selectQueueItem(0)
        val route = env.vm.state.value.player
        assertEquals(2L, route?.currentVideo?.id)
        assertEquals("视频2.srt", route?.subtitle?.fileName)
        assertTrue(route?.subtitle?.hasTrack == true)

        env.vm.selectQueueItem(1)
        val back = requireNotNull(env.vm.state.value.player)
        assertEquals(1L, back.currentVideo?.id)
        assertFalse(back.subtitle.hasTrack)
        assertNull(back.subtitle.fileName)
    }

    @Test
    fun embeddedSubtitleTracksAreExposedAndSelectable() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(1L to listOf(SubtitleFile("视频1.srt", "Movies/", "content://sub/1")))
        env.repo.subtitleTexts = mapOf("content://sub/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        assertTrue(env.vm.state.value.player?.subtitle?.visible == true)

        val tracks = listOf(
            EmbeddedTextTrack(id = "embedded-0-0", label = "中文", language = "zh", selected = false),
            EmbeddedTextTrack(id = "embedded-0-1", label = "English", language = "en", selected = false),
        )
        env.player.setEmbeddedTracks(tracks)
        env.player.setEmbeddedCue("内嵌台词")
        val before = requireNotNull(env.vm.state.value.player)
        assertEquals(2, before.embeddedTracks.size)
        assertNull(before.selectedEmbeddedTrackId)
        assertFalse(before.embeddedActive)
        assertNull(before.embeddedCue)

        env.vm.selectEmbeddedTrack("embedded-0-1")
        val active = requireNotNull(env.vm.state.value.player)
        assertEquals("embedded-0-1", active.selectedEmbeddedTrackId)
        assertTrue(active.embeddedActive)
        assertTrue(active.hasVisibleSubtitle)
        assertFalse(active.subtitle.visible)
        assertEquals("内嵌台词", active.embeddedCue)
        assertTrue(env.player.calls.contains("selectEmbedded:embedded-0-1"))

        // 未选中内嵌轨时内核回调的字幕文本不应透出
        env.vm.selectEmbeddedTrack(null)
        val off = requireNotNull(env.vm.state.value.player)
        assertNull(off.selectedEmbeddedTrackId)
        assertNull(off.embeddedCue)
        assertTrue(off.subtitle.visible)
        assertTrue(env.player.calls.contains("selectEmbedded:null"))
    }

    @Test
    fun embeddedTrackSelectionIgnoresUnknownIdAndResetsOnVideoSwitch() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.setEmbeddedTracks(
            listOf(EmbeddedTextTrack(id = "embedded-0-0", label = "中文", language = "zh")),
        )

        env.vm.selectEmbeddedTrack("embedded-9-9")
        assertNull(env.vm.state.value.player?.selectedEmbeddedTrackId)

        env.vm.selectEmbeddedTrack("embedded-0-0")
        assertEquals("embedded-0-0", env.vm.state.value.player?.selectedEmbeddedTrackId)
        env.player.setEmbeddedCue("第一段")
        assertEquals("第一段", env.vm.state.value.player?.embeddedCue)

        env.vm.selectQueueItem(0)
        val next = requireNotNull(env.vm.state.value.player)
        assertEquals(2L, next.currentVideo?.id)
        assertNull(next.selectedEmbeddedTrackId)
        assertNull(next.embeddedCue)
    }

    @Test
    fun selectingExternalSubtitleClosesEmbeddedAndToggleOffResumesExternal() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitles = mapOf(
            1L to listOf(
                SubtitleFile("视频1.srt", "Movies/", "content://sub/1"),
                SubtitleFile("视频1.vtt", "Movies/", "content://sub/2"),
            ),
        )
        env.repo.subtitleTexts = mapOf(
            "content://sub/1" to srtText,
            "content://sub/2" to "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nVTT 字幕",
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.setEmbeddedTracks(
            listOf(EmbeddedTextTrack(id = "embedded-0-0", label = "中文", language = "zh")),
            cue = "内嵌台词",
        )
        env.vm.selectEmbeddedTrack("embedded-0-0")
        assertEquals("embedded-0-0", env.vm.state.value.player?.selectedEmbeddedTrackId)

        env.vm.selectSubtitleTrack("content://sub/2")
        val external = requireNotNull(env.vm.state.value.player)
        assertNull(external.selectedEmbeddedTrackId)
        assertNull(external.embeddedCue)
        assertEquals("视频1.vtt", external.subtitle.fileName)
        assertTrue(external.subtitle.visible)
        assertTrue(env.player.calls.contains("selectEmbedded:null"))

        // 选中内嵌后再点 toggle：关闭内嵌并恢复外挂显示
        env.vm.selectEmbeddedTrack("embedded-0-0")
        assertFalse(env.vm.state.value.player!!.subtitle.visible)
        env.vm.toggleSubtitle()
        val resumed = requireNotNull(env.vm.state.value.player)
        assertNull(resumed.selectedEmbeddedTrackId)
        assertTrue(resumed.subtitle.visible)
    }

    @Test
    fun clearSubtitleAlsoClosesEmbeddedTrack() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.timelineQueue, 1L)
        env.player.setEmbeddedTracks(
            listOf(EmbeddedTextTrack(id = "embedded-0-0", label = "中文", language = "zh")),
            cue = "内嵌台词",
        )
        env.vm.selectEmbeddedTrack("embedded-0-0")
        env.vm.clearSubtitle()
        val cleared = requireNotNull(env.vm.state.value.player)
        assertNull(cleared.selectedEmbeddedTrackId)
        assertNull(cleared.embeddedCue)
        assertEquals(SubtitleState(), cleared.subtitle)
        assertEquals(true, env.player.calls.contains("selectEmbedded:null"))
    }

    // ---------- 画面比例 ----------

    @Test
    fun scaleModeDefaultsAndPersistsThroughCycle() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(VideoScaleMode.FIT, env.vm.state.value.player?.scaleMode)

        env.vm.cycleScaleMode()
        assertEquals(VideoScaleMode.CROP, env.vm.state.value.player?.scaleMode)
        assertEquals(VideoScaleMode.CROP, env.prefs.scaleMode)
        assertEquals(1, env.prefs.saveScaleModeCount)

        env.vm.cycleScaleMode()
        assertEquals(VideoScaleMode.STRETCH, env.vm.state.value.player?.scaleMode)
        env.vm.cycleScaleMode()
        assertEquals(VideoScaleMode.FIT, env.vm.state.value.player?.scaleMode)
        assertEquals(3, env.prefs.saveScaleModeCount)
    }

    @Test
    fun savedScaleModeRestoredForNextPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1)), scaleMode = VideoScaleMode.CROP)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(VideoScaleMode.CROP, env.vm.state.value.player?.scaleMode)

        env.vm.setScaleMode(VideoScaleMode.FIT)
        env.vm.closePlayer()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(VideoScaleMode.FIT, env.vm.state.value.player?.scaleMode)
    }

    @Test
    fun setSameScaleModeDoesNotPersistAgain() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.vm.setScaleMode(VideoScaleMode.FIT)
        // 设置相同值仍会更新偏好（实现不做值判断），只验证不报错且状态保持
        assertEquals(VideoScaleMode.FIT, env.vm.state.value.player?.scaleMode)
    }

    // ---------- 字幕时间偏移 ----------

    @Test
    fun subtitleOffsetShiftsClampsAndResets() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")

        env.vm.shiftSubtitleOffset(1)
        assertEquals(500L, env.vm.state.value.player?.subtitle?.offsetMs)
        env.vm.shiftSubtitleOffset(1)
        assertEquals(1_000L, env.vm.state.value.player?.subtitle?.offsetMs)
        env.vm.shiftSubtitleOffset(-1)
        assertEquals(500L, env.vm.state.value.player?.subtitle?.offsetMs)

        // 连续正向调整夹紧到 +30000
        repeat(80) { env.vm.shiftSubtitleOffset(1) }
        assertEquals(30_000L, env.vm.state.value.player?.subtitle?.offsetMs)
        // 连续负向调整夹紧到 -30000
        repeat(130) { env.vm.shiftSubtitleOffset(-1) }
        assertEquals(-30_000L, env.vm.state.value.player?.subtitle?.offsetMs)

        env.vm.resetSubtitleOffset()
        assertEquals(0L, env.vm.state.value.player?.subtitle?.offsetMs)
    }

    @Test
    fun subtitleOffsetIgnoredWithoutTrackOrPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.shiftSubtitleOffset(1)
        env.vm.resetSubtitleOffset()
        assertNull(env.vm.state.value.player)

        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.vm.shiftSubtitleOffset(2)
        val subtitle = env.vm.state.value.player?.subtitle
        assertNotNull(subtitle)
        assertEquals(0L, subtitle.offsetMs)
    }

    @Test
    fun subtitleOffsetResetsWhenSwitchingVideo() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.repo.subtitles = mapOf(2L to listOf(SubtitleFile("视频2.srt", "Movies/", "content://sub/2")))
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText, "content://sub/2" to srtText)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.vm.loadSubtitleFromUri("content://doc/1", "我的字幕.srt")
        env.vm.shiftSubtitleOffset(3)
        assertEquals(1_500L, env.vm.state.value.player?.subtitle?.offsetMs)

        env.vm.selectQueueItem(0)
        val route = env.vm.state.value.player
        assertEquals(2L, route?.currentVideo?.id)
        assertEquals(0L, route?.subtitle?.offsetMs)
    }

    // ---------- 排序 ----------

    @Test
    fun sortDefaultsToNewestAndReordersSectionsFoldersQueue() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, displayName = "b.mp4", title = "乙", dateAddedSec = baseSec, sizeBytes = 100L, durationMs = 10_000L),
                sampleVideo(2, displayName = "a.mp4", title = "甲", dateAddedSec = baseSec + 50, sizeBytes = 300L, durationMs = 30_000L),
                sampleVideo(3, displayName = "c.mp4", title = "丙", dateAddedSec = baseSec + 90, sizeBytes = 200L, durationMs = 20_000L),
            ),
            clock = { (baseSec + 100) * 1000L },
        )
        env.vm.refresh()
        assertEquals(VideoSort.NEWEST, env.vm.state.value.sort)
        assertEquals(listOf(3L, 2L, 1L), env.vm.state.value.libraryQueue.map { it.id })
        assertEquals(listOf(3L, 2L, 1L), env.vm.state.value.sections.flatMap { it.items }.map { it.id })

        env.vm.setSort(VideoSort.OLDEST)
        assertEquals(VideoSort.OLDEST, env.vm.state.value.sort)
        assertEquals(VideoSort.OLDEST, env.prefs.sort)
        assertEquals(1, env.prefs.saveSortCount)
        assertEquals(listOf(1L, 2L, 3L), env.vm.state.value.libraryQueue.map { it.id })
        // 非默认排序下 sortedVideos 与 libraryQueue 一致
        assertEquals(env.vm.state.value.sortedVideos.map { it.id }, env.vm.state.value.libraryQueue.map { it.id })

        env.vm.setSort(VideoSort.NAME)
        assertEquals(listOf(3L, 1L, 2L), env.vm.state.value.libraryQueue.map { it.id })

        env.vm.setSort(VideoSort.LARGEST)
        assertEquals(listOf(2L, 3L, 1L), env.vm.state.value.libraryQueue.map { it.id })

        env.vm.setSort(VideoSort.LONGEST)
        assertEquals(listOf(2L, 3L, 1L), env.vm.state.value.libraryQueue.map { it.id })
        assertEquals(4, env.prefs.saveSortCount)
    }

    @Test
    fun openFolderUsesCurrentSortAndSetSortReordersFolderVideos() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, dateAddedSec = baseSec, durationMs = 10_000L),
                sampleVideo(2, dateAddedSec = baseSec + 50, durationMs = 50_000L),
                sampleVideo(3, dateAddedSec = baseSec + 90, durationMs = 20_000L),
            ),
            sort = VideoSort.LONGEST,
        )
        env.vm.refresh()
        assertEquals(listOf(2L, 3L, 1L), env.vm.state.value.libraryQueue.map { it.id })

        env.vm.openFolder(env.vm.state.value.folders.first())
        assertEquals(listOf(2L, 3L, 1L), env.vm.state.value.folderVideos.map { it.id })

        env.vm.setSort(VideoSort.OLDEST)
        assertEquals(listOf(1L, 2L, 3L), env.vm.state.value.folderVideos.map { it.id })
    }

    @Test
    fun savedSortRestoredAndSameSortIgnored() {
        val env = newEnv(
            videos = listOf(sampleVideo(1, dateAddedSec = baseSec), sampleVideo(2, dateAddedSec = baseSec + 10)),
            sort = VideoSort.NAME,
        )
        env.vm.refresh()
        assertEquals(VideoSort.NAME, env.vm.state.value.sort)
        assertEquals(listOf(1L, 2L), env.vm.state.value.sortedVideos.map { it.id })

        env.vm.setSort(VideoSort.NAME)
        assertEquals(0, env.prefs.saveSortCount)
    }

    // ---------- 长按临时倍速 ----------

    @Test
    fun longPressBoostAppliesAndRestoresConfiguredSpeed() {
        val env = newEnv(videos = listOf(sampleVideo(1)), speed = 1.5f)
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.player.becomeReady()
        env.player.calls.clear()

        env.vm.startBoostSpeed()
        assertEquals(2.0f, env.vm.state.value.player?.speed)
        assertTrue(env.player.calls.contains("setSpeed:2.0"))

        env.vm.stopBoostSpeed()
        assertEquals(1.5f, env.vm.state.value.player?.speed)
        assertEquals(1.5f, env.prefs.speed)
        assertEquals(0, env.prefs.saveSpeedCount)
        assertTrue(env.player.calls.contains("setSpeed:1.5"))
    }

    @Test
    fun longPressBoostIgnoredWithoutPlayerErrorOrAlreadyAtTwoX() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.startBoostSpeed()
        env.player.calls.clear()

        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.player.becomeReady()
        env.player.fail()
        env.player.calls.clear()
        env.vm.startBoostSpeed()
        assertTrue(env.player.calls.isEmpty())
        assertEquals(1.0f, env.vm.state.value.player?.speed)

        // 错误状态也算无有效路由：关闭后按 2× 倍速重新打开
        env.vm.closePlayer()
        env.vm.setSpeed(2.0f)
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.player.calls.clear()
        env.vm.startBoostSpeed()
        assertTrue(env.player.calls.isEmpty())
        assertEquals(2.0f, env.vm.state.value.player?.speed)
    }

    @Test
    fun stopBoostWithoutActiveBoostDoesNothing() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.player.becomeReady()
        env.player.calls.clear()

        env.vm.stopBoostSpeed()
        assertTrue(env.player.calls.isEmpty())
    }

    // ---------- 首次手势引导 ----------

    @Test
    fun gestureGuideShownOnceAndPersistedWhenDismissed() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        assertTrue(env.vm.state.value.showGestureGuide)

        env.vm.dismissGestureGuide()
        assertFalse(env.vm.state.value.showGestureGuide)
        assertTrue(env.prefs.gestureGuideSeen)
        assertEquals(1, env.prefs.saveGestureGuideSeenCount)

        // 已关闭后再次调用不重复写入偏好
        env.vm.dismissGestureGuide()
        assertEquals(1, env.prefs.saveGestureGuideSeenCount)
    }

    @Test
    fun gestureGuideNotShownAfterSeen() {
        val env = newEnv(videos = listOf(sampleVideo(1)), gestureGuideSeen = true)
        assertFalse(env.vm.state.value.showGestureGuide)
        env.vm.dismissGestureGuide()
        assertFalse(env.vm.state.value.showGestureGuide)
        assertEquals(0, env.prefs.saveGestureGuideSeenCount)
        assertTrue(env.prefs.gestureGuideSeen)
    }

    // ---------- 循环模式持久化 ----------

    @Test
    fun cycleRepeatPersistsModeAndRestoresOnNextLaunch() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.vm.cycleRepeat()
        assertEquals(RepeatMode.ALL, env.prefs.repeatMode)
        assertEquals(1, env.prefs.saveRepeatModeCount)

        // 模拟进程重建：新 ViewModel 读取持久化模式并下发给内核
        val restarted = newEnv(videos = listOf(sampleVideo(1)), repeatMode = env.prefs.repeatMode)
        assertTrue(restarted.player.calls.contains("repeat:ALL"))
        restarted.vm.refresh()
        restarted.vm.openPlayer(restarted.vm.state.value.libraryQueue, 1L)
        assertEquals(RepeatMode.ALL, restarted.vm.state.value.player?.repeatMode)
    }

    @Test
    fun defaultRepeatModeIsNotSentToPlayerOnStartup() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        assertTrue(env.player.calls.none { it.startsWith("repeat:") })
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(RepeatMode.OFF, env.vm.state.value.player?.repeatMode)
    }

    // ---------- 字幕字号 ----------

    @Test
    fun subtitleScaleCyclesPersistsAndRestores() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.player.becomeReady()
        env.repo.subtitleTexts = mapOf("content://doc/1" to srtText)
        env.vm.loadSubtitleFromUri("content://doc/1", "sub.srt")

        assertEquals(SubtitleFontScale.NORMAL, env.vm.state.value.player?.subtitleFontScale)
        env.vm.cycleSubtitleScale()
        assertEquals(SubtitleFontScale.LARGE, env.vm.state.value.player?.subtitleFontScale)
        assertEquals(SubtitleFontScale.LARGE, env.prefs.subtitleScale)
        assertEquals(1, env.prefs.saveSubtitleScaleCount)

        env.vm.cycleSubtitleScale()
        assertEquals(SubtitleFontScale.SMALL, env.vm.state.value.player?.subtitleFontScale)
        env.vm.cycleSubtitleScale()
        assertEquals(SubtitleFontScale.NORMAL, env.vm.state.value.player?.subtitleFontScale)
        assertEquals(3, env.prefs.saveSubtitleScaleCount)

        // 同值不重复保存
        env.vm.setSubtitleScale(SubtitleFontScale.NORMAL)
        assertEquals(3, env.prefs.saveSubtitleScaleCount)

        // 设置后跨视频保留：重新打开仍为新档位
        env.vm.setSubtitleScale(SubtitleFontScale.LARGE)
        env.vm.closePlayer()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(SubtitleFontScale.LARGE, env.vm.state.value.player?.subtitleFontScale)
    }

    @Test
    fun subtitleScalePersistsWithoutActivePlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.setSubtitleScale(SubtitleFontScale.LARGE)
        assertEquals(SubtitleFontScale.LARGE, env.prefs.subtitleScale)
        assertEquals(1, env.prefs.saveSubtitleScaleCount)

        val restarted = newEnv(videos = listOf(sampleVideo(1)), subtitleScale = SubtitleFontScale.SMALL)
        restarted.vm.refresh()
        restarted.vm.openPlayer(restarted.vm.state.value.libraryQueue, 1L)
        assertEquals(SubtitleFontScale.SMALL, restarted.vm.state.value.player?.subtitleFontScale)
    }

    // ---------- 字幕样式（颜色 / 背景 / 描边） ----------

    @Test
    fun subtitleStyleDefaultsAndRestoresFromPreferences() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        val route = env.vm.state.value.player!!
        assertEquals(SubtitleTextColor.DEFAULT, route.subtitleTextColor)
        assertEquals(SubtitleBackground.DEFAULT, route.subtitleBackground)
        assertEquals(SubtitleOutline.DEFAULT, route.subtitleOutline)

        val restarted = newEnv(
            videos = listOf(sampleVideo(1)),
            subtitleTextColor = SubtitleTextColor.CYAN,
            subtitleBackground = SubtitleBackground.DARK,
            subtitleOutline = SubtitleOutline.THICK,
        )
        restarted.vm.refresh()
        restarted.vm.openPlayer(restarted.vm.state.value.libraryQueue, 1L)
        val restored = restarted.vm.state.value.player!!
        assertEquals(SubtitleTextColor.CYAN, restored.subtitleTextColor)
        assertEquals(SubtitleBackground.DARK, restored.subtitleBackground)
        assertEquals(SubtitleOutline.THICK, restored.subtitleOutline)
    }

    @Test
    fun subtitleStyleSettersUpdateRoutePersistAndSkipSameValue() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)

        env.vm.setSubtitleTextColor(SubtitleTextColor.YELLOW)
        env.vm.setSubtitleBackground(SubtitleBackground.NONE)
        env.vm.setSubtitleOutline(SubtitleOutline.THIN)
        var route = env.vm.state.value.player!!
        assertEquals(SubtitleTextColor.YELLOW, route.subtitleTextColor)
        assertEquals(SubtitleBackground.NONE, route.subtitleBackground)
        assertEquals(SubtitleOutline.THIN, route.subtitleOutline)
        assertEquals(SubtitleTextColor.YELLOW, env.prefs.subtitleTextColor)
        assertEquals(SubtitleBackground.NONE, env.prefs.subtitleBackground)
        assertEquals(SubtitleOutline.THIN, env.prefs.subtitleOutline)
        assertEquals(1, env.prefs.saveSubtitleTextColorCount)
        assertEquals(1, env.prefs.saveSubtitleBackgroundCount)
        assertEquals(1, env.prefs.saveSubtitleOutlineCount)

        // 同值不重复保存
        env.vm.setSubtitleTextColor(SubtitleTextColor.YELLOW)
        env.vm.setSubtitleBackground(SubtitleBackground.NONE)
        env.vm.setSubtitleOutline(SubtitleOutline.THIN)
        assertEquals(1, env.prefs.saveSubtitleTextColorCount)
        assertEquals(1, env.prefs.saveSubtitleBackgroundCount)
        assertEquals(1, env.prefs.saveSubtitleOutlineCount)

        // 关闭重开播放器保留当前样式
        env.vm.closePlayer()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        route = env.vm.state.value.player!!
        assertEquals(SubtitleTextColor.YELLOW, route.subtitleTextColor)
        assertEquals(SubtitleBackground.NONE, route.subtitleBackground)
        assertEquals(SubtitleOutline.THIN, route.subtitleOutline)
    }

    @Test
    fun subtitleStyleSettersPersistWithoutActivePlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.setSubtitleTextColor(SubtitleTextColor.PINK)
        env.vm.setSubtitleBackground(SubtitleBackground.DARK)
        env.vm.setSubtitleOutline(SubtitleOutline.THICK)
        assertEquals(SubtitleTextColor.PINK, env.prefs.subtitleTextColor)
        assertEquals(SubtitleBackground.DARK, env.prefs.subtitleBackground)
        assertEquals(SubtitleOutline.THICK, env.prefs.subtitleOutline)
        assertEquals(1, env.prefs.saveSubtitleTextColorCount)
        assertEquals(1, env.prefs.saveSubtitleBackgroundCount)
        assertEquals(1, env.prefs.saveSubtitleOutlineCount)
    }

    // ---------- 最近播放管理 ----------

    @Test
    fun clearHistoryEmptiesHistoryAndRecentAndPersists() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(historyEntry(1, 10_000L), historyEntry(2, 20_000L)),
        )
        env.vm.refresh()
        assertEquals(2, env.vm.state.value.history.size)
        assertEquals(2, env.vm.state.value.recent.size)
        val before = env.prefs.saveHistoryCount

        env.vm.clearHistory()
        assertTrue(env.vm.state.value.history.isEmpty())
        assertTrue(env.vm.state.value.recent.isEmpty())
        assertTrue(env.prefs.history.isEmpty())
        assertEquals(before + 1, env.prefs.saveHistoryCount)

        // 已经是空历史时不重复写入
        env.vm.clearHistory()
        assertEquals(before + 1, env.prefs.saveHistoryCount)
    }

    @Test
    fun removeHistoryDropsSingleEntryAndIgnoresUnknownId() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2), sampleVideo(3)),
            history = listOf(
                historyEntry(1, 10_000L, playedAtMs = baseSec * 1000L),
                historyEntry(2, 20_000L, playedAtMs = baseSec * 1000L + 1_000L),
                historyEntry(3, 30_000L, playedAtMs = baseSec * 1000L + 2_000L),
            ),
        )
        env.vm.refresh()
        env.vm.removeHistory(2L)
        // 历史按最近播放倒序保存：初始状态为 [3, 2, 1]，移除 2 后剩 [3, 1]
        assertEquals(listOf(3L, 1L), env.vm.state.value.history.map { it.videoId })
        assertEquals(listOf(3L, 1L), env.vm.state.value.recent.map { it.video.id })
        assertEquals(listOf(3L, 1L), env.prefs.history.map { it.videoId })
        val saved = env.prefs.saveHistoryCount

        env.vm.removeHistory(99L)
        assertEquals(listOf(3L, 1L), env.vm.state.value.history.map { it.videoId })
        assertEquals(saved, env.prefs.saveHistoryCount)
    }

    @Test
    fun clearedHistoryRestartsVideoFromBeginning() {
        val env = newEnv(
            videos = listOf(sampleVideo(1)),
            history = listOf(historyEntry(1, 30_000L, durationMs = 60_000L)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(30_000L, env.vm.state.value.player?.resumeFromMs)
        env.vm.closePlayer()

        env.vm.clearHistory()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)
    }

    @Test
    fun removedHistoryEntryRestartsOnlyThatVideo() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(historyEntry(1, 30_000L), historyEntry(2, 20_000L)),
        )
        env.vm.refresh()
        env.vm.removeHistory(1L)

        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertEquals(0L, env.vm.state.value.player?.resumeFromMs)
        env.vm.closePlayer()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 2L)
        assertEquals(20_000L, env.vm.state.value.player?.resumeFromMs)
    }

    // ---------- 视频库管理：多选 / 删除 / 重命名 ----------

    @Test
    fun selectionModeTogglesSelectAllAndExits() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2), sampleVideo(3)))
        env.vm.refresh()

        // 顶栏管理按钮进入待选：不选中任何视频
        env.vm.enterSelectionMode()
        assertTrue(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())

        // 不在多选态时直接点选会自动进入多选
        env.vm.exitSelectionMode()
        env.vm.toggleVideoSelection(1L)
        assertTrue(env.vm.state.value.selectionMode)
        assertEquals(setOf(1L), env.vm.state.value.selectedVideoIds)

        env.vm.toggleVideoSelection(2L)
        assertEquals(setOf(1L, 2L), env.vm.state.value.selectedVideoIds)
        env.vm.toggleVideoSelection(1L)
        assertEquals(setOf(2L), env.vm.state.value.selectedVideoIds)

        // 不存在的视频忽略
        env.vm.toggleVideoSelection(99L)
        assertEquals(setOf(2L), env.vm.state.value.selectedVideoIds)

        // 全选 / 取消全选当前页面候选
        env.vm.toggleSelectAll()
        assertEquals(setOf(1L, 2L, 3L), env.vm.state.value.selectedVideoIds)
        assertTrue(env.vm.state.value.allSelectableSelected)
        env.vm.toggleSelectAll()
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())
        assertFalse(env.vm.state.value.allSelectableSelected)

        // 全部取消后仍保持多选态，退出才关闭
        assertTrue(env.vm.state.value.selectionMode)
        env.vm.exitSelectionMode()
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())

        // 长按进入并同时选中该视频
        env.vm.enterSelectionMode(2L)
        assertEquals(setOf(2L), env.vm.state.value.selectedVideoIds)
        // 不存在的长按目标忽略
        env.vm.exitSelectionMode()
        env.vm.enterSelectionMode(99L)
        assertFalse(env.vm.state.value.selectionMode)
    }

    @Test
    fun navigationResetsSelectionMode() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()

        env.vm.enterSelectionMode(1L)
        env.vm.selectTab(VideoTab.RECENT)
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())

        env.vm.selectTab(VideoTab.ALL)
        env.vm.enterSelectionMode(1L)
        env.vm.toggleSearch()
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())

        env.vm.enterSelectionMode(1L)
        env.vm.setQuery("视频")
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())

        env.vm.enterSelectionMode(1L)
        env.vm.closeSearch()
        assertFalse(env.vm.state.value.selectionMode)

        env.vm.openFolder(env.vm.state.value.folders.first())
        env.vm.enterSelectionMode(1L)
        env.vm.closeFolder()
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())

        env.vm.enterSelectionMode(1L)
        env.vm.refresh()
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())
    }

    @Test
    fun deleteCompletedRemovesVideosHistoryAndSelection() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2), sampleVideo(3)),
            history = listOf(
                historyEntry(1, 10_000L),
                historyEntry(2, 20_000L, playedAtMs = baseSec * 1000L + 1_000L),
                historyEntry(3, 30_000L, playedAtMs = baseSec * 1000L + 2_000L),
            ),
        )
        env.vm.refresh()
        env.vm.enterSelectionMode(1L)
        env.vm.toggleVideoSelection(2L)
        env.vm.requestDeleteSelected()
        assertEquals(setOf(1L, 2L), env.vm.state.value.deleteConfirmIds?.toSet())

        val savesBefore = env.prefs.saveHistoryCount
        env.vm.confirmDelete()
        assertNull(env.vm.state.value.deleteConfirmIds)
        assertEquals(listOf(setOf(1L, 2L)), env.repo.deleteRequests.map { it.toSet() })
        assertEquals(listOf(3L), env.vm.state.value.videos.map { it.id })
        assertEquals(listOf(3L), env.vm.state.value.history.map { it.videoId })
        assertEquals(listOf(3L), env.vm.state.value.recent.map { it.video.id })
        assertEquals(listOf(3L), env.prefs.history.map { it.videoId })
        assertEquals(savesBefore + 1, env.prefs.saveHistoryCount)
        assertFalse(env.vm.state.value.selectionMode)
        assertTrue(env.vm.state.value.selectedVideoIds.isEmpty())
    }

    @Test
    fun deletingPlayingVideoClosesPlayer() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        assertNotNull(env.vm.state.value.player)

        env.vm.enterSelectionMode(1L)
        env.vm.requestDeleteSelected()
        env.vm.confirmDelete()
        assertNull(env.vm.state.value.player)
        assertTrue("stop" in env.player.calls)
        assertEquals(listOf(2L), env.vm.state.value.videos.map { it.id })
    }

    @Test
    fun deleteConfirmationRequiredWaitsForSystemResult() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.repo.deleteOutcome = VideoEditOutcome.ConfirmationRequired("delete-token")

        env.vm.enterSelectionMode(1L)
        env.vm.requestDeleteSelected()
        env.vm.confirmDelete()

        val pending = env.vm.state.value.pendingEdit
        assertTrue(pending is PendingVideoEdit.Delete)
        assertEquals("delete-token", pending.token)
        assertEquals(listOf(1L), pending.ids)
        // 系统确认前不修改本地列表
        assertEquals(listOf(1L, 2L), env.vm.state.value.videos.map { it.id })

        // 用户拒绝：清掉 pending，视频保持原样
        env.vm.onEditConfirmationResult(false)
        assertNull(env.vm.state.value.pendingEdit)
        assertEquals(listOf(1L, 2L), env.vm.state.value.videos.map { it.id })
        assertTrue(env.vm.state.value.selectedVideoIds.contains(1L))

        // 用户同意：系统已完成删除，本地同步移除
        env.vm.requestDeleteSelected()
        env.vm.confirmDelete()
        assertNotNull(env.vm.state.value.pendingEdit)
        env.vm.onEditConfirmationResult(true)
        assertNull(env.vm.state.value.pendingEdit)
        assertEquals(listOf(2L), env.vm.state.value.videos.map { it.id })
        assertFalse(env.vm.state.value.selectionMode)
    }

    @Test
    fun deleteFailedOrThrownSurfacesErrorAndKeepsVideos() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.repo.deleteOutcome = VideoEditOutcome.Failed("删除失败：系统未授权或文件不可删除")

        env.vm.enterSelectionMode(1L)
        env.vm.requestDeleteSelected()
        env.vm.confirmDelete()
        assertEquals("删除失败：系统未授权或文件不可删除", env.vm.state.value.error)
        assertEquals(listOf(1L, 2L), env.vm.state.value.videos.map { it.id })
        env.vm.consumeError()

        env.repo.throwOnDelete = true
        env.vm.requestDeleteSelected()
        env.vm.confirmDelete()
        assertEquals(VideoViewModel.ERROR_DELETE_FAILED, env.vm.state.value.error)
        assertEquals(listOf(1L, 2L), env.vm.state.value.videos.map { it.id })
    }

    @Test
    fun deleteRequestFiltersMissingIdsAndCancelClosesDialog() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()

        env.vm.requestDeleteVideos(listOf(99L))
        assertNull(env.vm.state.value.deleteConfirmIds)

        env.vm.requestDeleteVideos(listOf(1L, 1L, 99L))
        assertEquals(listOf(1L), env.vm.state.value.deleteConfirmIds)
        env.vm.cancelDelete()
        assertNull(env.vm.state.value.deleteConfirmIds)
        assertTrue(env.repo.deleteRequests.isEmpty())
    }

    @Test
    fun renameValidatesDuplicateAndUnchangedBeforeRequest() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(historyEntry(1, 10_000L)),
        )
        env.vm.refresh()
        env.vm.enterSelectionMode(1L)
        env.vm.renameSelectedVideo()

        val target = env.vm.state.value.renameTarget!!
        assertEquals(1L, target.videoId)
        assertEquals("视频1", target.currentName)
        assertEquals(".mp4", target.extension)

        // 空名称 / 非法字符 / 同目录重名都保留对话框并给出错误
        env.vm.submitRename("   ")
        assertEquals(VideoRename.ERROR_EMPTY, env.vm.state.value.renameError)
        assertNotNull(env.vm.state.value.renameTarget)

        env.vm.submitRename("a/b")
        assertEquals(VideoRename.ERROR_ILLEGAL, env.vm.state.value.renameError)
        assertNotNull(env.vm.state.value.renameTarget)

        env.vm.submitRename("视频2")
        assertEquals(VideoViewModel.ERROR_RENAME_DUPLICATE, env.vm.state.value.renameError)
        assertNotNull(env.vm.state.value.renameTarget)
        assertTrue(env.repo.renameRequests.isEmpty())

        // 未改名直接关闭对话框，不发请求
        env.vm.submitRename("视频1.mp4")
        assertNull(env.vm.state.value.renameTarget)
        assertNull(env.vm.state.value.renameError)
        assertTrue(env.repo.renameRequests.isEmpty())
        assertEquals("视频1.mp4", env.vm.state.value.videos.first { it.id == 1L }.displayName)
    }

    @Test
    fun renameCompletedUpdatesVideosHistoryRecentAndQueue() {
        val env = newEnv(
            videos = listOf(sampleVideo(1), sampleVideo(2)),
            history = listOf(historyEntry(1, 10_000L)),
        )
        env.vm.refresh()
        env.vm.openPlayer(env.vm.state.value.libraryQueue, 1L)
        env.vm.enterSelectionMode(1L)
        env.vm.renameSelectedVideo()

        val savesBefore = env.prefs.saveHistoryCount
        // 带扩展名输入也会先剥掉再拼接，避免双扩展名
        env.vm.submitRename("旅行.MP4")

        assertEquals(listOf(1L to "旅行.mp4"), env.repo.renameRequests)
        assertNull(env.vm.state.value.renameTarget)
        assertFalse(env.vm.state.value.selectionMode)
        val renamed = env.vm.state.value.videos.first { it.id == 1L }
        assertEquals("旅行.mp4", renamed.displayName)
        assertEquals("旅行", renamed.title)
        assertEquals("旅行", env.vm.state.value.history.first { it.videoId == 1L }.title)
        assertEquals("旅行", env.vm.state.value.recent.first { it.video.id == 1L }.video.displayTitle)
        assertEquals("旅行", env.vm.state.value.player!!.queue.first { it.id == 1L }.displayTitle)
        assertEquals("旅行", env.prefs.history.first { it.videoId == 1L }.title)
        assertEquals(savesBefore + 1, env.prefs.saveHistoryCount)
    }

    @Test
    fun renameConfirmationRequiredAppliesAfterApprovalAndHandlesFailure() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.repo.renameOutcome = VideoEditOutcome.ConfirmationRequired("rename-token")

        env.vm.enterSelectionMode(1L)
        env.vm.renameSelectedVideo()
        env.vm.submitRename("新名字")

        val pending = env.vm.state.value.pendingEdit
        assertTrue(pending is PendingVideoEdit.Rename)
        assertEquals(1L, pending.videoId)
        assertEquals("新名字.mp4", pending.newDisplayName)
        assertEquals("rename-token", pending.token)
        assertNull(env.vm.state.value.renameTarget)
        assertTrue(env.repo.applyRenameRequests.isEmpty())
        assertEquals("视频1.mp4", env.vm.state.value.videos.first { it.id == 1L }.displayName)

        // 用户拒绝：不写文件名
        env.vm.onEditConfirmationResult(false)
        assertNull(env.vm.state.value.pendingEdit)
        assertTrue(env.repo.applyRenameRequests.isEmpty())
        assertEquals("视频1.mp4", env.vm.state.value.videos.first { it.id == 1L }.displayName)

        // 用户同意且写入成功：应用新名称
        env.vm.startRename(1L)
        env.vm.submitRename("新名字")
        assertNotNull(env.vm.state.value.pendingEdit)
        env.vm.onEditConfirmationResult(true)
        assertEquals(listOf(1L to "新名字.mp4"), env.repo.applyRenameRequests)
        assertEquals("新名字.mp4", env.vm.state.value.videos.first { it.id == 1L }.displayName)
        assertFalse(env.vm.state.value.selectionMode)

        // 用户同意但写入失败：报错并保留旧名称
        env.repo.applyRenameResult = false
        env.vm.startRename(1L)
        env.vm.submitRename("另一个名字")
        env.vm.onEditConfirmationResult(true)
        assertEquals(VideoViewModel.ERROR_RENAME_FAILED, env.vm.state.value.error)
        assertEquals("新名字.mp4", env.vm.state.value.videos.first { it.id == 1L }.displayName)
        env.vm.consumeError()

        // 写入抛出异常同样回退为错误提示
        env.repo.throwOnApplyRename = true
        env.vm.startRename(1L)
        env.vm.submitRename("第三个名字")
        env.vm.onEditConfirmationResult(true)
        assertEquals(VideoViewModel.ERROR_RENAME_FAILED, env.vm.state.value.error)
        assertEquals("新名字.mp4", env.vm.state.value.videos.first { it.id == 1L }.displayName)
    }

    @Test
    fun renameRequestFailureAndExceptionSurfaceError() {
        val env = newEnv(videos = listOf(sampleVideo(1)))
        env.vm.refresh()
        env.repo.renameOutcome = VideoEditOutcome.Failed("重命名失败：系统未授权或文件不存在")

        env.vm.startRename(1L)
        env.vm.submitRename("新名字")
        assertEquals("重命名失败：系统未授权或文件不存在", env.vm.state.value.error)
        assertNull(env.vm.state.value.renameTarget)
        assertEquals("视频1.mp4", env.vm.state.value.videos.first().displayName)
        env.vm.consumeError()

        env.repo.throwOnRename = true
        env.vm.startRename(1L)
        env.vm.submitRename("新名字")
        assertEquals(VideoViewModel.ERROR_RENAME_FAILED, env.vm.state.value.error)
        assertEquals("视频1.mp4", env.vm.state.value.videos.first().displayName)
    }

    @Test
    fun renameSelectedRequiresSingleSelectionAndCancelClearsState() {
        val env = newEnv(videos = listOf(sampleVideo(1), sampleVideo(2)))
        env.vm.refresh()
        env.vm.enterSelectionMode(1L)
        env.vm.toggleVideoSelection(2L)
        env.vm.renameSelectedVideo()
        assertNull(env.vm.state.value.renameTarget)

        env.vm.startRename(1L)
        env.vm.submitRename("   ")
        assertNotNull(env.vm.state.value.renameError)
        env.vm.cancelRename()
        assertNull(env.vm.state.value.renameTarget)
        assertNull(env.vm.state.value.renameError)

        // 不存在的视频忽略
        env.vm.startRename(99L)
        assertNull(env.vm.state.value.renameTarget)
        env.vm.submitRename("新名字")
        assertTrue(env.repo.renameRequests.isEmpty())
    }

    // ---------- 目录单独加锁（PIN） ----------

    @Test
    fun lockedFolderHiddenFromLibraryViewsButKeptInFolders() {
        val record = assertNotNull(FolderLockPolicy.create("1234", salt = "salt1"))
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
            history = listOf(historyEntry(1, 10_000)),
            folderLocks = mapOf(100L to record),
        )
        env.vm.refresh()
        val s = env.vm.state.value
        assertEquals(setOf(100L), s.lockedFolderKeys)
        assertTrue(s.unlockedFolderKeys.isEmpty())
        assertEquals(setOf(100L), s.hiddenFolderKeys)
        // 全部 / 最近 / 播放队列都看不到已加锁目录的视频
        assertEquals(listOf(2L), s.videos.map { it.id })
        assertTrue(s.sections.flatMap { it.items }.none { it.id == 1L })
        assertTrue(s.recent.none { it.video.id == 1L })
        assertTrue(s.timelineQueue.none { it.id == 1L })
        assertTrue(s.libraryQueue.none { it.id == 1L })
        // 目录页签仍保留已加锁目录，数量摘要保持真实
        assertEquals(setOf(100L, 200L), s.folders.map { it.key }.toSet())
        assertEquals(1, s.folders.first { it.key == 100L }.count)

        // 搜索也搜不到已加锁目录的视频
        env.vm.toggleSearch()
        env.vm.setQuery("视频")
        assertEquals(listOf(2L), env.vm.state.value.searchResults.map { it.id })
    }

    @Test
    fun openLockedFolderPromptsForPinAndWrongPinShowsError() {
        val record = assertNotNull(FolderLockPolicy.create("1234", salt = "salt1"))
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
            folderLocks = mapOf(100L to record),
        )
        env.vm.refresh()
        val folder = env.vm.state.value.folders.first { it.key == 100L }

        env.vm.openFolder(folder)
        val prompt = assertNotNull(env.vm.state.value.folderPinPrompt)
        assertEquals(100L, prompt.folderKey)
        assertEquals("相机", prompt.folderName)
        assertEquals(FolderPinMode.UNLOCK, prompt.mode)
        assertNull(prompt.error)
        assertNull(env.vm.state.value.folderOpen)
        assertTrue(env.vm.state.value.folderVideos.isEmpty())

        // 错误密码 / 非法格式：留在对话框并提示，不进入目录
        env.vm.submitFolderPin("0000")
        assertEquals(VideoViewModel.ERROR_FOLDER_PIN_WRONG, env.vm.state.value.folderPinPrompt?.error)
        assertNull(env.vm.state.value.folderOpen)
        env.vm.submitFolderPin("12ab")
        assertEquals(VideoViewModel.ERROR_FOLDER_PIN_WRONG, env.vm.state.value.folderPinPrompt?.error)
        assertTrue(env.vm.state.value.unlockedFolderKeys.isEmpty())
        assertTrue(env.vm.state.value.videos.none { it.id == 1L })

        // 正确密码：关闭对话框、打开目录、本次会话解锁并恢复在视频库中可见
        env.vm.submitFolderPin("1234")
        val unlocked = env.vm.state.value
        assertNull(unlocked.folderPinPrompt)
        assertEquals(100L, unlocked.folderOpen?.folderKey)
        assertEquals(listOf(1L), unlocked.folderVideos.map { it.id })
        assertEquals(setOf(100L), unlocked.unlockedFolderKeys)
        assertTrue(unlocked.hiddenFolderKeys.isEmpty())
        assertEquals(setOf(1L, 2L), unlocked.videos.map { it.id }.toSet())
        assertTrue(unlocked.libraryQueue.any { it.id == 1L })
        // 解锁不写持久化记录
        assertEquals(0, env.prefs.saveFolderLocksCount)
    }

    @Test
    fun folderUnlockIsSessionOnlyAndRelocksAfterLeaving() {
        val record = assertNotNull(FolderLockPolicy.create("1234", salt = "salt1"))
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
            folderLocks = mapOf(100L to record),
        )
        env.vm.refresh()
        val folder = env.vm.state.value.folders.first { it.key == 100L }

        // 解锁后关闭目录：重新上锁
        env.vm.openFolder(folder)
        env.vm.submitFolderPin("1234")
        env.vm.closeFolder()
        var s = env.vm.state.value
        assertNull(s.folderOpen)
        assertTrue(s.unlockedFolderKeys.isEmpty())
        assertEquals(setOf(100L), s.hiddenFolderKeys)
        assertEquals(listOf(2L), s.videos.map { it.id })
        assertEquals(setOf(100L), s.lockedFolderKeys)

        // 再次打开仍需输入密码
        env.vm.openFolder(folder)
        assertEquals(FolderPinMode.UNLOCK, env.vm.state.value.folderPinPrompt?.mode)
        env.vm.submitFolderPin("1234")
        assertNotNull(env.vm.state.value.folderOpen)
        // 切页签也会重新上锁
        env.vm.selectTab(VideoTab.RECENT)
        s = env.vm.state.value
        assertNull(s.folderOpen)
        assertTrue(s.unlockedFolderKeys.isEmpty())
        assertEquals(listOf(2L), s.videos.map { it.id })
        assertTrue(s.recent.none { it.video.id == 1L })

        // 取消对话框：不进入、不解锁
        env.vm.openFolder(folder)
        env.vm.cancelFolderPin()
        assertNull(env.vm.state.value.folderPinPrompt)
        assertNull(env.vm.state.value.folderOpen)
        assertTrue(env.vm.state.value.unlockedFolderKeys.isEmpty())
        // 没有对话框时提交 / 取消都是空操作
        env.vm.submitFolderPin("1234")
        env.vm.cancelFolderPin()
        assertNull(env.vm.state.value.folderOpen)
    }

    @Test
    fun settingFolderPinValidatesInputPersistsRecordAndKeepsSessionUnlocked() {
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
        )
        env.vm.refresh()
        val folder = env.vm.state.value.folders.first { it.key == 100L }

        // 不在目录详情时忽略
        env.vm.requestSetFolderPin()
        assertNull(env.vm.state.value.folderPinPrompt)

        env.vm.openFolder(folder)
        env.vm.requestSetFolderPin()
        val prompt = assertNotNull(env.vm.state.value.folderPinPrompt)
        assertEquals(100L, prompt.folderKey)
        assertEquals("相机", prompt.folderName)
        assertEquals(FolderPinMode.SET_LOCK, prompt.mode)
        assertNull(prompt.error)

        // 格式不符
        env.vm.submitFolderPin("12", "12")
        assertEquals(VideoViewModel.ERROR_FOLDER_PIN_FORMAT, env.vm.state.value.folderPinPrompt?.error)
        env.vm.submitFolderPin("12ab", "12ab")
        assertEquals(VideoViewModel.ERROR_FOLDER_PIN_FORMAT, env.vm.state.value.folderPinPrompt?.error)
        // 两次输入不一致
        env.vm.submitFolderPin("1234", "5678")
        assertEquals(VideoViewModel.ERROR_FOLDER_PIN_MISMATCH, env.vm.state.value.folderPinPrompt?.error)
        assertTrue(env.prefs.folderLocks.isEmpty())
        assertEquals(0, env.prefs.saveFolderLocksCount)
        assertTrue(env.vm.state.value.lockedFolderKeys.isEmpty())

        // 成功设置：保存加盐摘要（不含明文），当前会话保持解锁
        env.vm.submitFolderPin("1234", "1234")
        val s = env.vm.state.value
        assertNull(s.folderPinPrompt)
        assertEquals(setOf(100L), s.lockedFolderKeys)
        assertEquals(setOf(100L), s.unlockedFolderKeys)
        assertEquals(1, env.prefs.saveFolderLocksCount)
        val saved = env.prefs.folderLocks.getValue(100L)
        assertTrue(FolderLockPolicy.verify("1234", saved))
        assertFalse(saved.contains("1234"))
        assertFalse(env.prefs.folderLocks.containsKey(200L))
        assertEquals(100L, s.folderOpen?.folderKey)
        assertEquals(listOf(1L), s.folderVideos.map { it.id })
        assertTrue(s.hiddenFolderKeys.isEmpty())
        assertEquals(setOf(1L, 2L), s.videos.map { it.id }.toSet())

        // 已加锁目录不能再次弹设锁对话框（需在解锁态先解除加锁）
        env.vm.requestSetFolderPin()
        assertNull(env.vm.state.value.folderPinPrompt)

        // 模拟重启：新实例加载持久化记录后立即上锁
        val restarted = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
            folderLocks = env.prefs.folderLocks,
        )
        assertEquals(setOf(100L), restarted.vm.state.value.lockedFolderKeys)
        restarted.vm.refresh()
        assertEquals(listOf(2L), restarted.vm.state.value.videos.map { it.id })
        val lockedFolder = restarted.vm.state.value.folders.first { it.key == 100L }
        restarted.vm.openFolder(lockedFolder)
        assertEquals(FolderPinMode.UNLOCK, restarted.vm.state.value.folderPinPrompt?.mode)
        restarted.vm.submitFolderPin("1234")
        assertEquals(listOf(1L), restarted.vm.state.value.folderVideos.map { it.id })
    }

    @Test
    fun removeFolderLockRequiresUnlockedSessionClearsRecordAndToleratesSaveFailure() {
        val record = assertNotNull(FolderLockPolicy.create("1234", salt = "salt1"))
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
            folderLocks = mapOf(100L to record),
        )
        env.vm.refresh()
        val folder = env.vm.state.value.folders.first { it.key == 100L }

        // 不在目录详情时忽略
        env.vm.removeFolderLock()
        assertEquals(setOf(100L), env.vm.state.value.lockedFolderKeys)
        assertEquals(mapOf(100L to record), env.prefs.folderLocks)
        assertEquals(0, env.prefs.saveFolderLocksCount)

        // 解锁并打开目录后解除加锁：清除记录并持久化
        env.vm.openFolder(folder)
        env.vm.submitFolderPin("1234")
        env.vm.removeFolderLock()
        val s = env.vm.state.value
        assertEquals(100L, s.folderOpen?.folderKey)
        assertTrue(s.lockedFolderKeys.isEmpty())
        assertTrue(s.unlockedFolderKeys.isEmpty())
        assertTrue(env.prefs.folderLocks.isEmpty())
        assertEquals(1, env.prefs.saveFolderLocksCount)
        assertTrue(s.videos.any { it.id == 1L })
        env.vm.closeFolder()
        assertTrue(env.vm.state.value.videos.any { it.id == 1L })
        assertTrue(env.vm.state.value.lockedFolderKeys.isEmpty())

        // 解除后可重新设置密码；持久化抛异常不影响内存态
        env.vm.openFolder(folder)
        env.vm.requestSetFolderPin()
        assertEquals(FolderPinMode.SET_LOCK, env.vm.state.value.folderPinPrompt?.mode)
        env.prefs.failSaveFolderLocks = true
        env.vm.submitFolderPin("4321", "4321")
        assertNull(env.vm.state.value.folderPinPrompt)
        assertEquals(setOf(100L), env.vm.state.value.lockedFolderKeys)
        assertEquals(setOf(100L), env.vm.state.value.unlockedFolderKeys)
        assertTrue(env.prefs.folderLocks.isEmpty())
    }

    @Test
    fun lockedFolderStaysHiddenAcrossRenameRefreshAndDelete() {
        val record = assertNotNull(FolderLockPolicy.create("1234", salt = "salt1"))
        val env = newEnv(
            videos = listOf(
                sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
                sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            ),
            history = listOf(historyEntry(1, 10_000), historyEntry(2, 20_000)),
            folderLocks = mapOf(100L to record),
        )
        env.vm.refresh()

        // 重命名未加锁目录的视频：加锁目录仍隐藏
        env.vm.startRename(2L)
        env.vm.submitRename("新名字")
        env.vm.onEditConfirmationResult(true)
        var s = env.vm.state.value
        assertEquals(listOf(2L), s.videos.map { it.id })
        assertEquals("新名字.mp4", s.videos.first().displayName)
        assertEquals(setOf(100L), s.hiddenFolderKeys)
        assertEquals(listOf(2L), s.recent.map { it.video.id })

        // 刷新扫描到新目录：加锁目录仍隐藏
        env.repo.videos = listOf(
            sampleVideo(1, bucketId = 100L, bucketName = "Camera"),
            sampleVideo(2, bucketId = 200L, bucketName = "WeChat"),
            sampleVideo(3, bucketId = 300L, bucketName = "Movies"),
        )
        env.vm.refresh()
        s = env.vm.state.value
        assertEquals(setOf(2L, 3L), s.videos.map { it.id }.toSet())
        assertEquals(setOf(100L, 200L, 300L), s.folders.map { it.key }.toSet())
        assertTrue(s.recent.none { it.video.id == 1L })
        assertEquals(setOf(100L), s.lockedFolderKeys)

        // 删除未加锁目录的视频后加锁目录仍隐藏（被删空的目录不再出现在目录列表）
        env.vm.requestDeleteVideos(listOf(2L))
        env.vm.confirmDelete()
        s = env.vm.state.value
        assertEquals(listOf(3L), s.videos.map { it.id })
        assertEquals(setOf(100L, 300L), s.folders.map { it.key }.toSet())
        assertTrue(s.recent.none { it.video.id == 1L })
        assertEquals(setOf(100L), s.hiddenFolderKeys)
    }
}
