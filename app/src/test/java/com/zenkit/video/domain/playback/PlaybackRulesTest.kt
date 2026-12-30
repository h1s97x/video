package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackRulesTest {

    @Test
    fun speedOptionsCoverHalfToDouble() {
        assertEquals(listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f), PlaybackSpeed.OPTIONS)
        assertEquals(0.5f, PlaybackSpeed.MIN)
        assertEquals(2.0f, PlaybackSpeed.MAX)
        assertEquals(1.0f, PlaybackSpeed.DEFAULT)
    }

    @Test
    fun sanitizeSnapsToNearestOption() {
        assertEquals(1.0f, PlaybackSpeed.sanitize(Float.NaN))
        assertEquals(1.0f, PlaybackSpeed.sanitize(1.0f))
        assertEquals(1.5f, PlaybackSpeed.sanitize(1.4f))
        assertEquals(0.5f, PlaybackSpeed.sanitize(0.1f))
        assertEquals(0.5f, PlaybackSpeed.sanitize(-3f))
        assertEquals(2.0f, PlaybackSpeed.sanitize(5f))
        assertEquals(1.25f, PlaybackSpeed.sanitize(1.26f))
    }

    @Test
    fun sanitizeClampsInfinitiesAndExtremesToBoundaryOptions() {
        assertEquals(2.0f, PlaybackSpeed.sanitize(Float.POSITIVE_INFINITY))
        assertEquals(0.5f, PlaybackSpeed.sanitize(Float.NEGATIVE_INFINITY))
        assertEquals(2.0f, PlaybackSpeed.sanitize(Float.MAX_VALUE))
        assertEquals(0.5f, PlaybackSpeed.sanitize(-Float.MAX_VALUE))
        assertEquals(2.0f, PlaybackSpeed.sanitize(1.9999f))
        assertEquals(0.5f, PlaybackSpeed.sanitize(0.5001f))
        assertEquals(2.0f, PlaybackSpeed.sanitize(100f))
    }

    @Test
    fun sanitizeBreaksMidpointTiesTowardLowerOption() {
        // 0.625 恰好位于 0.5 与 0.75 中间，取靠前档位；0.875 位于 0.75 与 1.0 中间
        assertEquals(0.5f, PlaybackSpeed.sanitize(0.625f))
        assertEquals(0.75f, PlaybackSpeed.sanitize(0.875f))
        assertEquals(1.0f, PlaybackSpeed.sanitize(1.125f))
        assertEquals(1.25f, PlaybackSpeed.sanitize(1.375f))
        assertEquals(1.5f, PlaybackSpeed.sanitize(1.75f))
    }

    @Test
    fun nextAndPreviousClampInfiniteInput() {
        // +∞ 先夹到 2.0×（最后一档），-∞ 先夹到 0.5×（第一档），再按循环规则进退
        assertEquals(0.5f, PlaybackSpeed.next(Float.POSITIVE_INFINITY))
        assertEquals(0.75f, PlaybackSpeed.next(Float.NEGATIVE_INFINITY))
        assertEquals(1.5f, PlaybackSpeed.previous(Float.POSITIVE_INFINITY))
        assertEquals(2.0f, PlaybackSpeed.previous(Float.NEGATIVE_INFINITY))
        assertEquals("2.0×", PlaybackSpeed.label(Float.POSITIVE_INFINITY))
        assertEquals("0.5×", PlaybackSpeed.label(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun labelsAreFormattedWithTimesSign() {
        assertEquals("0.5×", PlaybackSpeed.label(0.5f))
        assertEquals("0.75×", PlaybackSpeed.label(0.75f))
        assertEquals("1.0×", PlaybackSpeed.label(1.0f))
        assertEquals("1.25×", PlaybackSpeed.label(1.25f))
        assertEquals("1.5×", PlaybackSpeed.label(1.5f))
        assertEquals("2.0×", PlaybackSpeed.label(2.0f))
        assertEquals("1.0×", PlaybackSpeed.label(Float.NaN))
    }

    @Test
    fun speedHintAndDefaultFlagMatchSanitizedOption() {
        assertEquals("慢放", PlaybackSpeed.hint(0.5f))
        assertEquals("慢放", PlaybackSpeed.hint(0.75f))
        assertEquals("标准", PlaybackSpeed.hint(1.0f))
        assertEquals("快进", PlaybackSpeed.hint(1.25f))
        assertEquals("快进", PlaybackSpeed.hint(2.0f))
        assertEquals("标准", PlaybackSpeed.hint(Float.NaN))
        assertEquals("快进", PlaybackSpeed.hint(9f))
        assertEquals("慢放", PlaybackSpeed.hint(-1f))
        assertTrue(PlaybackSpeed.isDefault(1.0f))
        assertTrue(PlaybackSpeed.isDefault(1.04f))
        assertTrue(PlaybackSpeed.isDefault(Float.NaN))
        assertFalse(PlaybackSpeed.isDefault(0.5f))
        assertFalse(PlaybackSpeed.isDefault(1.5f))
        assertFalse(PlaybackSpeed.isDefault(2.0f))
    }

    @Test
    fun nextAndPreviousWrapAround() {
        assertEquals(0.75f, PlaybackSpeed.next(0.5f))
        assertEquals(1.25f, PlaybackSpeed.next(1.0f))
        assertEquals(0.5f, PlaybackSpeed.next(2.0f))
        assertEquals(2.0f, PlaybackSpeed.previous(0.5f))
        assertEquals(1.0f, PlaybackSpeed.previous(1.25f))
        // 非法输入先夹到最近档位再进退
        assertEquals(1.25f, PlaybackSpeed.next(Float.NaN))
    }

    @Test
    fun repeatModeCycles() {
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
        assertEquals("顺序播放", RepeatMode.OFF.label)
        assertEquals("列表循环", RepeatMode.ALL.label)
        assertEquals("单曲循环", RepeatMode.ONE.label)
    }

    @Test
    fun repeatModeRestoresFromStoredOrdinalAndFallsBack() {
        assertEquals(RepeatMode.OFF, RepeatMode.DEFAULT)
        RepeatMode.entries.forEach { mode ->
            assertEquals(mode, RepeatMode.fromStored(mode.ordinal))
        }
        assertEquals(RepeatMode.DEFAULT, RepeatMode.fromStored(-1))
        assertEquals(RepeatMode.DEFAULT, RepeatMode.fromStored(RepeatMode.entries.size))
        assertEquals(RepeatMode.DEFAULT, RepeatMode.fromStored(Int.MAX_VALUE))
        assertEquals(RepeatMode.DEFAULT, RepeatMode.fromStored(Int.MIN_VALUE))
    }

    @Test
    fun clampIndexHandlesEmptyAndOutOfRange() {
        assertEquals(0, PlaybackQueue.clampIndex(3, 0))
        assertEquals(0, PlaybackQueue.clampIndex(-1, 3))
        assertEquals(2, PlaybackQueue.clampIndex(9, 3))
        assertEquals(1, PlaybackQueue.clampIndex(1, 3))
    }

    @Test
    fun nextIndexFollowsRepeatMode() {
        // 顺序播放
        assertEquals(1, PlaybackQueue.nextIndex(0, 3, RepeatMode.OFF))
        assertEquals(2, PlaybackQueue.nextIndex(1, 3, RepeatMode.OFF))
        assertNull(PlaybackQueue.nextIndex(2, 3, RepeatMode.OFF))
        // 列表循环
        assertEquals(1, PlaybackQueue.nextIndex(0, 3, RepeatMode.ALL))
        assertEquals(0, PlaybackQueue.nextIndex(2, 3, RepeatMode.ALL))
        // 单曲循环
        assertEquals(1, PlaybackQueue.nextIndex(1, 3, RepeatMode.ONE))
        // 空队列
        assertNull(PlaybackQueue.nextIndex(0, 0, RepeatMode.ALL))
    }

    @Test
    fun previousIndexFollowsRepeatMode() {
        assertEquals(0, PlaybackQueue.previousIndex(0, 3, RepeatMode.OFF))
        assertEquals(1, PlaybackQueue.previousIndex(2, 3, RepeatMode.OFF))
        assertEquals(2, PlaybackQueue.previousIndex(0, 3, RepeatMode.ALL))
        assertEquals(1, PlaybackQueue.previousIndex(1, 3, RepeatMode.ONE))
        assertNull(PlaybackQueue.previousIndex(0, 0, RepeatMode.OFF))
    }

    @Test
    fun shouldAutoAdvanceReflectsNextAvailability() {
        assertTrue(PlaybackQueue.shouldAutoAdvance(0, 3, RepeatMode.OFF))
        assertFalse(PlaybackQueue.shouldAutoAdvance(2, 3, RepeatMode.OFF))
        assertTrue(PlaybackQueue.shouldAutoAdvance(2, 3, RepeatMode.ALL))
        assertTrue(PlaybackQueue.shouldAutoAdvance(2, 3, RepeatMode.ONE))
        assertFalse(PlaybackQueue.shouldAutoAdvance(0, 0, RepeatMode.ALL))
    }

    @Test
    fun manualNextTreatsSingleLoopAsListLoop() {
        assertEquals(1, PlaybackQueue.manualNextIndex(0, 3, RepeatMode.ONE))
        assertEquals(0, PlaybackQueue.manualNextIndex(2, 3, RepeatMode.ONE))
        assertEquals(0, PlaybackQueue.manualNextIndex(0, 1, RepeatMode.ONE))
        assertEquals(0, PlaybackQueue.manualNextIndex(2, 3, RepeatMode.ALL))
        assertEquals(1, PlaybackQueue.manualNextIndex(0, 3, RepeatMode.OFF))
        assertNull(PlaybackQueue.manualNextIndex(2, 3, RepeatMode.OFF))
        assertNull(PlaybackQueue.manualNextIndex(0, 0, RepeatMode.ALL))
    }

    @Test
    fun manualPreviousTreatsSingleLoopAsListLoop() {
        assertEquals(2, PlaybackQueue.manualPreviousIndex(0, 3, RepeatMode.ONE))
        assertEquals(1, PlaybackQueue.manualPreviousIndex(2, 3, RepeatMode.ONE))
        assertEquals(0, PlaybackQueue.manualPreviousIndex(1, 3, RepeatMode.OFF))
        assertEquals(0, PlaybackQueue.manualPreviousIndex(0, 3, RepeatMode.OFF))
        assertEquals(0, PlaybackQueue.manualPreviousIndex(0, 0, RepeatMode.ALL))
    }
}
