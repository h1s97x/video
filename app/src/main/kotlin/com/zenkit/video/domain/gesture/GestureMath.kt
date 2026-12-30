package com.zenkit.video.domain.gesture

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** 播放器单击分区：左 / 中 / 右。 */
enum class TapZone { LEFT, CENTER, RIGHT }

/** 播放器手势模式。 */
enum class GestureMode { NONE, SEEK, BRIGHTNESS, VOLUME }

/**
 * 播放器手势换算（纯数学，与 Android 视图解耦，可 JVM 单测）。
 * 坐标约定：`totalDx > 0` 向右滑，`totalDy > 0` 向下滑（与 MotionEvent 一致）。
 */
object GestureMath {
    const val SEEK_STEP_MS = 10_000L
    const val MIN_SEEK_RANGE_MS = 15_000L
    const val MAX_SEEK_RANGE_MS = 300_000L
    const val DEFAULT_SEEK_RANGE_MS = 60_000L
    const val BRIGHTNESS_MIN = 0.01f

    /** 长按屏幕时的临时倍速（松开后恢复到用户设置的倍速）。 */
    const val BOOST_SPEED = 2.0f

    /**
     * 触摸落点是否位于当前可见的控制层区域（顶部栏或底部控制栏）。
     * 控制层可见时落在这些区域内的点击 / 双击 / 拖动不再触发全屏手势，避免与按钮、进度条冲突。
     */
    fun isControlOverlay(
        y: Float,
        height: Float,
        topBarHeight: Float,
        bottomBarHeight: Float,
        controlsVisible: Boolean,
    ): Boolean {
        if (!controlsVisible) return false
        if (topBarHeight > 0f && y < topBarHeight) return true
        if (bottomBarHeight > 0f && height > 0f && y >= height - bottomBarHeight) return true
        return false
    }

    /** 单击落点：左右各 30% 区域为快退 / 快进，中间 40% 为播放暂停。 */
    fun tapZone(x: Float, width: Float): TapZone = when {
        width <= 0f -> TapZone.CENTER
        x < width * 0.3f -> TapZone.LEFT
        x > width * 0.7f -> TapZone.RIGHT
        else -> TapZone.CENTER
    }

    /** 双击快进 / 快退的目标位置；中间区域返回原位。 */
    fun tapSeekTarget(positionMs: Long, zone: TapZone, durationMs: Long): Long = when (zone) {
        TapZone.LEFT -> clampSeek(positionMs - SEEK_STEP_MS, durationMs)
        TapZone.RIGHT -> clampSeek(positionMs + SEEK_STEP_MS, durationMs)
        TapZone.CENTER -> clampSeek(positionMs, durationMs)
    }

    /**
     * 拖动开始后判定手势类型：
     * 位移未超过 [thresholdPx] 返回 NONE；横向位移不小于纵向 → 进度；否则左半屏亮度、右半屏音量。
     */
    fun detectMode(totalDx: Float, totalDy: Float, startX: Float, width: Float, thresholdPx: Float): GestureMode {
        if (abs(totalDx) < thresholdPx && abs(totalDy) < thresholdPx) return GestureMode.NONE
        return if (abs(totalDx) >= abs(totalDy)) {
            GestureMode.SEEK
        } else if (width > 0f && startX < width / 2f) {
            GestureMode.BRIGHTNESS
        } else {
            GestureMode.VOLUME
        }
    }

    /** 横滑满宽对应的时长刻度：时长的一半，夹在 15 秒–300 秒。 */
    fun seekRangeMs(durationMs: Long): Long =
        if (durationMs <= 0L) DEFAULT_SEEK_RANGE_MS else (durationMs / 2).coerceIn(MIN_SEEK_RANGE_MS, MAX_SEEK_RANGE_MS)

    /** 横滑位移换算成毫秒增量（右滑为正）。 */
    fun seekDeltaMs(totalDx: Float, widthPx: Float, durationMs: Long): Long =
        if (widthPx <= 0f) 0L else (totalDx / widthPx * seekRangeMs(durationMs)).toLong()

    /** 横滑后的目标进度，夹在 0..时长 之间。 */
    fun seekTarget(startPositionMs: Long, totalDx: Float, widthPx: Float, durationMs: Long): Long =
        clampSeek(startPositionMs + seekDeltaMs(totalDx, widthPx, durationMs), durationMs)

    fun clampSeek(positionMs: Long, durationMs: Long): Long =
        if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else positionMs.coerceAtLeast(0L)

    /** 竖滑比例：半屏高度对应满量程，向上滑（dy 为负）为正，结果夹在 -1..1。 */
    fun verticalFraction(totalDy: Float, heightPx: Float): Float {
        if (heightPx <= 0f) return 0f
        val value = (-totalDy / (heightPx / 2f)).coerceIn(-1f, 1f)
        // 归一化 -0.0，避免调用方比较时出现 -0.0 != 0.0
        return if (value == 0f) 0f else value
    }

    /** 竖滑亮度：0.01–1（0 在 Android 里表示跟随系统，所以不取 0）。 */
    fun brightnessTarget(start: Float, verticalFraction: Float): Float =
        (start + verticalFraction).coerceIn(BRIGHTNESS_MIN, 1f)

    /** 竖滑音量档位：0..maxLevel。 */
    fun volumeTarget(startLevel: Int, verticalFraction: Float, maxLevel: Int): Int =
        if (maxLevel <= 0) 0 else (startLevel + verticalFraction * maxLevel).roundToInt().coerceIn(0, maxLevel)

    fun brightnessPercent(brightness: Float): Int =
        (brightness.coerceIn(0f, 1f) * 100f).roundToInt()

    fun volumePercent(level: Int, maxLevel: Int): Int =
        if (maxLevel <= 0) 0 else (level.toFloat() / maxLevel * 100f).roundToInt().coerceIn(0, 100)

    /** HUD 文案：`+10 秒`、`-5 秒`、`0 秒`。 */
    fun formatDelta(deltaMs: Long): String {
        val seconds = abs(deltaMs) / 1000.0
        val number = if (seconds % 1.0 == 0.0) seconds.toLong().toString() else String.format(Locale.US, "%.1f", seconds)
        return when {
            deltaMs > 0L -> "+$number 秒"
            deltaMs < 0L -> "-$number 秒"
            else -> "0 秒"
        }
    }
}
