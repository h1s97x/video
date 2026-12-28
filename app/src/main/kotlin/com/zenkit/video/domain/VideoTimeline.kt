package com.zenkit.video.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 时间线上的一个日期分组。 */
data class DateSection(
    val epochDay: Long,
    val title: String,
    val items: List<VideoItem>,
)

/** 把视频列表按本地日历日分组：组内与组间均按时间倒序，今天 / 昨天用相对文案。 */
object VideoTimeline {
    fun group(
        items: List<VideoItem>,
        zone: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): List<DateSection> {
        if (items.isEmpty()) return emptyList()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val grouped = LinkedHashMap<Long, MutableList<VideoItem>>()
        for (item in sortNewestFirst(items)) {
            val date = Instant.ofEpochSecond(item.dateAddedSec).atZone(zone).toLocalDate()
            grouped.getOrPut(date.toEpochDay()) { ArrayList() }.add(item)
        }
        return grouped.map { (epochDay, list) ->
            DateSection(
                epochDay = epochDay,
                title = dayTitle(LocalDate.ofEpochDay(epochDay), today),
                items = list,
            )
        }
    }

    fun sortNewestFirst(items: List<VideoItem>): List<VideoItem> =
        items.sortedWith(compareByDescending<VideoItem> { it.dateAddedSec }.thenByDescending { it.id })

    fun dayTitle(date: LocalDate, today: LocalDate): String {
        val diffDays = today.toEpochDay() - date.toEpochDay()
        return when {
            diffDays == 0L -> "今天"
            diffDays == 1L -> "昨天"
            date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日 ${weekday(date.dayOfWeek)}"
            else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${weekday(date.dayOfWeek)}"
        }
    }

    fun weekday(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
}
