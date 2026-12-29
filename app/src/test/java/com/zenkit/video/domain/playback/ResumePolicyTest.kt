package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResumePolicyTest {

    @Test
    fun progressUnderThreeSecondsDoesNotResume() {
        assertEquals(0L, ResumePolicy.resumePosition(0L, 120_000L))
        assertEquals(0L, ResumePolicy.resumePosition(2_999L, 120_000L))
        assertEquals(3_000L, ResumePolicy.resumePosition(3_000L, 120_000L))
    }

    @Test
    fun progressNearEndResetsToStart() {
        // 距结尾不足 5 秒视为看完（恰好剩 5 秒也按看完处理，与 isFinished 一致）
        assertEquals(0L, ResumePolicy.resumePosition(115_001L, 120_000L))
        assertEquals(0L, ResumePolicy.resumePosition(120_000L, 120_000L))
        assertEquals(0L, ResumePolicy.resumePosition(115_000L, 120_000L))
        assertEquals(114_999L, ResumePolicy.resumePosition(114_999L, 120_000L))
    }

    @Test
    fun shortVideoDoesNotResume() {
        // 时长 6 秒时，任何 ≥1 秒的进度都落在结尾 5 秒内
        assertEquals(0L, ResumePolicy.resumePosition(3_000L, 6_000L))
        assertEquals(3_000L, ResumePolicy.resumePosition(3_000L, 0L))
    }

    @Test
    fun isFinishedMatchesEndMargin() {
        assertFalse(ResumePolicy.isFinished(114_999L, 120_000L))
        assertTrue(ResumePolicy.isFinished(115_000L, 120_000L))
        assertTrue(ResumePolicy.isFinished(130_000L, 120_000L))
        assertFalse(ResumePolicy.isFinished(60_000L, 0L))
    }

    @Test
    fun clampPositionHandlesUnknownDurationAndNegatives() {
        assertEquals(0L, ResumePolicy.clampPosition(-10L, 120_000L))
        assertEquals(120_000L, ResumePolicy.clampPosition(200_000L, 120_000L))
        assertEquals(50_000L, ResumePolicy.clampPosition(50_000L, 0L))
        assertEquals(0L, ResumePolicy.clampPosition(-5L, 0L))
    }

    @Test
    fun fractionAndPercentAreClamped() {
        assertEquals(0f, ResumePolicy.fraction(60_000L, 0L))
        assertEquals(0f, ResumePolicy.fraction(-1L, 100L))
        assertEquals(1f, ResumePolicy.fraction(200L, 100L))
        assertEquals(0.25f, ResumePolicy.fraction(25L, 100L))

        assertEquals(0, ResumePolicy.percent(50L, 0L))
        assertEquals(33, ResumePolicy.percent(1L, 3L))
        assertEquals(100, ResumePolicy.percent(999L, 100L))
        assertEquals(0, ResumePolicy.percent(-50L, 100L))
    }

    @Test
    fun resumePositionHandlesNegativeDurationAndNegativePosition() {
        assertEquals(5_000L, ResumePolicy.resumePosition(5_000L, -100L))
        assertEquals(0L, ResumePolicy.resumePosition(130_000L, 120_000L))
        assertEquals(0L, ResumePolicy.resumePosition(-5_000L, 120_000L))
        assertEquals(0L, ResumePolicy.resumePosition(-100L, 0L))
        assertEquals(3_000L, ResumePolicy.resumePosition(3_000L, 0L))
    }

    @Test
    fun clampAndFinishedWithNegativeDurations() {
        assertEquals(50_000L, ResumePolicy.clampPosition(50_000L, -100L))
        assertEquals(0L, ResumePolicy.clampPosition(-1L, -100L))
        assertFalse(ResumePolicy.isFinished(5_000L, -100L))
        assertFalse(ResumePolicy.isFinished(-10L, 120_000L))
        assertTrue(ResumePolicy.isFinished(3_000L, 6_000L))
        assertEquals(0f, ResumePolicy.fraction(10L, -1L))
        assertEquals(0, ResumePolicy.percent(10L, -1L))
    }

    @Test
    fun percentRoundsToNearestInteger() {
        assertEquals(67, ResumePolicy.percent(2L, 3L))
        assertEquals(63, ResumePolicy.percent(5L, 8L))
        assertEquals(17, ResumePolicy.percent(1L, 6L))
        assertEquals(50, ResumePolicy.percent(1L, 2L))
        assertEquals(1, ResumePolicy.percent(1L, 200L))
    }
}
