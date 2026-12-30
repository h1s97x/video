package com.zenkit.video.playback

import android.view.SurfaceView
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode

/** 播放阶段。 */
enum class PlaybackPhase { IDLE, BUFFERING, READY, ENDED }

/** 视频容器内嵌字幕轨的描述。 */
data class EmbeddedTextTrack(
    val id: String,
    val label: String,
    val language: String? = null,
    val selected: Boolean = false,
)

/** 视频容器内嵌音轨的描述（多语言 / 多声道影片可切换）。 */
data class EmbeddedAudioTrack(
    val id: String,
    val label: String,
    val language: String? = null,
    val selected: Boolean = false,
)

/**
 * 播放内核对外暴露的不可变快照，界面与 ViewModel 只读它来渲染。
 * 下标、时长、宽高比、帧率、错误信息都在这里，避免界面直接接触 ExoPlayer 类型。
 */
data class PlayerSnapshot(
    val queue: List<VideoItem> = emptyList(),
    val index: Int = -1,
    val isPlaying: Boolean = false,
    val phase: PlaybackPhase = PlaybackPhase.IDLE,
    val durationMs: Long = 0L,
    val speed: Float = PlaybackSpeed.DEFAULT,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val videoAspect: Float = VideoItem.DEFAULT_ASPECT,
    /** 当前视频轨帧率（fps）；内核尚未解析或格式未提供时为 0，界面按 30fps 估算逐帧步长。 */
    val frameRate: Float = 0f,
    val error: String? = null,
    /** 当前视频的内嵌字幕轨列表（容器内封字幕）。 */
    val embeddedTracks: List<EmbeddedTextTrack> = emptyList(),
    /** 当前时刻内嵌字幕显示的文本（未选中或本时刻无字幕时为 null）。 */
    val embeddedCue: String? = null,
    /** 当前视频的内嵌音轨列表（容器内封音轨）。 */
    val audioTracks: List<EmbeddedAudioTrack> = emptyList(),
) {
    val currentVideo: VideoItem? get() = queue.getOrNull(index)
    val hasQueue: Boolean get() = currentVideo != null
    val isBuffering: Boolean get() = phase == PlaybackPhase.BUFFERING
    val isEnded: Boolean get() = phase == PlaybackPhase.ENDED
    val hasError: Boolean get() = error != null
}

/**
 * 播放内核抽象：命令式接口 + 快照监听。
 * 监听器在主线程回调，实现需保证回调发生在对应命令 / 内核状态变化之后。
 */
interface VideoPlayer {
    val snapshot: PlayerSnapshot
    fun addListener(listener: (PlayerSnapshot) -> Unit)
    fun removeListener(listener: (PlayerSnapshot) -> Unit)

    /** 以 [queue] 为播放队列从 [startIndex] 开始播放，起始位置由调用方在收到首个快照后用 [seekTo] 指定。 */
    fun play(queue: List<VideoItem>, startIndex: Int, speed: Float)

    /** 恢复播放（已暂停时继续；播完则从头重播）。 */
    fun play()
    fun togglePlayPause()
    fun pause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun seekBy(deltaMs: Long)

    /** 跳到队列第 [index] 项并开始播放。 */
    fun jumpTo(index: Int)
    fun next()
    fun previous()
    fun setSpeed(speed: Float)
    fun setRepeatMode(mode: RepeatMode)

    /** 选择内嵌字幕轨（传 null 关闭内嵌字幕）；默认实现忽略，便于测试替身使用。 */
    fun selectEmbeddedTrack(trackId: String?) {}

    /** 切换内嵌音轨（传 null 恢复内核自动选择）；默认实现忽略，便于测试替身使用。 */
    fun selectAudioTrack(trackId: String?) {}

    /** 是否在每个媒体项播完处暂停而不自动切到下一项（睡眠定时「播完本视频」）；默认实现忽略，便于测试替身使用。 */
    fun setPauseAtEndOfMediaItems(enabled: Boolean) {}

    fun currentPositionMs(): Long
    fun release()
}

/** 视频画面宿主：由播放界面把 SurfaceView 交给内核绑定，并设置画面缩放方式。 */
interface VideoSurfaceHost {
    fun setSurfaceView(view: SurfaceView?)

    /** 设置画面缩放方式（原始 / 裁剪 / 铺满）；默认实现忽略，便于测试替身使用。 */
    fun setVideoScalingMode(mode: com.zenkit.video.domain.playback.VideoScaleMode) {}
}
