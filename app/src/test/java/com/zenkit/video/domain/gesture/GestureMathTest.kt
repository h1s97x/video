package com.zenkit.video.domain.gesture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GestureMathTest {

    @Test
    fun tapZoneSplitsWidthIntoLeftCenterRight() {
        assertEquals(TapZone.LEFT, GestureMath.tapZone(0f, 1000f))
        assertEquals(TapZone.LEFT, GestureMath.tapZone(299f, 1000f))
        assertEquals(TapZone.CENTER, GestureMath.tapZone(300f, 1000f))
        assertEquals(TapZone.CENTER, GestureMath.tapZone(500f, 1000f))
        assertEquals(TapZone.CENTER, GestureMath.tapZone(700f, 1000f))
        assertEquals(TapZone.RIGHT, GestureMath.tapZone(701f, 1000f))
        assertEquals(TapZone.RIGHT, GestureMath.tapZone(1000f, 1000f))
        assertEquals(TapZone.CENTER, GestureMath.tapZone(10f, 0f))
    }

    @Test
    fun tapSeekTargetMovesTenSecondsAndClamps() {
        assertEquals(40_000L, GestureMath.tapSeekTarget(50_000L, TapZone.LEFT, 120_000L))
        assertEquals(60_000L, GestureMath.tapSeekTarget(50_000L, TapZone.RIGHT, 120_000L))
        assertEquals(0L, GestureMath.tapSeekTarget(4_000L, TapZone.LEFT, 120_000L))
        assertEquals(120_000L, GestureMath.tapSeekTarget(115_000L, TapZone.RIGHT, 120_000L))
        assertEquals(50_000L, GestureMath.tapSeekTarget(50_000L, TapZone.CENTER, 120_000L))
        assertEquals(60_000L, GestureMath.tapSeekTarget(50_000L, TapZone.RIGHT, 0L))
    }

    @Test
    fun detectModeUsesThresholdAndDominantAxis() {
        // 位移小于阈值 → 未定
        assertEquals(GestureMode.NONE, GestureMath.detectMode(5f, 4f, 100f, 1000f, 20f))
        // 横向主导 → 进度
        assertEquals(GestureMode.SEEK, GestureMath.detectMode(30f, 10f, 100f, 1000f, 20f))
        assertEquals(GestureMode.SEEK, GestureMath.detectMode(-30f, 29f, 800f, 1000f, 20f))
        // 纵向主导：左半亮度、右半音量
        assertEquals(GestureMode.BRIGHTNESS, GestureMath.detectMode(10f, 30f, 200f, 1000f, 20f))
        assertEquals(GestureMode.VOLUME, GestureMath.detectMode(10f, -30f, 800f, 1000f, 20f))
        // 刚好在竖直中线算右半
        assertEquals(GestureMode.VOLUME, GestureMath.detectMode(0f, 30f, 500f, 1000f, 20f))
    }

    @Test
    fun seekRangeIsHalfDurationClamped() {
        assertEquals(60_000L, GestureMath.seekRangeMs(0L))
        assertEquals(60_000L, GestureMath.seekRangeMs(-5L))
        assertEquals(15_000L, GestureMath.seekRangeMs(20_000L))
        assertEquals(60_000L, GestureMath.seekRangeMs(120_000L))
        assertEquals(300_000L, GestureMath.seekRangeMs(1_200_000L))
    }

    @Test
    fun seekDeltaAndTargetScaleWithWidth() {
        // 时长 120 秒 → 刻度 60 秒；满宽 1000 像素
        assertEquals(30_000L, GestureMath.seekDeltaMs(500f, 1000f, 120_000L))
        assertEquals(-15_000L, GestureMath.seekDeltaMs(-250f, 1000f, 120_000L))
        assertEquals(0L, GestureMath.seekDeltaMs(500f, 0f, 120_000L))
        assertEquals(80_000L, GestureMath.seekTarget(50_000L, 500f, 1000f, 120_000L))
        assertEquals(0L, GestureMath.seekTarget(10_000L, -800f, 1000f, 120_000L))
        assertEquals(120_000L, GestureMath.seekTarget(100_000L, 800f, 1000f, 120_000L))
    }

    @Test
    fun verticalFractionHalfHeightIsFullRange() {
        assertEquals(0f, GestureMath.verticalFraction(0f, 1000f))
        assertEquals(1f, GestureMath.verticalFraction(-500f, 1000f))
        assertEquals(-1f, GestureMath.verticalFraction(500f, 1000f))
        assertEquals(1f, GestureMath.verticalFraction(-2000f, 1000f))
        assertEquals(0f, GestureMath.verticalFraction(-100f, 0f))
    }

    @Test
    fun brightnessTargetStaysInUsableRange() {
        assertEquals(0.7f, GestureMath.brightnessTarget(0.5f, 0.2f), 0.0001f)
        assertEquals(1f, GestureMath.brightnessTarget(0.5f, 1f))
        assertEquals(GestureMath.BRIGHTNESS_MIN, GestureMath.brightnessTarget(0.5f, -1f))
        assertEquals(GestureMath.BRIGHTNESS_MIN, GestureMath.brightnessTarget(0f, 0f))
    }

    @Test
    fun volumeTargetRoundsAndClamps() {
        assertEquals(13, GestureMath.volumeTarget(5, 0.5f, 15))
        assertEquals(5, GestureMath.volumeTarget(5, 0f, 15))
        assertEquals(15, GestureMath.volumeTarget(5, 1f, 15))
        assertEquals(0, GestureMath.volumeTarget(5, -1f, 15))
        assertEquals(0, GestureMath.volumeTarget(3, 0.5f, 0))
    }

    @Test
    fun percentFormatting() {
        assertEquals(50, GestureMath.brightnessPercent(0.5f))
        assertEquals(100, GestureMath.brightnessPercent(1.5f))
        assertEquals(0, GestureMath.brightnessPercent(-0.2f))
        assertEquals(100, GestureMath.brightnessPercent(1f))
        assertEquals(47, GestureMath.volumePercent(7, 15))
        assertEquals(100, GestureMath.volumePercent(20, 15))
        assertEquals(0, GestureMath.volumePercent(-1, 15))
        assertEquals(0, GestureMath.volumePercent(3, 0))
    }

    @Test
    fun formatDeltaShowsSignedSeconds() {
        assertEquals("+10 秒", GestureMath.formatDelta(10_000L))
        assertEquals("-5 秒", GestureMath.formatDelta(-5_000L))
        assertEquals("0 秒", GestureMath.formatDelta(0L))
        assertEquals("+1.5 秒", GestureMath.formatDelta(1_500L))
        assertEquals("-12 秒", GestureMath.formatDelta(-12_000L))
        assertEquals("-0.5 秒", GestureMath.formatDelta(-500L))
    }

    @Test
    fun boostSpeedIsTwiceNormalSpeed() {
        assertEquals(2.0f, GestureMath.BOOST_SPEED)
    }

    @Test
    fun controlOverlayBlocksOnlyVisibleTopAndBottomRegions() {
        assertFalse(GestureMath.isControlOverlay(50f, 1000f, 120f, 150f, controlsVisible = false))
        assertTrue(GestureMath.isControlOverlay(50f, 1000f, 120f, 150f, controlsVisible = true))
        assertTrue(GestureMath.isControlOverlay(119.9f, 1000f, 120f, 150f, controlsVisible = true))
        assertFalse(GestureMath.isControlOverlay(120f, 1000f, 120f, 150f, controlsVisible = true))
        assertFalse(GestureMath.isControlOverlay(500f, 1000f, 120f, 150f, controlsVisible = true))
        assertFalse(GestureMath.isControlOverlay(849.9f, 1000f, 120f, 150f, controlsVisible = true))
        assertTrue(GestureMath.isControlOverlay(850f, 1000f, 120f, 150f, controlsVisible = true))
        assertTrue(GestureMath.isControlOverlay(1000f, 1000f, 120f, 150f, controlsVisible = true))
        // 未测量到对应控制栏高度时不拦截
        assertFalse(GestureMath.isControlOverlay(50f, 1000f, 0f, 150f, controlsVisible = true))
        assertFalse(GestureMath.isControlOverlay(950f, 1000f, 120f, 0f, controlsVisible = true))
        assertFalse(GestureMath.isControlOverlay(950f, 0f, 120f, 150f, controlsVisible = true))
        assertTrue(GestureMath.isControlOverlay(50f, 0f, 120f, 150f, controlsVisible = true))
    }

    @Test
    fun tapZoneHandlesOutOfBoundsCoordinates() {
        assertEquals(TapZone.LEFT, GestureMath.tapZone(-10f, 1000f))
        assertEquals(TapZone.CENTER, GestureMath.tapZone(10f, -100f))
        assertEquals(TapZone.LEFT, GestureMath.tapZone(0f, 0.1f))
        assertEquals(TapZone.RIGHT, GestureMath.tapZone(100f, 100f))
    }

    @Test
    fun tapSeekTargetClampsWhenDurationUnknownOrPositionOutOfRange() {
        assertEquals(0L, GestureMath.tapSeekTarget(0L, TapZone.LEFT, 120_000L))
        assertEquals(120_000L, GestureMath.tapSeekTarget(120_000L, TapZone.RIGHT, 120_000L))
        assertEquals(120_000L, GestureMath.tapSeekTarget(200_000L, TapZone.CENTER, 120_000L))
        assertEquals(0L, GestureMath.tapSeekTarget(-5_000L, TapZone.CENTER, 0L))
        assertEquals(10_000L, GestureMath.tapSeekTarget(0L, TapZone.RIGHT, 0L))
    }

    @Test
    fun detectModeThresholdIsInclusiveAndVerticalNeedsKnownWidth() {
        assertEquals(GestureMode.NONE, GestureMath.detectMode(19.9f, 19.9f, 100f, 1000f, 20f))
        // 恰好等于阈值即开始识别
        assertEquals(GestureMode.SEEK, GestureMath.detectMode(20f, 0f, 100f, 1000f, 20f))
        assertEquals(GestureMode.BRIGHTNESS, GestureMath.detectMode(0f, -20f, 100f, 1000f, 20f))
        // 斜向位移相等时按横向进度处理
        assertEquals(GestureMode.SEEK, GestureMath.detectMode(30f, 30f, 100f, 1000f, 20f))
        // 宽度未知或非法时纵向手势一律归为音量
        assertEquals(GestureMode.VOLUME, GestureMath.detectMode(0f, 30f, 100f, 0f, 20f))
        assertEquals(GestureMode.VOLUME, GestureMath.detectMode(1f, 30f, -10f, -1f, 20f))
    }

    @Test
    fun seekRangeAndDeltaHandleClampEdges() {
        assertEquals(15_000L, GestureMath.seekRangeMs(29_999L))
        assertEquals(15_000L, GestureMath.seekRangeMs(30_000L))
        assertEquals(300_000L, GestureMath.seekRangeMs(600_000L))
        assertEquals(300_000L, GestureMath.seekRangeMs(600_002L))
        assertEquals(300_000L, GestureMath.seekRangeMs(10_000_000L))

        // 位移换算向零截断
        assertEquals(60L, GestureMath.seekDeltaMs(1f, 1000f, 120_000L))
        assertEquals(-60L, GestureMath.seekDeltaMs(-1f, 1000f, 120_000L))
        assertEquals(0L, GestureMath.seekDeltaMs(0.01f, 1000f, 120_000L))
        assertEquals(0L, GestureMath.seekDeltaMs(500f, -100f, 120_000L))
    }

    @Test
    fun verticalFractionNormalizesNegativeZeroAndHandlesDownward() {
        assertEquals(0, java.lang.Float.floatToRawIntBits(GestureMath.verticalFraction(0f, 1000f)))
        assertEquals(0, java.lang.Float.floatToRawIntBits(GestureMath.verticalFraction(-0.0f, 1000f)))
        assertEquals(-0.5f, GestureMath.verticalFraction(250f, 1000f))
        assertEquals(0f, GestureMath.verticalFraction(100f, -5f))
    }

    @Test
    fun brightnessAndVolumeTargetsClampAtEdges() {
        assertEquals(1f, GestureMath.brightnessTarget(1.5f, 0f))
        assertEquals(GestureMath.BRIGHTNESS_MIN, GestureMath.brightnessTarget(-1f, 0f))
        assertEquals(7, GestureMath.volumeTarget(5, 0.1f, 15))
        assertEquals(0, GestureMath.volumeTarget(-10, 0f, 15))
        assertEquals(15, GestureMath.volumeTarget(99, 0f, 15))
        assertEquals(33, GestureMath.brightnessPercent(0.333f))
        assertEquals(67, GestureMath.volumePercent(2, 3))
    }

    @Test
    fun formatDeltaHandlesSubSecondAndLargeValues() {
        assertEquals("+1 秒", GestureMath.formatDelta(1_000L))
        assertEquals("-1 秒", GestureMath.formatDelta(-1_000L))
        assertEquals("+0.6 秒", GestureMath.formatDelta(600L))
        assertEquals("+0.1 秒", GestureMath.formatDelta(100L))
        assertEquals("+90 秒", GestureMath.formatDelta(90_000L))
        assertEquals("+0.0 秒", GestureMath.formatDelta(1L))
    }
}
