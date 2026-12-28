package com.zenkit.video.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import com.zenkit.video.ui.theme.VideoMotion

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
