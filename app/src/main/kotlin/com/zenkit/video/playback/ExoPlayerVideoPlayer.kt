package com.zenkit.video.playback

import android.content.Context
import android.view.SurfaceView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.playback.AudioTrackLabel
import com.zenkit.video.domain.playback.PlaybackQueue
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.VideoScaleMode

/**
 * 基于 Media3 ExoPlayer 的播放内核（支持后台播放，由 [PlaybackService] 提供前台服务、媒体会话与通知栏控制）。
 * - 懒创建 ExoPlayer；音频属性按媒体 / 影片设置并自动处理音频焦点与耳机拔出暂停
 * - 队列内自动连播由 ExoPlayer 完成，循环模式映射为 REPEAT_MODE_OFF / ALL / ONE
 * - 支持内嵌字幕轨与多音轨切换，轨道变化时重建 id 绑定，切换视频时清空选择
 * - 队列开始播放时启动 [PlaybackService]，队列清空（停止 / 退出播放器）时停止服务
 * - 快照字段只在值变化时通知监听器；回调都发生在主线程
 */
class ExoPlayerVideoPlayer(
    context: Context,
) : VideoPlayer, VideoSurfaceHost {

    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null
    private var surfaceView: SurfaceView? = null
    private var snapshotState = PlayerSnapshot()
    private val listeners = mutableListOf<(PlayerSnapshot) -> Unit>()
    private var serviceStarted = false
    private var videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT

    /** 当前选中的内嵌字幕轨 id；null 表示关闭内嵌字幕（默认即关闭，避免与自绘外挂字幕叠加）。 */
    private var selectedEmbeddedId: String? = null

    /** 内嵌轨 id → (TrackGroup, 轨下标)，在 onTracksChanged 时重建。 */
    private var textTrackBindings: Map<String, Pair<TrackGroup, Int>> = emptyMap()

    /** 内嵌音轨 id → (TrackGroup, 轨下标)，在 onTracksChanged 时重建；切歌或重开队列时清空。 */
    private var audioTrackBindings: Map<String, Pair<TrackGroup, Int>> = emptyMap()

    /** 是否在当前媒体项播完处暂停（睡眠定时「播完本视频」）；内核懒创建时也要恢复该设置。 */
    private var pauseAtEndOfMediaItems = false

    override val snapshot: PlayerSnapshot get() = snapshotState

    override fun addListener(listener: (PlayerSnapshot) -> Unit) {
        if (listener !in listeners) listeners += listener
    }

    override fun removeListener(listener: (PlayerSnapshot) -> Unit) {
        listeners -= listener
    }

    override fun setSurfaceView(view: SurfaceView?) {
        surfaceView = view
        val exo = player ?: return
        if (view != null) {
            exo.setVideoSurfaceView(view)
        } else {
            exo.clearVideoSurface()
        }
    }

    override fun setVideoScalingMode(mode: VideoScaleMode) {
        videoScalingMode = when (mode) {
            // 「铺满」在界面层用拉伸缩放实现，内核保持等比适配，避免再叠加二次缩放
            VideoScaleMode.FIT, VideoScaleMode.STRETCH -> C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            VideoScaleMode.CROP -> C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
        }
        player?.setVideoScalingMode(videoScalingMode)
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        // 硬解失败（设备解码器不支持或初始化异常）时自动回退到软件解码器
        val renderersFactory = DefaultRenderersFactory(appContext).setEnableDecoderFallback(true)
        val exo = ExoPlayer.Builder(appContext, renderersFactory).build()
        exo.setVideoScalingMode(videoScalingMode)
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        exo.setAudioAttributes(attributes, true)
        exo.setHandleAudioBecomingNoisy(true)
        exo.setPauseAtEndOfMediaItems(pauseAtEndOfMediaItems)
        // 默认禁用文本渲染：内嵌字幕仅在用户主动选择轨道时开启
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        exo.addListener(playerListener)
        surfaceView?.let { exo.setVideoSurfaceView(it) }
        player = exo
        return exo
    }

    private fun update(transform: (PlayerSnapshot) -> PlayerSnapshot) {
        val next = transform(snapshotState)
        if (next == snapshotState) return
        snapshotState = next
        notifyListeners()
    }

    private fun notifyListeners() {
        val current = snapshotState
        for (listener in listeners.toList()) listener(current)
        syncPlaybackService()
    }

    /** 队列非空时确保后台播放服务已启动（只启动一次），队列清空时停止服务。 */
    private fun syncPlaybackService() {
        if (snapshotState.hasQueue) {
            if (!serviceStarted) {
                serviceStarted = true
                runCatching { PlaybackService.start(appContext) }
            }
        } else if (serviceStarted) {
            serviceStarted = false
            runCatching { PlaybackService.stop(appContext) }
        }
    }

    override fun play(queue: List<VideoItem>, startIndex: Int, speed: Float) {
        if (queue.isEmpty()) {
            stop()
            return
        }
        val exo = ensurePlayer()
        val index = PlaybackQueue.clampIndex(startIndex, queue.size)
        val video = queue[index]
        val sanitized = PlaybackSpeed.sanitize(speed)
        val repeatMode = snapshotState.repeatMode
        selectedEmbeddedId = null
        textTrackBindings = emptyMap()
        audioTrackBindings = emptyMap()
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        snapshotState = PlayerSnapshot(
            queue = queue,
            index = index,
            isPlaying = true,
            phase = PlaybackPhase.BUFFERING,
            durationMs = video.durationMs,
            speed = sanitized,
            repeatMode = repeatMode,
            videoAspect = video.aspectRatio,
            error = null,
        )
        exo.setMediaItems(queue.map(::toMediaItem), index, 0L)
        exo.setPlaybackSpeed(sanitized)
        exo.repeatMode = repeatMode.toPlayerMode()
        exo.setPauseAtEndOfMediaItems(pauseAtEndOfMediaItems)
        exo.prepare()
        exo.playWhenReady = true
        notifyListeners()
    }

    override fun play() {
        val exo = player ?: return
        if (snapshotState.phase == PlaybackPhase.ENDED) exo.seekTo(0L)
        exo.playWhenReady = true
    }

    override fun togglePlayPause() {
        val exo = player ?: return
        if (snapshotState.phase == PlaybackPhase.ENDED) {
            // 播完后再次点播放：从头重播当前视频
            exo.seekTo(0L)
            exo.playWhenReady = true
        } else {
            exo.playWhenReady = !exo.playWhenReady
        }
    }

    override fun pause() {
        player?.playWhenReady = false
    }

    override fun stop() {
        val exo = player
        exo?.stop()
        exo?.clearMediaItems()
        selectedEmbeddedId = null
        textTrackBindings = emptyMap()
        audioTrackBindings = emptyMap()
        val reset = PlayerSnapshot(speed = snapshotState.speed, repeatMode = snapshotState.repeatMode)
        if (reset != snapshotState) {
            snapshotState = reset
            notifyListeners()
        }
        syncPlaybackService()
    }

    override fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val duration = effectiveDuration()
        val target = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        exo.seekTo(target)
    }

    override fun seekBy(deltaMs: Long) {
        val exo = player ?: return
        seekTo(exo.currentPosition + deltaMs)
    }

    override fun jumpTo(index: Int) {
        val exo = player ?: return
        val queue = snapshotState.queue
        if (queue.isEmpty()) return
        val target = PlaybackQueue.clampIndex(index, queue.size)
        if (target == snapshotState.index && snapshotState.phase != PlaybackPhase.IDLE) {
            // 已在当前视频：从头重播
            exo.seekTo(0L)
            exo.playWhenReady = true
            return
        }
        val video = queue[target]
        // 先让内核切换，再更新快照通知外部（监听方可能在回调里 seekTo 续播位置）
        exo.seekTo(target, 0L)
        exo.playWhenReady = true
        update {
            it.copy(
                index = target,
                durationMs = video.durationMs,
                videoAspect = video.aspectRatio,
                frameRate = 0f,
                phase = PlaybackPhase.BUFFERING,
                isPlaying = true,
                error = null,
            )
        }
    }

    override fun next() {
        val exo = player ?: return
        val state = snapshotState
        if (state.queue.isEmpty()) return
        val target = PlaybackQueue.manualNextIndex(state.index, state.queue.size, state.repeatMode) ?: return
        if (target == state.index) {
            exo.seekTo(0L)
            exo.playWhenReady = true
            update { it.copy(error = null) }
        } else {
            jumpTo(target)
        }
    }

    override fun previous() {
        val exo = player ?: return
        val state = snapshotState
        if (state.queue.isEmpty()) return
        // 播放超过 3 秒：先回到当前视频开头（常见播放器习惯）
        if (exo.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
            exo.seekTo(0L)
            return
        }
        val target = PlaybackQueue.manualPreviousIndex(state.index, state.queue.size, state.repeatMode)
        if (target == state.index) {
            exo.seekTo(0L)
        } else {
            jumpTo(target)
        }
    }

    override fun setSpeed(speed: Float) {
        val sanitized = PlaybackSpeed.sanitize(speed)
        player?.setPlaybackSpeed(sanitized)
        update { it.copy(speed = sanitized) }
    }

    override fun setRepeatMode(mode: RepeatMode) {
        player?.repeatMode = mode.toPlayerMode()
        update { it.copy(repeatMode = mode) }
    }

    override fun selectEmbeddedTrack(trackId: String?) {
        if (trackId == null) {
            selectedEmbeddedId = null
            player?.let { exo ->
                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
            update { state ->
                state.copy(
                    embeddedTracks = state.embeddedTracks.map { it.copy(selected = false) },
                    embeddedCue = null,
                )
            }
            return
        }
        val binding = textTrackBindings[trackId] ?: return
        selectedEmbeddedId = trackId
        player?.let { exo ->
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(binding.first, binding.second))
                .build()
        }
        update { state ->
            state.copy(
                embeddedTracks = state.embeddedTracks.map { it.copy(selected = it.id == trackId) },
                embeddedCue = null,
            )
        }
    }

    override fun setPauseAtEndOfMediaItems(enabled: Boolean) {
        pauseAtEndOfMediaItems = enabled
        player?.setPauseAtEndOfMediaItems(enabled)
    }

    override fun selectAudioTrack(trackId: String?) {
        val exo = player ?: return
        if (trackId == null) {
            // 恢复自动选择：清掉音轨覆盖，由内核按系统语言等默认规则选轨
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .build()
            update { state -> state.copy(audioTracks = state.audioTracks.map { it.copy(selected = false) }) }
            return
        }
        val binding = audioTrackBindings[trackId] ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(binding.first, binding.second))
            .build()
        update { state ->
            state.copy(audioTracks = state.audioTracks.map { it.copy(selected = it.id == trackId) })
        }
    }

    override fun currentPositionMs(): Long {
        val exo = player ?: return 0L
        val position = exo.currentPosition.coerceAtLeast(0L)
        val duration = effectiveDuration()
        return if (duration > 0L) position.coerceAtMost(duration) else position
    }

    override fun release() {
        player?.removeListener(playerListener)
        player?.release()
        player = null
        listeners.clear()
        selectedEmbeddedId = null
        textTrackBindings = emptyMap()
        audioTrackBindings = emptyMap()
        snapshotState = PlayerSnapshot()
        if (serviceStarted) {
            serviceStarted = false
            runCatching { PlaybackService.stop(appContext) }
        }
    }

    private fun effectiveDuration(): Long {
        val live = player?.duration ?: C.TIME_UNSET
        return if (live > 0L && live != C.TIME_UNSET) live else snapshotState.durationMs
    }

    /** 当前视频轨帧率（优先已选中的视频轨）；未解析到或格式未提供时返回 0（界面回退 30fps 估算）。 */
    private fun currentVideoFrameRate(tracks: Tracks): Float {
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_VIDEO || group.length <= 0) continue
            val trackIndex = (0 until group.length).firstOrNull { group.isTrackSelected(it) } ?: 0
            val fps = group.getTrackFormat(trackIndex).frameRate
            if (fps.isFinite() && fps > 0f) return fps
        }
        return 0f
    }

    private fun toMediaItem(video: VideoItem): MediaItem = MediaItem.Builder()
        .setUri(video.contentUri)
        .setMediaId(video.id.toString())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(video.displayTitle).build())
        .build()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val phase = when (playbackState) {
                Player.STATE_BUFFERING -> PlaybackPhase.BUFFERING
                Player.STATE_READY -> PlaybackPhase.READY
                Player.STATE_ENDED -> PlaybackPhase.ENDED
                else -> PlaybackPhase.IDLE
            }
            val live = player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
            update { state ->
                if (!state.hasQueue) {
                    state
                } else {
                    state.copy(
                        phase = phase,
                        durationMs = if (live > 0L) live else state.durationMs,
                    )
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            update { it.copy(speed = PlaybackSpeed.sanitize(playbackParameters.speed)) }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val aspect = videoSize.width.toFloat() / videoSize.height.toFloat()
                update { it.copy(videoAspect = aspect) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // 切换视频：清空内嵌字幕选择与音轨选择，等待新视频轨道信息
            if (selectedEmbeddedId != null || audioTrackBindings.isNotEmpty()) {
                selectedEmbeddedId = null
                audioTrackBindings = emptyMap()
                player?.let { exo ->
                    exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                }
            }
            val id = mediaItem?.mediaId?.toLongOrNull() ?: return
            update { state ->
                val index = state.queue.indexOfFirst { it.id == id }
                if (index < 0) return@update state
                if (index == state.index) {
                    if (state.audioTracks.isEmpty()) return@update state
                    return@update state.copy(audioTracks = emptyList())
                }
                val video = state.queue[index]
                state.copy(
                    index = index,
                    durationMs = video.durationMs,
                    videoAspect = video.aspectRatio,
                    frameRate = 0f,
                    phase = PlaybackPhase.BUFFERING,
                    isPlaying = true,
                    error = null,
                    embeddedCue = null,
                    audioTracks = emptyList(),
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val frameRate = currentVideoFrameRate(tracks)
            val bindings = LinkedHashMap<String, Pair<TrackGroup, Int>>()
            val infos = ArrayList<EmbeddedTextTrack>()
            val audioBindings = LinkedHashMap<String, Pair<TrackGroup, Int>>()
            val audioInfos = ArrayList<EmbeddedAudioTrack>()
            var groupIndex = 0
            var unnamed = 0
            var audioOrdinal = 0
            for (group in tracks.groups) {
                when (group.type) {
                    C.TRACK_TYPE_TEXT -> {
                        for (trackIndex in 0 until group.length) {
                            val format = group.getTrackFormat(trackIndex)
                            val id = "embedded-$groupIndex-$trackIndex"
                            val language = format.language?.takeIf { it.isNotBlank() }
                            val label = format.label?.takeIf { it.isNotBlank() }
                                ?: language
                                ?: "内嵌字幕 ${++unnamed}"
                            bindings[id] = group.mediaTrackGroup to trackIndex
                            infos += EmbeddedTextTrack(
                                id = id,
                                label = label,
                                language = language,
                                selected = id == selectedEmbeddedId || group.isTrackSelected(trackIndex),
                            )
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        for (trackIndex in 0 until group.length) {
                            val format = group.getTrackFormat(trackIndex)
                            val id = "audio-$groupIndex-$trackIndex"
                            val language = format.language?.takeIf { it.isNotBlank() }
                            val label = AudioTrackLabel.describe(
                                label = format.label,
                                language = language,
                                channelCount = format.channelCount,
                                ordinal = ++audioOrdinal,
                            )
                            audioBindings[id] = group.mediaTrackGroup to trackIndex
                            audioInfos += EmbeddedAudioTrack(
                                id = id,
                                label = label,
                                language = language,
                                selected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }
                }
                groupIndex++
            }
            textTrackBindings = bindings
            audioTrackBindings = audioBindings
            if (selectedEmbeddedId != null && selectedEmbeddedId !in bindings) {
                selectedEmbeddedId = null
            }
            update { state ->
                state.copy(
                    frameRate = frameRate,
                    embeddedTracks = infos.map { it.copy(selected = it.id == selectedEmbeddedId) },
                    embeddedCue = if (selectedEmbeddedId == null) null else state.embeddedCue,
                    audioTracks = audioInfos,
                )
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            val text = cueGroup.cues
                .mapNotNull { it.text?.toString()?.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            update { state ->
                val cue = if (selectedEmbeddedId == null || text.isEmpty()) null else text
                state.copy(embeddedCue = cue)
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val index = newPosition.mediaItemIndex
            update { state ->
                if (index < 0 || index >= state.queue.size || index == state.index) return@update state
                val video = state.queue[index]
                state.copy(
                    index = index,
                    durationMs = video.durationMs,
                    videoAspect = video.aspectRatio,
                    frameRate = 0f,
                    error = null,
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            update { it.copy(error = ERROR_PLAYBACK, isPlaying = false) }
        }
    }

    companion object {
        const val ERROR_PLAYBACK = "无法播放该视频"

        /** “上一首”先重播当前视频的位置阈值。 */
        const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
    }
}

private fun RepeatMode.toPlayerMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
}
