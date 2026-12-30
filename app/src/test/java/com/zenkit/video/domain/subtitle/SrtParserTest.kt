package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SrtParserTest {

    @Test
    fun parsesStandardCues() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            你好，世界

            2
            00:00:04,000 --> 00:00:06,000
            第一行
            第二行
        """.trimIndent()
        val cues = SrtParser.parse(srt)
        assertEquals(2, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(3_500L, cues[0].endMs)
        assertEquals(listOf("你好，世界"), cues[0].lines)
        assertEquals("第一行\n第二行", cues[1].text)
    }

    @Test
    fun supportsDotMillisAndShortTimestamp() {
        val srt = "1\n00:05.5 --> 00:07.25\n短时间\n\n2\n1:02:03,004 --> 1:02:05.5\n长视频"
        val cues = SrtParser.parse(srt)
        assertEquals(2, cues.size)
        assertEquals(5_500L, cues[0].startMs)
        assertEquals(7_250L, cues[0].endMs)
        assertEquals(3_723_004L, cues[1].startMs)
        assertEquals(3_725_500L, cues[1].endMs)
    }

    @Test
    fun stripsStyleTagsAndBraces() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\n<i>斜体</i>{\\an8}顶部 <font color=\"red\">红</font>"
        val cue = SrtParser.parse(srt).single()
        assertEquals(listOf("斜体顶部 红"), cue.lines)
    }

    @Test
    fun detectsAlignmentAndBasicStyles() {
        val srt = listOf(
            "1",
            "00:00:01,000 --> 00:00:02,000",
            "{\\an8}顶部<b>加粗</b>",
            "",
            "2",
            "00:00:03,000 --> 00:00:04,000",
            "<i>斜体</i>{\\an1}左下",
            "",
            "3",
            "00:00:05,000 --> 00:00:06,000",
            "普通",
        ).joinToString("\n")
        val cues = SrtParser.parse(srt)
        assertEquals(3, cues.size)
        assertEquals(SubtitleAlignment.TOP_CENTER, cues[0].alignment)
        assertTrue(cues[0].bold)
        assertFalse(cues[0].italic)
        assertEquals("顶部加粗", cues[0].text)
        assertEquals(SubtitleAlignment.BOTTOM_LEFT, cues[1].alignment)
        assertTrue(cues[1].italic)
        assertFalse(cues[1].bold)
        assertEquals(SubtitleAlignment.DEFAULT, cues[2].alignment)
        assertFalse(cues[2].bold || cues[2].italic)
    }

    @Test
    fun skipsInvalidBlocks() {
        val srt = listOf(
            "1",
            "not a time --> 00:00:02,000",
            "坏时间",
            "",
            "2",
            "00:00:05,000 --> 00:00:04,000",
            "结束早于开始",
            "",
            "3",
            "00:00:06,000 --> 00:00:07,000",
            "",
            "4",
            "00:00:08,000 --> 00:00:09,000",
            "<i></i>",
            "{\\an8}",
            "",
            "5",
            "00:00:10,000 --> 00:00:11,000",
            "有效",
        ).joinToString("\n")
        val cues = SrtParser.parse(srt)
        assertEquals(1, cues.size)
        assertEquals("有效", cues[0].text)
    }

    @Test
    fun handlesBomCrlfAndSortsByStart() {
        val srt = "\uFEFF1\r\n00:00:10,000 --> 00:00:12,000\r\n后出现\r\n\r\n2\r\n00:00:01,000 --> 00:00:02,000\r\n先出现\r\n"
        val cues = SrtParser.parse(srt)
        assertEquals(listOf("先出现", "后出现"), cues.map { it.text })
    }

    @Test
    fun toleratesMissingIndexLineAndExtraSpaces() {
        val srt = "  00:00:01,000  -->  00:00:02,500  \n无序号字幕"
        val cues = SrtParser.parse(srt)
        assertEquals(1, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(2_500L, cues[0].endMs)
        assertEquals("无序号字幕", cues[0].text)
    }

    @Test
    fun emptyContentYieldsNoCues() {
        assertTrue(SrtParser.parse("").isEmpty())
        assertTrue(SrtParser.parse("   \n\n  ").isEmpty())
    }

    @Test
    fun parseTimestampVariants() {
        assertEquals(3_723_004L, SrtParser.parseTimestamp("01:02:03,004"))
        assertEquals(123_500L, SrtParser.parseTimestamp("02:03,500"))
        assertEquals(3_600_000L, SrtParser.parseTimestamp("1:00:00.000"))
        assertEquals(0L, SrtParser.parseTimestamp("00:00:00,000"))
        assertNull(SrtParser.parseTimestamp(""))
        assertNull(SrtParser.parseTimestamp("abc"))
        assertNull(SrtParser.parseTimestamp("00:61:00,000"))
        assertNull(SrtParser.parseTimestamp("00:00:60,000"))
    }

    @Test
    fun parseArrowLineValidatesBothSides() {
        assertEquals(1_000L to 2_000L, SrtParser.parseArrowLine("00:00:01,000 --> 00:00:02,000 X1:10 Y1:20"))
        assertNull(SrtParser.parseArrowLine("00:00:01,000"))
        assertNull(SrtParser.parseArrowLine("00:00:01,000 --> bad"))
    }

    @Test
    fun supportsCrOnlyLineEndingsAndMissingTrailingNewline() {
        val srt = "1\r00:00:02,000 --> 00:00:03,000\r只有回车\r\r2\r00:00:04,000 --> 00:00:05,000\r第二段"
        val cues = SrtParser.parse(srt)
        assertEquals(listOf("只有回车", "第二段"), cues.map { it.text })
        assertEquals(2_000L, cues[0].startMs)
        assertEquals(5_000L, cues[1].endMs)
    }

    @Test
    fun parseTimestampPadsShortFractions() {
        assertEquals(1_500L, SrtParser.parseTimestamp("00:00:01,5"))
        assertEquals(1_250L, SrtParser.parseTimestamp("00:00:01,25"))
        assertEquals(3_600_500L, SrtParser.parseTimestamp("01:00:00,5"))
        assertEquals(0L, SrtParser.parseTimestamp("00:00:00,000"))
    }

    @Test
    fun trimsWhitespaceAroundCueText() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\n  <i>正文</i>  \n   \n"
        val cues = SrtParser.parse(srt)
        assertEquals(1, cues.size)
        assertEquals(listOf("正文"), cues[0].lines)
    }

    @Test
    fun parsesCuesSeparatedWithoutBlankLines() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\n第一句\n2\n00:00:03,000 --> 00:00:04,000\n第二句\n00:00:05,000 --> 00:00:06,000\n第三句"
        val cues = SrtParser.parse(srt)
        assertEquals(listOf("第一句", "第二句", "第三句"), cues.map { it.text })
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(2_000L, cues[0].endMs)
        assertEquals(3_000L, cues[1].startMs)
        assertEquals(4_000L, cues[1].endMs)
        assertEquals(5_000L, cues[2].startMs)
        assertEquals(6_000L, cues[2].endMs)
    }

    @Test
    fun numericTextWithoutFollowingTimestampStaysText() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\n123\n456"
        val cue = SrtParser.parse(srt).single()
        assertEquals(listOf("123", "456"), cue.lines)
    }

    @Test
    fun rejectsUnparsableOrOverflowingHours() {
        assertNull(SrtParser.parseTimestamp("99999999999999999999:00:00,000"))
        assertNull(SrtParser.parseTimestamp("9223372036854775807:00:00,000"))
        assertNull(SrtParser.parseTimestamp("${Long.MAX_VALUE / 3_600_000L + 1}:00:00,000"))
        assertEquals(99 * 3_600_000L + 59 * 60_000L + 59_000L + 999L, SrtParser.parseTimestamp("99:59:59,999"))

        val srt = "1\n99999999999999999999:00:00,000 --> 99999999999999999999:00:01,000\n坏时间\n\n2\n00:00:01,000 --> 00:00:02,000\n有效"
        val cues = SrtParser.parse(srt)
        assertEquals(1, cues.size)
        assertEquals("有效", cues[0].text)
    }
}
