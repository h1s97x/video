package com.zenkit.video.domain.gesture

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
