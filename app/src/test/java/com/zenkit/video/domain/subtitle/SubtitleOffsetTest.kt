package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals

class SubtitleOffsetTest {

    @Test
    fun shiftMovesByHalfSecondAndClamps() {
        assertEquals(500L, SubtitleOffset.shift(0L, 1))
        assertEquals(-500L, SubtitleOffset.shift(0L, -1))
        assertEquals(1_500L, SubtitleOffset.shift(1_000L, 1))
        assertEquals(30_000L, SubtitleOffset.shift(29_500L, 1))
        assertEquals(30_000L, SubtitleOffset.shift(30_000L, 5))
        assertEquals(-30_000L, SubtitleOffset.shift(-29_500L, -1))
        assertEquals(-30_000L, SubtitleOffset.shift(-30_000L, -5))
        // 非法超大位移也夹紧在范围内
        assertEquals(30_000L, SubtitleOffset.shift(0L, Int.MAX_VALUE))
        assertEquals(-30_000L, SubtitleOffset.shift(0L, Int.MIN_VALUE))
        // 已越界的当前值先夹紧再步进
        assertEquals(30_000L, SubtitleOffset.shift(99_000L, 0))
        assertEquals(-30_000L, SubtitleOffset.shift(-99_000L, 0))
        assertEquals(29_500L, SubtitleOffset.shift(99_000L, -1))
        assertEquals(-29_500L, SubtitleOffset.shift(-99_000L, 1))
    }

    @Test
    fun labelsDescribeDirectionAndSeconds() {
        assertEquals("无偏移", SubtitleOffset.label(0L))
        assertEquals("字幕延后 0.5 秒", SubtitleOffset.label(500L))
        assertEquals("字幕提前 0.5 秒", SubtitleOffset.label(-500L))
        assertEquals("字幕延后 1 秒", SubtitleOffset.label(1_000L))
        assertEquals("字幕提前 30 秒", SubtitleOffset.label(-30_000L))
        assertEquals("字幕延后 30 秒", SubtitleOffset.label(999_000L))
    }

    @Test
    fun clampKeepsRange() {
        assertEquals(-30_000L, SubtitleOffset.clamp(-40_000L))
        assertEquals(0L, SubtitleOffset.clamp(0L))
        assertEquals(30_000L, SubtitleOffset.clamp(40_000L))
    }

    @Test
    fun labelFormatsHalfSecondsAndOneDecimalValues() {
        assertEquals("字幕延后 1.5 秒", SubtitleOffset.label(1_500L))
        assertEquals("字幕提前 1.5 秒", SubtitleOffset.label(-1_500L))
        assertEquals("字幕延后 12.5 秒", SubtitleOffset.label(12_500L))
        assertEquals("字幕提前 12.5 秒", SubtitleOffset.label(-12_500L))
        assertEquals("字幕延后 0.1 秒", SubtitleOffset.label(100L))
    }
}
