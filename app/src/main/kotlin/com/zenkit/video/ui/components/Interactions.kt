package com.zenkit.video.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.zenkit.video.ui.theme.VideoMotion
import kotlinx.coroutines.delay

/** 轻量触感反馈：通过 View 系统常量实现，不依赖 Compose 版本的 HapticFeedbackType 枚举。 */
class VideoHaptics(private val view: View) {
    /** 轻点 / 切换选中 / 双击快进。 */
    fun tick() {
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }

    /** 长按。 */
    fun longPress() {
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    }

    /** 操作完成（如切换倍速）。 */
    fun confirm() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }
}

@Composable
fun rememberHaptics(): VideoHaptics {
    val view = LocalView.current
    return remember(view) { VideoHaptics(view) }
}

/** 按压时轻微缩小、松手回弹，给可点击组件统一的触感反馈。 */
@Composable
fun Modifier.pressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.92f,
    enabled: Boolean = true,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = VideoMotion.PressSpring,
        label = "pressBounce",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * 列表错峰入场：首次出现时按 [index] 逐项延迟，淡入并上移 [offsetDp] 后归位。
 * 只对前 [maxAnimated] 项生效，后续项直接显示，快速滚动时不拖累帧率；
 * [key] 变化（如切换页签后重新组成同一槽位）时重新播放。
 */
@Composable
fun Modifier.staggeredAppear(
    index: Int,
    key: Any? = index,
    maxAnimated: Int = VideoMotion.STAGGER_MAX_ANIMATED,
    offsetDp: Int = VideoMotion.STAGGER_OFFSET_DP,
): Modifier {
    val slot = index.coerceAtLeast(0)
    val progress = remember(key) { Animatable(if (slot >= maxAnimated) 1f else 0f) }
    LaunchedEffect(key) {
        if (slot < maxAnimated && progress.value < 1f) {
            if (slot > 0) delay(slot * VideoMotion.STAGGER_STEP_MS)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(VideoMotion.STAGGER_DURATION_MS, easing = VideoMotion.StandardEasing),
            )
        }
    }
    return this.graphicsLayer {
        val value = progress.value
        alpha = value
        translationY = (1f - value) * offsetDp.dp.toPx()
    }
}
