package com.zenkit.video.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/** 全局动效令牌：统一时长、缓动与弹簧参数，避免各页面各写一套。 */
object VideoMotion {
    const val FAST_MS = 160
    const val MEDIUM_MS = 260
    const val SLOW_MS = 380

    /** 列表错峰入场：相邻两项的启动间隔 / 单项淡入上移时长 / 最多参与错峰的前 N 项 / 上移距离。 */
    const val STAGGER_STEP_MS = 28L
    const val STAGGER_DURATION_MS = 320
    const val STAGGER_MAX_ANIMATED = 10
    const val STAGGER_OFFSET_DP = 28

    /** 标准减速曲线：起步快、收尾柔，贴近 ColorOS 的顺滑感。 */
    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** 强调曲线：用于入场与转场，尾部更慢。 */
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** 按压缩放弹簧：回弹紧致，不拖沓。 */
    val PressSpring = spring<Float>(dampingRatio = 0.58f, stiffness = 700f)

    /** 选中标记弹跳。 */
    val BounceSpring = spring<Float>(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)

    /** 空状态等入场回弹。 */
    val SettleSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 360f)

    fun <T> fastTween(delayMs: Int = 0): TweenSpec<T> = tween(FAST_MS, delayMs, easing = StandardEasing)

    fun <T> mediumTween(delayMs: Int = 0): TweenSpec<T> = tween(MEDIUM_MS, delayMs, easing = StandardEasing)

    fun <T> enterTween(delayMs: Int = 0): TweenSpec<T> = tween(SLOW_MS, delayMs, easing = EmphasizedEasing)
}
