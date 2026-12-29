package com.zenkit.video.domain

import com.zenkit.video.sampleVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoSortTest {

    private val videos = listOf(
        sampleVideo(1, title = "Beta", dateAddedSec = 100, sizeBytes = 300, durationMs = 20_000),
        sampleVideo(2, title = "alpha", dateAddedSec = 300, sizeBytes = 100, durationMs = 50_000),
        sampleVideo(3, title = "Gamma", dateAddedSec = 200, sizeBytes = 200, durationMs = 10_000),
    )

    @Test
    fun newestAndOldestUseDateAddedWithIdTieBreak() {
        assertEquals(listOf(2L, 3L, 1L), VideoSorter.sort(videos, VideoSort.NEWEST).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), VideoSorter.sort(videos, VideoSort.OLDEST).map { it.id })
        val sameTime = listOf(sampleVideo(10, dateAddedSec = 5), sampleVideo(11, dateAddedSec = 5))
        assertEquals(listOf(11L, 10L), VideoSorter.sort(sameTime, VideoSort.NEWEST).map { it.id })
        assertEquals(listOf(10L, 11L), VideoSorter.sort(sameTime, VideoSort.OLDEST).map { it.id })
    }

    @Test
    fun nameSortIsCaseInsensitive() {
        assertEquals(listOf(2L, 1L, 3L), VideoSorter.sort(videos, VideoSort.NAME).map { it.id })
        val chinese = listOf(
            sampleVideo(1, title = "乙"),
            sampleVideo(2, title = "甲"),
            sampleVideo(3, title = "丙"),
        )
        assertEquals(listOf(3L, 1L, 2L), VideoSorter.sort(chinese, VideoSort.NAME).map { it.id })
    }

    @Test
    fun largestAndLongestSortDescending() {
        assertEquals(listOf(1L, 3L, 2L), VideoSorter.sort(videos, VideoSort.LARGEST).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), VideoSorter.sort(videos, VideoSort.LONGEST).map { it.id })
    }

    @Test
    fun tiesFallBackToNewest() {
        val tied = listOf(
            sampleVideo(1, dateAddedSec = 10, sizeBytes = 50, durationMs = 50),
            sampleVideo(2, dateAddedSec = 20, sizeBytes = 50, durationMs = 50),
            sampleVideo(3, dateAddedSec = 30, sizeBytes = 50, durationMs = 50),
        )
        assertEquals(listOf(3L, 2L, 1L), VideoSorter.sort(tied, VideoSort.LARGEST).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), VideoSorter.sort(tied, VideoSort.LONGEST).map { it.id })
    }

    @Test
    fun storedValuesAndLabels() {
        assertEquals(listOf("最新", "最旧", "名称", "最大", "最长"), VideoSort.entries.map { it.label })
        assertTrue(VideoSort.DEFAULT.isTimeline)
        assertFalse(VideoSort.NAME.isTimeline)
        assertEquals(VideoSort.NEWEST, VideoSort.fromStored(0))
        assertEquals(VideoSort.LONGEST, VideoSort.fromStored(4))
        assertEquals(VideoSort.DEFAULT, VideoSort.fromStored(-1))
        assertEquals(VideoSort.DEFAULT, VideoSort.fromStored(99))
    }

    @Test
    fun emptyAndSingleListsSortSafely() {
        VideoSort.entries.forEach { sort ->
            assertTrue(VideoSorter.sort(emptyList(), sort).isEmpty())
            val one = listOf(sampleVideo(1))
            assertEquals(one, VideoSorter.sort(one, sort))
        }
    }

    @Test
    fun nameTiesBreakByNewestThenId() {
        val same = listOf(
            sampleVideo(1, title = "Same", dateAddedSec = 10),
            sampleVideo(2, title = "same", dateAddedSec = 30),
            sampleVideo(3, title = "SAME", dateAddedSec = 20),
            sampleVideo(4, title = "same", dateAddedSec = 30),
        )
        assertEquals(listOf(4L, 2L, 3L, 1L), VideoSorter.sort(same, VideoSort.NAME).map { it.id })
    }

    @Test
    fun sizeAndDurationIdTieBreakWhenTimeEqual() {
        val tied = listOf(
            sampleVideo(1, dateAddedSec = 10, sizeBytes = 50, durationMs = 50),
            sampleVideo(2, dateAddedSec = 10, sizeBytes = 50, durationMs = 50),
        )
        assertEquals(listOf(2L, 1L), VideoSorter.sort(tied, VideoSort.LARGEST).map { it.id })
        assertEquals(listOf(2L, 1L), VideoSorter.sort(tied, VideoSort.LONGEST).map { it.id })
    }

    @Test
    fun onlyNewestUsesTimelineAndAllStoredOrdinalsRestore() {
        VideoSort.entries.forEachIndexed { index, sort ->
            assertEquals(sort, VideoSort.fromStored(index))
            assertEquals(sort == VideoSort.NEWEST, sort.isTimeline)
        }
    }
}
