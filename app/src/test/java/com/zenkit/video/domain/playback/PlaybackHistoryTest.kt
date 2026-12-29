package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackHistoryTest {

    private fun entry(id: Long, positionMs: Long = 30_000L, durationMs: Long = 120_000L, playedAtMs: Long = 1_000L) =
        HistoryEntry(id, "视频$id", positionMs, durationMs, playedAtMs)

    @Test
    fun recordPutsNewestFirstAndDeduplicatesSameId() {
        var list = emptyList<HistoryEntry>()
        list = PlaybackHistory.record(list, entry(1, positionMs = 10_000L, playedAtMs = 100L))
        list = PlaybackHistory.record(list, entry(2, positionMs = 20_000L, playedAtMs = 200L))
        list = PlaybackHistory.record(list, entry(1, positionMs = 50_000L, playedAtMs = 300L))
        assertEquals(listOf(1L, 2L), list.map { it.videoId })
        assertEquals(50_000L, list[0].positionMs)
        assertEquals(300L, list[0].playedAtMs)
    }

    @Test
    fun recordCapsAtMaxEntries() {
        var list = emptyList<HistoryEntry>()
        for (id in 1..(PlaybackHistory.MAX_ENTRIES + 10)) {
            list = PlaybackHistory.record(list, entry(id.toLong()))
        }
        assertEquals(PlaybackHistory.MAX_ENTRIES, list.size)
        assertEquals(PlaybackHistory.MAX_ENTRIES.toLong() + 10, list.first().videoId)
        assertTrue(list.none { it.videoId == 1L })
    }

    @Test
    fun recordIgnoresInvalidVideoId() {
        val original = listOf(entry(1))
        assertEquals(original, PlaybackHistory.record(original, entry(0)))
        assertEquals(original, PlaybackHistory.record(original, entry(-5)))
    }

    @Test
    fun removeAndFindWork() {
        val list = listOf(entry(1), entry(2), entry(3))
        assertEquals(listOf(1L, 3L), PlaybackHistory.remove(list, 2L).map { it.videoId })
        assertEquals(2L, PlaybackHistory.find(list, 2L)?.videoId)
        assertNull(PlaybackHistory.find(list, 99L))
    }

    @Test
    fun sortRecentOrdersByPlayedAtThenId() {
        val list = listOf(
            entry(1, playedAtMs = 100L),
            entry(2, playedAtMs = 300L),
            entry(3, playedAtMs = 200L),
            entry(4, playedAtMs = 300L),
        )
        val sorted = PlaybackHistory.sortRecent(list)
        assertEquals(listOf(4L, 2L, 3L, 1L), sorted.map { it.videoId })
    }

    @Test
    fun derivedPropertiesDelegateToResumePolicy() {
        val half = entry(1, positionMs = 60_000L, durationMs = 120_000L)
        assertEquals(0.5f, half.fraction)
        assertEquals(50, half.percent)
        assertFalse(half.finished)
        assertTrue(half.hasResumeProgress)

        val finished = entry(2, positionMs = 118_000L, durationMs = 120_000L)
        assertTrue(finished.finished)
        assertFalse(finished.hasResumeProgress)

        val tooEarly = entry(3, positionMs = 1_000L, durationMs = 120_000L)
        assertFalse(tooEarly.hasResumeProgress)
        assertEquals(1, tooEarly.percent)
    }

    @Test
    fun recordWithOnlyExistingEntryDoesNotGrowList() {
        val original = listOf(entry(1, playedAtMs = 100L), entry(2, playedAtMs = 200L))
        val updated = PlaybackHistory.record(original, entry(1, positionMs = 90_000L, playedAtMs = 300L))
        assertEquals(listOf(1L, 2L), updated.map { it.videoId })
        assertEquals(90_000L, updated[0].positionMs)
        assertEquals(300L, updated[0].playedAtMs)
    }

    @Test
    fun removeUnknownAndFindDuplicateReturnExpected() {
        val list = listOf(entry(1), entry(2))
        assertEquals(list, PlaybackHistory.remove(list, 99L))
        assertTrue(PlaybackHistory.remove(emptyList(), 1L).isEmpty())
        val duplicates = listOf(entry(1, positionMs = 10_000L), entry(1, positionMs = 20_000L))
        assertEquals(10_000L, PlaybackHistory.find(duplicates, 1L)?.positionMs)
    }

    @Test
    fun sortRecentHandlesEmptyAndSingleEntry() {
        assertTrue(PlaybackHistory.sortRecent(emptyList()).isEmpty())
        val single = listOf(entry(1))
        assertEquals(single, PlaybackHistory.sortRecent(single))
    }

    @Test
    fun recordCapsAtMaxEntriesUsingListOfThirty() {
        val full = (PlaybackHistory.MAX_ENTRIES downTo 1).map { entry(it.toLong(), playedAtMs = it.toLong()) }
        val updated = PlaybackHistory.record(full, entry(999, playedAtMs = 9_999L))
        assertEquals(PlaybackHistory.MAX_ENTRIES, updated.size)
        assertEquals(999L, updated.first().videoId)
        assertTrue(updated.none { it.videoId == 1L })
    }
}
