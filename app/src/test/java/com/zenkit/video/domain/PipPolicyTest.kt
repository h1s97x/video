package com.zenkit.video.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PipPolicyTest {

    @Test
    fun clampAspectKeepsValidRatiosAndFallsBackForInvalid() {
        assertEquals(16f / 9f, PipPolicy.clampAspect(16f / 9f))
        assertEquals(PipPolicy.MAX_ASPECT, PipPolicy.clampAspect(3.5f))
        assertEquals(PipPolicy.MIN_ASPECT, PipPolicy.clampAspect(0.2f))
        assertEquals(PipPolicy.DEFAULT_ASPECT, PipPolicy.clampAspect(0f))
        assertEquals(PipPolicy.DEFAULT_ASPECT, PipPolicy.clampAspect(-1f))
        assertEquals(PipPolicy.DEFAULT_ASPECT, PipPolicy.clampAspect(Float.NaN))
        assertEquals(PipPolicy.DEFAULT_ASPECT, PipPolicy.clampAspect(Float.POSITIVE_INFINITY))
    }

    @Test
    fun rationalUsesThousandthsForWideAndTallVideos() {
        assertEquals(1778 to 1000, PipPolicy.rational(16f / 9f))
        assertEquals(1000 to 1333, PipPolicy.rational(0.75f))
        assertEquals(2390 to 1000, PipPolicy.rational(4f))
        assertEquals(1000 to 2390, PipPolicy.rational(0.1f))
    }

    @Test
    fun rationalHandlesSquareAndInvalidAspects() {
        assertEquals(1000 to 1000, PipPolicy.rational(1f))
        assertEquals(1778 to 1000, PipPolicy.rational(0f))
        assertEquals(1778 to 1000, PipPolicy.rational(Float.NaN))
        assertEquals(1778 to 1000, PipPolicy.rational(Float.POSITIVE_INFINITY))
        assertEquals(1778 to 1000, PipPolicy.rational(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun autoEnterOnlyWhilePlayingWithoutError() {
        assertTrue(PipPolicy.canAutoEnter(hasVideo = true, isPlaying = true, hasError = false))
        assertFalse(PipPolicy.canAutoEnter(hasVideo = true, isPlaying = false, hasError = false))
        assertFalse(PipPolicy.canAutoEnter(hasVideo = true, isPlaying = true, hasError = true))
        assertFalse(PipPolicy.canAutoEnter(hasVideo = false, isPlaying = true, hasError = false))
        assertFalse(PipPolicy.canAutoEnter(hasVideo = false, isPlaying = false, hasError = true))
    }
}
