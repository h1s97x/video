package com.zenkit.video.domain

import kotlin.math.roundToInt

/**
 * 画中画（PiP）规则：
 * - 宽高比：系统只接受 [MIN_ASPECT, MAX_ASPECT] 之间的画面比例，非法或未知比例回退到 16:9；
 *   比例换算为千分比整数（宽, 高），供 `android.util.Rational` 使用；
 * - 自动进入：只有打开播放器、正在播放且没有播放错误时，用户离开应用才自动进入小窗。
 */
object PipPolicy {
    const val MIN_ASPECT = 0.4184f
    const val MAX_ASPECT = 2.39f
    const val DEFAULT_ASPECT = 16f / 9f

    fun clampAspect(aspect: Float): Float {
        if (!aspect.isFinite() || aspect <= 0f) return DEFAULT_ASPECT
        return aspect.coerceIn(MIN_ASPECT, MAX_ASPECT)
    }

    fun rational(aspect: Float): Pair<Int, Int> {
        val clamped = clampAspect(aspect)
        return if (clamped >= 1f) {
            (clamped * 1000f).roundToInt() to 1000
        } else {
            1000 to (1000f / clamped).roundToInt()
        }
    }

    /** 是否允许用户离开应用时自动进入画中画（Android 12+ 由系统处理，更低版本在 onUserLeaveHint 里主动进入）。 */
    fun canAutoEnter(hasVideo: Boolean, isPlaying: Boolean, hasError: Boolean): Boolean =
        hasVideo && isPlaying && !hasError
}
