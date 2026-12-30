package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class FrameStepPolicyTest {

    @Test
    fun stepsForwardAndBackwardByDefaultFrameDuration() {
        assertEquals(5_033L, FrameStepPolicy.stepMs(5_000L, forward = true, durationMs = 60_000L))
        assertEquals(4_967L, FrameStepPolicy.stepMs(5_000L, forward = false, durationMs = 60_000L))
        assertEquals(33L, FrameStepPolicy.stepMs(0L, forward = true, durationMs = 60_000L))
    }

    @Test
    fun clampsResultWithinDuration() {
        assertEquals(0L, FrameStepPolicy.stepMs(10L, forward = false, durationMs = 60_000L))
        assertEquals(0L, FrameStepPolicy.stepMs(0L, forward = false, durationMs = 60_000L))
        assertEquals(60_000L, FrameStepPolicy.stepMs(59_990L, forward = true, durationMs = 60_000L))
        assertEquals(60_000L, FrameStepPolicy.stepMs(60_000L, forward = true, durationMs = 60_000L))
    }

    @Test
    fun supportsCustomStepAndToleratesInvalidInputs() {
        assertEquals(5_500L, FrameStepPolicy.stepMs(5_000L, forward = true, durationMs = 60_000L, stepMs = 500L))
        assertEquals(4_500L, FrameStepPolicy.stepMs(5_000L, forward = false, durationMs = 60_000L, stepMs = 500L))
        // 步长非法按 1ms 处理
        assertEquals(5_001L, FrameStepPolicy.stepMs(5_000L, forward = true, durationMs = 60_000L, stepMs = 0L))
        // 时长非法时只夹紧负位置
        assertEquals(1_000L, FrameStepPolicy.stepMs(1_000L, forward = true, durationMs = 0L))
        assertEquals(0L, FrameStepPolicy.stepMs(-50L, forward = false, durationMs = -1L))
        // 当前值超出时长时先夹到末尾
        assertEquals(60_000L, FrameStepPolicy.stepMs(70_000L, forward = true, durationMs = 60_000L))
        assertEquals(59_967L, FrameStepPolicy.stepMs(70_000L, forward = false, durationMs = 60_000L))
    }

    @Test
    fun derivesStepFromFrameRateAndClampsToSupportedRange() {
        assertEquals(42L, FrameStepPolicy.stepMsFor(24f))
        assertEquals(40L, FrameStepPolicy.stepMsFor(25f))
        assertEquals(33L, FrameStepPolicy.stepMsFor(30f))
        assertEquals(20L, FrameStepPolicy.stepMsFor(50f))
        assertEquals(17L, FrameStepPolicy.stepMsFor(60f))
        assertEquals(8L, FrameStepPolicy.stepMsFor(120f))
        // 高帧率被夹到最小步长 8ms，极低帧率被夹到最大步长 100ms
        assertEquals(FrameStepPolicy.MIN_STEP_MS, FrameStepPolicy.stepMsFor(240f))
        assertEquals(FrameStepPolicy.MAX_STEP_MS, FrameStepPolicy.stepMsFor(1f))
    }

    @Test
    fun fallsBackTo30FpsWhenFrameRateIsUnavailableOrAbnormal() {
        assertEquals(FrameStepPolicy.DEFAULT_STEP_MS, FrameStepPolicy.stepMsFor(0f))
        assertEquals(FrameStepPolicy.DEFAULT_STEP_MS, FrameStepPolicy.stepMsFor(-30f))
        assertEquals(FrameStepPolicy.DEFAULT_STEP_MS, FrameStepPolicy.stepMsFor(Float.NaN))
        assertEquals(FrameStepPolicy.DEFAULT_STEP_MS, FrameStepPolicy.stepMsFor(Float.POSITIVE_INFINITY))
        assertEquals(FrameStepPolicy.DEFAULT_STEP_MS, FrameStepPolicy.stepMsFor(300f))
        assertEquals(FrameStepPolicy.DEFAULT_STEP_MS, FrameStepPolicy.stepMsFor(0.5f))
    }

    @Test
    fun stepsByActualFrameRateAndToleratesMissingFrameRate() {
        // 60fps：单帧约 17ms
        assertEquals(5_017L, FrameStepPolicy.stepByFrameRate(5_000L, forward = true, durationMs = 60_000L, frameRate = 60f))
        assertEquals(4_983L, FrameStepPolicy.stepByFrameRate(5_000L, forward = false, durationMs = 60_000L, frameRate = 60f))
        assertEquals(17L, FrameStepPolicy.stepByFrameRate(0L, forward = true, durationMs = 60_000L, frameRate = 60f))
        // 越界夹紧
        assertEquals(60_000L, FrameStepPolicy.stepByFrameRate(59_999L, forward = true, durationMs = 60_000L, frameRate = 60f))
        assertEquals(0L, FrameStepPolicy.stepByFrameRate(5L, forward = false, durationMs = 60_000L, frameRate = 60f))
        // 帧率缺失 / 异常时回退 30fps 的 33ms
        assertEquals(5_033L, FrameStepPolicy.stepByFrameRate(5_000L, forward = true, durationMs = 60_000L, frameRate = 0f))
        assertEquals(4_967L, FrameStepPolicy.stepByFrameRate(5_000L, forward = false, durationMs = 60_000L, frameRate = Float.NaN))
        // 24fps：单帧约 42ms
        assertEquals(5_042L, FrameStepPolicy.stepByFrameRate(5_000L, forward = true, durationMs = 60_000L, frameRate = 24f))
    }
}
