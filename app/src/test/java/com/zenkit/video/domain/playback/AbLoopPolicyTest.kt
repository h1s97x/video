package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AbLoopPolicyTest {

    @Test
    fun marksAThenBThenClears() {
        val none = AbLoopState.NONE
        assertFalse(none.hasA)
        assertFalse(none.isActive)

        val first = AbLoopPolicy.mark(none, positionMs = 5_000L, durationMs = 60_000L)
        assertFalse(first.rejected)
        assertEquals(5_000L, first.state.aMs)
        assertNull(first.state.bMs)
        assertTrue(first.state.hasA)
        assertFalse(first.state.isActive)

        val second = AbLoopPolicy.mark(first.state, positionMs = 12_000L, durationMs = 60_000L)
        assertFalse(second.rejected)
        assertEquals(AbLoopState(aMs = 5_000L, bMs = 12_000L), second.state)
        assertTrue(second.state.isActive)

        val third = AbLoopPolicy.mark(second.state, positionMs = 20_000L, durationMs = 60_000L)
        assertFalse(third.rejected)
        assertEquals(AbLoopState.NONE, third.state)
    }

    @Test
    fun rejectsBTooCloseToAAndKeepsState() {
        val onlyA = AbLoopState(aMs = 5_000L)
        val tooClose = AbLoopPolicy.mark(onlyA, positionMs = 5_400L, durationMs = 60_000L)
        assertTrue(tooClose.rejected)
        assertEquals(onlyA, tooClose.state)

        // 恰好相隔 1 秒允许
        val exactly = AbLoopPolicy.mark(onlyA, positionMs = 6_000L, durationMs = 60_000L)
        assertFalse(exactly.rejected)
        assertEquals(AbLoopState(aMs = 5_000L, bMs = 6_000L), exactly.state)

        // B 点早于 A 点同样拒绝
        val beforeA = AbLoopPolicy.mark(onlyA, positionMs = 3_000L, durationMs = 60_000L)
        assertTrue(beforeA.rejected)
        assertEquals(onlyA, beforeA.state)
    }

    @Test
    fun clampsPositionToDurationAndNegativeValues() {
        val start = AbLoopPolicy.mark(AbLoopState.NONE, positionMs = -200L, durationMs = 60_000L)
        assertEquals(0L, start.state.aMs)
        val clamped = AbLoopPolicy.mark(AbLoopState.NONE, positionMs = 90_000L, durationMs = 60_000L)
        assertEquals(60_000L, clamped.state.aMs)
        // 时长未知时只夹紧负值
        val unknown = AbLoopPolicy.mark(AbLoopState.NONE, positionMs = 90_000L, durationMs = 0L)
        assertEquals(90_000L, unknown.state.aMs)
    }

    @Test
    fun tightensRequiredGapForVeryShortVideos() {
        // 片长只有 400ms：允许在片尾设 B 点
        val result = AbLoopPolicy.mark(AbLoopState(aMs = 0L), positionMs = 400L, durationMs = 400L)
        assertFalse(result.rejected)
        assertEquals(400L, result.state.bMs)
    }

    @Test
    fun loopTargetReturnsAOnlyWhenPositionReachesB() {
        val active = AbLoopState(aMs = 5_000L, bMs = 12_000L)
        assertNull(AbLoopPolicy.loopTarget(active, positionMs = 4_999L))
        assertNull(AbLoopPolicy.loopTarget(active, positionMs = 11_999L))
        assertEquals(5_000L, AbLoopPolicy.loopTarget(active, positionMs = 12_000L))
        assertEquals(5_000L, AbLoopPolicy.loopTarget(active, positionMs = 13_500L))

        assertNull(AbLoopPolicy.loopTarget(AbLoopState.NONE, positionMs = 12_000L))
        assertNull(AbLoopPolicy.loopTarget(AbLoopState(aMs = 5_000L), positionMs = 12_000L))
    }
}
