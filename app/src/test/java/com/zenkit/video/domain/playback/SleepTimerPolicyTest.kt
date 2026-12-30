package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SleepTimerPolicyTest {

    @Test
    fun startsTimedOptionsFromNow() {
        val now = 1_700_000_000_000L
        assertEquals(
            SleepTimerState(option = SleepTimerOption.MIN_15, deadlineMs = now + 15 * 60_000L),
            SleepTimerPolicy.start(SleepTimerOption.MIN_15, now),
        )
        assertEquals(
            SleepTimerState(option = SleepTimerOption.MIN_30, deadlineMs = now + 30 * 60_000L),
            SleepTimerPolicy.start(SleepTimerOption.MIN_30, now),
        )
        assertEquals(
            SleepTimerState(option = SleepTimerOption.MIN_60, deadlineMs = now + 60 * 60_000L),
            SleepTimerPolicy.start(SleepTimerOption.MIN_60, now),
        )
    }

    @Test
    fun endOfVideoAndOffCarryNoDeadline() {
        val now = 1_700_000_000_000L
        val endOfVideo = SleepTimerPolicy.start(SleepTimerOption.END_OF_VIDEO, now)
        assertEquals(SleepTimerOption.END_OF_VIDEO, endOfVideo.option)
        assertEquals(0L, endOfVideo.deadlineMs)
        assertTrue(endOfVideo.active)
        assertFalse(SleepTimerPolicy.isExpired(endOfVideo, now + 24 * 60 * 60_000L))

        val off = SleepTimerPolicy.start(SleepTimerOption.OFF, now)
        assertEquals(SleepTimerState.NONE, off)
        assertFalse(off.active)
        assertFalse(SleepTimerPolicy.isExpired(off, now + 24 * 60 * 60_000L))
    }

    @Test
    fun remainingMsCountsDownAndClampsToZero() {
        val state = SleepTimerState(option = SleepTimerOption.MIN_15, deadlineMs = 1_000_000L)
        assertEquals(15 * 60_000L, SleepTimerPolicy.remainingMs(state, nowMs = 100_000L))
        assertEquals(60_000L, SleepTimerPolicy.remainingMs(state, nowMs = 940_000L))
        assertEquals(0L, SleepTimerPolicy.remainingMs(state, nowMs = 1_000_000L))
        assertEquals(0L, SleepTimerPolicy.remainingMs(state, nowMs = 2_000_000L))
        // 非限时选项没有剩余时间
        assertEquals(0L, SleepTimerPolicy.remainingMs(SleepTimerState(option = SleepTimerOption.END_OF_VIDEO), 0L))
        assertEquals(0L, SleepTimerPolicy.remainingMs(SleepTimerState.NONE, 0L))
    }

    @Test
    fun expiresExactlyAtDeadline() {
        val state = SleepTimerState(option = SleepTimerOption.MIN_30, deadlineMs = 5_000_000L)
        assertFalse(SleepTimerPolicy.isExpired(state, nowMs = 4_999_999L))
        assertTrue(SleepTimerPolicy.isExpired(state, nowMs = 5_000_000L))
        assertTrue(SleepTimerPolicy.isExpired(state, nowMs = 5_000_001L))
    }

    @Test
    fun choicesExcludeOffInFixedOrder() {
        assertEquals(
            listOf(
                SleepTimerOption.MIN_15,
                SleepTimerOption.MIN_30,
                SleepTimerOption.MIN_60,
                SleepTimerOption.END_OF_VIDEO,
            ),
            SleepTimerOption.CHOICES,
        )
        assertTrue(SleepTimerOption.MIN_15.isTimed)
        assertFalse(SleepTimerOption.END_OF_VIDEO.isTimed)
        assertFalse(SleepTimerOption.OFF.isTimed)
    }
}
