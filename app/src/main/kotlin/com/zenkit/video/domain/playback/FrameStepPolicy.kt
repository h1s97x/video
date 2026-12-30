package com.zenkit.video.domain.playback

import kotlin.math.roundToLong

/**
 * 逐帧微调的纯计算规则。
 * 单帧步长优先按视频实际帧率计算（`round(1000 / fps)` 毫秒，夹在 [MIN_STEP_MS, MAX_STEP_MS] 内）；
 * 内核未提供帧率（<= 0 / 非有限数 / 超出 [MIN_FPS, MAX_FPS] 的异常值）时回退到 30fps 的约 33ms。
 * 步进结果夹在 [0, durationMs] 内。
 */
object FrameStepPolicy {
    /** 内核未提供帧率时回退的帧率。 */
    const val FALLBACK_FPS: Float = 30f

    /** 单次步进的默认时长（毫秒）：按 30fps 估算。 */
    const val DEFAULT_STEP_MS: Long = 33L

    /** 合法帧率范围与单帧步长范围（毫秒）。 */
    const val MIN_FPS: Float = 1f
    const val MAX_FPS: Float = 240f
    const val MIN_STEP_MS: Long = 8L
    const val MAX_STEP_MS: Long = 100L

    /** 由视频帧率算单帧步长（毫秒）；帧率不可用时返回 30fps 对应的 33ms。 */
    fun stepMsFor(frameRate: Float): Long {
        if (!frameRate.isFinite() || frameRate < MIN_FPS || frameRate > MAX_FPS) return DEFAULT_STEP_MS
        return (1000f / frameRate).roundToLong().coerceIn(MIN_STEP_MS, MAX_STEP_MS)
    }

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

    /** 按视频帧率 [frameRate] 计算步长后步进一帧；帧率不可用时回退 30fps。 */
    fun stepByFrameRate(currentMs: Long, forward: Boolean, durationMs: Long, frameRate: Float): Long =
        stepMs(currentMs, forward, durationMs, stepMsFor(frameRate))
}
