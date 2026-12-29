package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtitleTrackTest {

    private fun cue(start: Long, end: Long, text: String = "t") = SubtitleCue(start, end, listOf(text))

    private val track = SubtitleTrack(
        listOf(
            cue(1_000, 3_000, "a"),
            cue(4_000, 6_000, "b"),
            cue(6_000, 8_000, "c"),
            cue(10_000, 12_000, "d"),
        ),
    )

    @Test
    fun emptyTrackHasNoCues() {
        assertTrue(SubtitleTrack.EMPTY.isEmpty)
        assertEquals(0, SubtitleTrack.EMPTY.size)
        assertNull(SubtitleTrack.EMPTY.cueAt(1_000))
    }

    @Test
    fun returnsActiveCueAtBoundaries() {
        assertNull(track.cueAt(0))
        assertNull(track.cueAt(999))
        assertEquals("a", track.cueAt(1_000)?.text)
        assertEquals("a", track.cueAt(2_999)?.text)
        // 区间左闭右开：endMs 时刻已结束
        assertNull(track.cueAt(3_000))
        assertNull(track.cueAt(3_999))
        assertEquals("b", track.cueAt(4_000)?.text)
        assertEquals("c", track.cueAt(6_000)?.text)
        assertNull(track.cueAt(8_000))
        assertNull(track.cueAt(9_999))
        assertEquals("d", track.cueAt(10_000)?.text)
        assertEquals("d", track.cueAt(11_999)?.text)
        assertNull(track.cueAt(12_000))
        assertNull(track.cueAt(99_000))
        assertNull(track.cueAt(-5))
    }

    @Test
    fun overlapsPickLatestStartedCue() {
        val overlapping = SubtitleTrack(listOf(cue(0, 5_000, "前"), cue(2_000, 4_000, "后")))
        assertEquals("前", overlapping.cueAt(1_000)?.text)
        // 时间重叠时以较晚开始的一条为准，其结束后不再回退到更早的字幕
        assertEquals("后", overlapping.cueAt(2_000)?.text)
        assertEquals("后", overlapping.cueAt(3_999)?.text)
        assertNull(overlapping.cueAt(4_000))
    }

    @Test
    fun binarySearchWorksOnLargeTrack() {
        val cues = (0 until 500).map { cue(it * 1_000L, it * 1_000L + 800L, "c$it") }
        val big = SubtitleTrack(cues)
        assertFalse(big.isEmpty)
        assertEquals(500, big.size)
        assertEquals("c0", big.cueAt(0)?.text)
        assertEquals("c250", big.cueAt(250_500)?.text)
        assertNull(big.cueAt(250_900))
        assertEquals("c499", big.cueAt(499_700)?.text)
        assertNull(big.cueAt(500_000))
    }

    @Test
    fun positiveOffsetDelaysAndNegativeOffsetAdvances() {
        // 字幕延后 1 秒：原 1–3 秒的字幕在 2–4 秒显示
        assertNull(track.cueAt(1_000, offsetMs = 1_000L))
        assertEquals("a", track.cueAt(2_000, offsetMs = 1_000L)?.text)
        assertEquals("a", track.cueAt(3_999, offsetMs = 1_000L)?.text)
        assertNull(track.cueAt(4_000, offsetMs = 1_000L))
        // 字幕提前 1 秒：原 4–6 秒的字幕在 3–5 秒显示；5 秒处已切到原 6–8 秒的下一条
        assertEquals("b", track.cueAt(3_000, offsetMs = -1_000L)?.text)
        assertEquals("b", track.cueAt(4_999, offsetMs = -1_000L)?.text)
        assertEquals("c", track.cueAt(5_000, offsetMs = -1_000L)?.text)
        assertNull(track.cueAt(7_000, offsetMs = -1_000L))
        // 提前后调整时间为负的位置没有字幕
        assertNull(track.cueAt(0, offsetMs = 1_000L))
        assertNull(track.cueAt(900, offsetMs = -20_000L))
    }
}
