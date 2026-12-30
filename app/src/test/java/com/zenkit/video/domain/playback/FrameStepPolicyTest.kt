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
}
