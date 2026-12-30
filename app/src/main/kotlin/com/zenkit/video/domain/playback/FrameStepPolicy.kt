package com.zenkit.video.domain.playback

/**
 * 逐帧微调的纯计算规则。
 * 播放内核不暴露视频帧率，按 30fps 估算单帧时长（约 33ms）；步进结果夹在 [0, durationMs] 内。
 */
object FrameStepPolicy {
    /** 单次步进的默认时长（毫秒）：按 30fps 估算。 */
    const val DEFAULT_STEP_MS: Long = 33L

    /**
     * 从 [currentMs] 向前（[forward] = true）或向后步进 [stepMs] 后的目标位置。
     * 当前值先夹到 [0, durationMs]；时长非法（<= 0）时只把当前位置夹到不小于 0。
     */
    fun stepMs(currentMs: Long, forward: Boolean, durationMs: Long, stepMs: Long = DEFAULT_STEP_MS): Long {
        val current = currentMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return current
        val clamped = current.coerceAtMost(durationMs)
        val step = stepMs.coerceAtLeast(1L)
        val target = if (forward) clamped + step else clamped - step
        return target.coerceIn(0L, durationMs)
    }
}
