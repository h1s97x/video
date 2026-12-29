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
        // 时间重叠时以较晚开始的一条为准；它先结束后回退到仍在显示的更早字幕
        assertEquals("后", overlapping.cueAt(2_000)?.text)
        assertEquals("后", overlapping.cueAt(3_999)?.text)
        assertEquals("前", overlapping.cueAt(4_000)?.text)
        assertEquals("前", overlapping.cueAt(4_999)?.text)
        assertNull(overlapping.cueAt(5_000))
    }

    @Test
    fun overlappingEarlierCueStillEndedReturnsNull() {
        // 较晚的一条结束后，更早的一条也已经结束 → 不应回退
        val overlapping = SubtitleTrack(listOf(cue(0, 2_000, "前"), cue(1_000, 3_000, "后")))
        assertEquals("前", overlapping.cueAt(500)?.text)
        assertEquals("后", overlapping.cueAt(1_500)?.text)
        assertEquals("后", overlapping.cueAt(2_500)?.text)
        assertNull(overlapping.cueAt(3_000))
    }

    @Test
    fun tripleOverlapFallsBackToLongestActiveCue() {
        val stacked = SubtitleTrack(
            listOf(
                cue(0, 10_000, "底层"),
                cue(1_000, 3_000, "中层"),
                cue(2_000, 4_000, "顶层"),
            ),
        )
        assertEquals("底层", stacked.cueAt(500)?.text)
        assertEquals("中层", stacked.cueAt(1_500)?.text)
        assertEquals("顶层", stacked.cueAt(2_500)?.text)
        // 顶层 4 秒结束 → 中层 3 秒也已结束 → 回退到底层
        assertEquals("底层", stacked.cueAt(4_000)?.text)
        assertEquals("底层", stacked.cueAt(9_999)?.text)
        assertNull(stacked.cueAt(10_000))
        // 回退同样遵守偏移：6 秒查询扣除 2 秒偏移后是 4 秒，顶层已结束 → 回退到底层
        assertEquals("底层", stacked.cueAt(6_000, offsetMs = 2_000L)?.text)
        // 5 秒查询扣除 2 秒偏移后是 3 秒，顶层仍覆盖
        assertEquals("顶层", stacked.cueAt(5_000, offsetMs = 2_000L)?.text)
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

    @Test
    fun sameStartCuesPreferLaterEntryAndFallBackWhenItEnds() {
        val sameStart = SubtitleTrack(listOf(cue(1_000, 5_000, "长"), cue(1_000, 3_000, "短")))
        assertEquals("短", sameStart.cueAt(1_000)?.text)
        assertEquals("短", sameStart.cueAt(2_999)?.text)
        // 较短的后一条结束后回退到同起点但更长的前一条
        assertEquals("长", sameStart.cueAt(3_000)?.text)
        assertEquals("长", sameStart.cueAt(4_999)?.text)
        assertNull(sameStart.cueAt(5_000))
    }

    @Test
    fun offsetHandlesExactBoundariesOnSingleCue() {
        val single = SubtitleTrack(listOf(cue(1_000, 2_000, "only")))
        assertNull(single.cueAt(999))
        assertEquals("only", single.cueAt(1_000)?.text)
        assertEquals("only", single.cueAt(1_999)?.text)
        assertNull(single.cueAt(2_000))
        // 提前 1 秒：显示区间变为 0..1000
        assertEquals("only", single.cueAt(0, offsetMs = -1_000L)?.text)
        assertEquals("only", single.cueAt(999, offsetMs = -1_000L)?.text)
        assertNull(single.cueAt(1_000, offsetMs = -1_000L))
        // 延后 30 秒：原区间整体后移
        assertNull(single.cueAt(25_000, offsetMs = 30_000L))
        assertEquals("only", single.cueAt(31_000, offsetMs = 30_000L)?.text)
        assertEquals("only", single.cueAt(31_999, offsetMs = 30_000L)?.text)
        assertNull(single.cueAt(32_000, offsetMs = 30_000L))
    }
}
