package com.zenkit.video.domain.playback

/**
 * 进度条拖动预览的纯计算规则：拖动位置对应的目标时间、取帧时间点与缓存键、预览气泡的水平位置。
 * 界面只做尺寸测量与绘制，所有取整与夹紧都在这里完成，便于单测。
 */
object SeekPreviewPolicy {
    /** 取帧时间量化间隔：同一秒内反复滑动只取一次帧，提高缓存命中。 */
    const val FRAME_INTERVAL_MS: Long = 1_000L

    /** 拖动停止后等待多久再取帧（毫秒），避免快速划过时连续解码。 */
    const val DEBOUNCE_MS: Long = 120L

    /** 预览帧最大宽度（像素）：预览框约 124dp 宽，320px 足够清晰且内存占用小。 */
    const val FRAME_MAX_WIDTH_PX: Int = 320

    /** 拖动比例对应的目标播放位置（毫秒）：比例夹紧到 [0, 1]（NaN 按 0 处理），时长非法时返回 0。 */
    fun targetMs(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        val clamped = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
        return (clamped * durationMs).toLong().coerceIn(0L, durationMs)
    }

    /** 取帧时间点（毫秒）：向下取整到 [intervalMs] 的整数倍，负值按 0 处理。 */
    fun frameTimeMs(positionMs: Long, intervalMs: Long = FRAME_INTERVAL_MS): Long {
        if (positionMs <= 0L) return 0L
        val interval = intervalMs.coerceAtLeast(1L)
        return positionMs / interval * interval
    }

    /** 预览帧缓存键：视频 id + 取帧时间点。 */
    fun frameKey(videoId: Long, frameTimeMs: Long): String = "$videoId@$frameTimeMs"

    /**
     * 预览气泡相对进度条左端的水平偏移（像素）：气泡中心对准拖动位置，并夹在进度条范围内不溢出。
     * 进度条宽度或气泡宽度非法时返回 0。
     */
    fun bubbleOffsetPx(fraction: Float, trackWidthPx: Int, bubbleWidthPx: Int): Int {
        if (trackWidthPx <= 0 || bubbleWidthPx <= 0) return 0
        val maxOffset = (trackWidthPx - bubbleWidthPx).coerceAtLeast(0)
        val centered = (fraction.coerceIn(0f, 1f) * trackWidthPx - bubbleWidthPx / 2f).toInt()
        return centered.coerceIn(0, maxOffset)
    }
}
