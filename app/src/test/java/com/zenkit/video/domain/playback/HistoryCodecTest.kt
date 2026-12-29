package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HistoryCodecTest {

    private fun entry(
        id: Long,
        positionMs: Long = 30_000L,
        durationMs: Long = 120_000L,
        playedAtMs: Long = 1_700_000_000_000L,
        title: String = "视频$id",
    ) = HistoryEntry(id, title, positionMs, durationMs, playedAtMs)

    @Test
    fun roundTripPreservesEntries() {
        val entries = listOf(
            entry(1, positionMs = 65_000L, playedAtMs = 1_700_000_300_000L, title = "周末旅行.mp4"),
            entry(2, positionMs = 120_000L, durationMs = 120_000L, playedAtMs = 1_700_000_100_000L),
            entry(3, positionMs = 0L, playedAtMs = 1_700_000_000_000L, title = "Trailer"),
        )
        val decoded = HistoryCodec.decode(HistoryCodec.encode(entries))
        assertEquals(entries, decoded)
    }

    @Test
    fun encodeEmptyIsHeaderOnlyAndDecodesToEmpty() {
        val text = HistoryCodec.encode(emptyList())
        assertEquals(HistoryCodec.VERSION_HEADER, text)
        assertEquals(emptyList(), HistoryCodec.decode(text))
    }

    @Test
    fun decodeRejectsNullBlankAndWrongHeader() {
        assertEquals(emptyList(), HistoryCodec.decode(null))
        assertEquals(emptyList(), HistoryCodec.decode(""))
        assertEquals(emptyList(), HistoryCodec.decode("   "))
        assertEquals(emptyList(), HistoryCodec.decode("video-history-v2\n1|1|1|1|x"))
        assertEquals(emptyList(), HistoryCodec.decode("1|30000|120000|1700000000000|视频"))
    }

    @Test
    fun decodeSkipsCorruptLinesAndKeepsValidOnes() {
        val text = listOf(
            HistoryCodec.VERSION_HEADER,
            "1|30000|120000|1700000000000|好视频",
            "bad-line",
            "2|not-a-number|120000|1700000000000|坏行",
            "0|30000|120000|1700000000000|非法 id",
            "",
            "3|60000|120000|1700000001000|另一个",
        ).joinToString("\n")
        val decoded = HistoryCodec.decode(text)
        assertEquals(listOf(1L, 3L), decoded.map { it.videoId })
        assertEquals("好视频", decoded[0].title)
        assertEquals(60_000L, decoded[1].positionMs)
    }

    @Test
    fun decodeDropsDuplicateIdsKeepingFirst() {
        val text = listOf(
            HistoryCodec.VERSION_HEADER,
            "1|10000|120000|1700000000000|第一次",
            "1|20000|120000|1700000001000|第二次",
            "2|30000|120000|1700000002000|另一个",
        ).joinToString("\n")
        val decoded = HistoryCodec.decode(text)
        assertEquals(2, decoded.size)
        assertEquals("第一次", decoded[0].title)
        assertEquals(10_000L, decoded[0].positionMs)
    }

    @Test
    fun decodeCapsAtMaxEntries() {
        val lines = buildList {
            add(HistoryCodec.VERSION_HEADER)
            for (id in 1..(PlaybackHistory.MAX_ENTRIES + 5)) {
                add("$id|10000|120000|${1_700_000_000_000L + id}|t$id")
            }
        }
        assertEquals(PlaybackHistory.MAX_ENTRIES, HistoryCodec.decode(lines.joinToString("\n")).size)
    }

    @Test
    fun titleSpecialCharactersRoundTrip() {
        val title = "a|b\\c\nd\re 普通标题"
        val decoded = HistoryCodec.decode(HistoryCodec.encode(listOf(entry(7, title = title))))
        assertEquals(1, decoded.size)
        assertEquals(title, decoded[0].title)
    }

    @Test
    fun encodeSkipsInvalidIdAndCoercesNegativeValues() {
        val encoded = HistoryCodec.encode(
            listOf(
                entry(0),
                entry(5, positionMs = -100L, durationMs = -200L, playedAtMs = -300L),
            ),
        )
        val decoded = HistoryCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(HistoryEntry(5, "视频5", 0L, 0L, 0L), decoded[0])
        assertTrue(encoded.contains("5|0|0|0|"))
    }

    @Test
    fun decodeToleratesCrlfLineEndings() {
        val text = HistoryCodec.VERSION_HEADER + "\r\n1|10000|120000|1700000000000|标题\r\n"
        val decoded = HistoryCodec.decode(text)
        assertEquals(1, decoded.size)
        assertEquals("标题", decoded[0].title)
    }

    @Test
    fun decodeTrimsHeaderAndCoercesNegativeNumbers() {
        val text = "  ${HistoryCodec.VERSION_HEADER}  \n1|-5|-10|-20|标题\n"
        val decoded = HistoryCodec.decode(text)
        assertEquals(listOf(HistoryEntry(1, "标题", 0L, 0L, 0L)), decoded)
    }

    @Test
    fun decodeSkipsLinesWithNonNumericFields() {
        val text = listOf(
            HistoryCodec.VERSION_HEADER,
            "1|abc|1|1|坏位置",
            "1|1|abc|1|坏时长",
            "1|1|1|abc|坏时间",
            "1|1|1|1|正常",
        ).joinToString("\n")
        val decoded = HistoryCodec.decode(text)
        assertEquals(listOf(HistoryEntry(1, "正常", 1L, 1L, 1L)), decoded)
    }

    @Test
    fun decodeJoinsExtraFieldsAndHandlesEscapes() {
        val text = listOf(
            HistoryCodec.VERSION_HEADER,
            "1|10|20|30|a|b",
            "2|10|20|30|line\\nnext",
            "3|10|20|30|unknown\\q and trail\\",
            "4|10|20|30|literal\\\\p",
            "5|10|20|30|",
        ).joinToString("\n")
        val decoded = HistoryCodec.decode(text)
        assertEquals(listOf("a|b", "line\nnext", "unknown\\q and trail\\", "literal\\p", ""), decoded.map { it.title })
    }

    @Test
    fun roundTripKeepsEmptyTitle() {
        val entry = entry(9, title = "")
        val decoded = HistoryCodec.decode(HistoryCodec.encode(listOf(entry)))
        assertEquals(listOf(entry), decoded)
    }
}
