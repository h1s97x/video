package com.zenkit.video.domain

import com.zenkit.video.sampleVideo
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoTimelineTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = LocalDate.of(2026, 12, 28).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun epochSec(date: LocalDate, hour: Int = 10): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().epochSecond

    @Test
    fun dayTitleUsesRelativeAndAbsoluteLabels() {
        val today = LocalDate.of(2026, 12, 28) // 周一
        assertEquals("今天", VideoTimeline.dayTitle(today, today))
        assertEquals("昨天", VideoTimeline.dayTitle(today.minusDays(1), today))
        assertEquals("12月20日 周日", VideoTimeline.dayTitle(LocalDate.of(2026, 12, 20), today))
        assertEquals("2025年12月28日 周日", VideoTimeline.dayTitle(LocalDate.of(2025, 12, 28), today))
    }

    @Test
    fun weekdayMapsAllDays() {
        assertEquals("周一", VideoTimeline.weekday(java.time.DayOfWeek.MONDAY))
        assertEquals("周二", VideoTimeline.weekday(java.time.DayOfWeek.TUESDAY))
        assertEquals("周三", VideoTimeline.weekday(java.time.DayOfWeek.WEDNESDAY))
        assertEquals("周四", VideoTimeline.weekday(java.time.DayOfWeek.THURSDAY))
        assertEquals("周五", VideoTimeline.weekday(java.time.DayOfWeek.FRIDAY))
        assertEquals("周六", VideoTimeline.weekday(java.time.DayOfWeek.SATURDAY))
        assertEquals("周日", VideoTimeline.weekday(java.time.DayOfWeek.SUNDAY))
    }

    @Test
    fun groupsByLocalDayNewestFirst() {
        val todayA = sampleVideo(1, dateAddedSec = epochSec(LocalDate.of(2026, 12, 28), 9))
        val todayB = sampleVideo(2, dateAddedSec = epochSec(LocalDate.of(2026, 12, 28), 11))
        val yesterday = sampleVideo(3, dateAddedSec = epochSec(LocalDate.of(2026, 12, 27), 23))
        val older = sampleVideo(4, dateAddedSec = epochSec(LocalDate.of(2026, 12, 20), 8))

        val sections = VideoTimeline.group(listOf(todayA, older, yesterday, todayB), zone, now)

        assertEquals(listOf("今天", "昨天", "12月20日 周日"), sections.map { it.title })
        assertEquals(listOf(2L, 1L), sections[0].items.map { it.id })
        assertEquals(listOf(3L), sections[1].items.map { it.id })
        assertEquals(listOf(4L), sections[2].items.map { it.id })
        assertEquals(listOf(2L, 1L, 3L, 4L), VideoTimeline.sortNewestFirst(listOf(todayA, older, yesterday, todayB)).map { it.id })
    }

    @Test
    fun emptyInputProducesNoSections() {
        assertTrue(VideoTimeline.group(emptyList(), zone, now).isEmpty())
    }
}
