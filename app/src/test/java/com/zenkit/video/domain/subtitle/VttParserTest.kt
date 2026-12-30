package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VttParserTest {

    @Test
    fun parsesStandardVttCues() {
        val vtt = """
            WEBVTT

            1
            00:00:01.000 --> 00:00:03.500 align:start position:10%
            你好，世界

            intro-cue
            00:00:04.250 --> 00:00:06.000
            第一行
            第二行
        """.trimIndent()
        val cues = VttParser.parse(vtt)
        assertEquals(2, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(3_500L, cues[0].endMs)
        assertEquals(listOf("你好，世界"), cues[0].lines)
        assertEquals(4_250L, cues[1].startMs)
        assertEquals(6_000L, cues[1].endMs)
        assertEquals("第一行\n第二行", cues[1].text)
    }

    @Test
    fun skipsNoteStyleAndRegionBlocks() {
        val vtt = """
            WEBVTT - 测试

            NOTE 这是一条注释
            00:00:00.000 --> 00:00:10.000
            不应出现

            STYLE
            ::cue { color: yellow; }

            REGION
            id:fred

            00:00:01.000 --> 00:00:02.000
            正文
        """.trimIndent()
        val cues = VttParser.parse(vtt)
        assertEquals(1, cues.size)
        assertEquals(listOf("正文"), cues[0].lines)
    }

    @Test
    fun stripsInlineTagsAndDecodesEntities() {
        val vtt = "WEBVTT\n\n00:01.000 --> 00:02.000\n<v 小明><c.yellow>你好</c> &amp; <00:00:01.500><b>世界</b> &lt;3&nbsp;!&gt;"
        val cues = VttParser.parse(vtt)
        assertEquals(1, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(2_000L, cues[0].endMs)
        assertEquals("你好 & 世界 <3 !>", cues[0].text)
        assertEquals(true, cues[0].bold)
        assertEquals(false, cues[0].italic)
    }

    @Test
    fun detectsBoldAndItalicTagsAsCueStyle() {
        val vtt = """
            WEBVTT

            00:00:01.000 --> 00:00:02.000
            <b>加粗</b>

            00:00:03.000 --> 00:00:04.000
            <i>斜体</i>

            00:00:05.000 --> 00:00:06.000
            普通
        """.trimIndent()
        val cues = VttParser.parse(vtt)
        assertEquals(3, cues.size)
        assertEquals(true, cues[0].bold)
        assertEquals(false, cues[0].italic)
        assertEquals(false, cues[1].bold)
        assertEquals(true, cues[1].italic)
        assertEquals(false, cues[2].bold || cues[2].italic)
    }

    @Test
    fun supportsBomCrlfCommaMillisAndTimestampsWithoutHours() {
        val vtt = "\uFEFFWEBVTT\r\n\r\n00:05,500 --> 00:07,000\r\nA\r\n\r\n01:02:03.004 --> 01:02:04.5\r\nB\r\n"
        val cues = VttParser.parse(vtt)
        assertEquals(2, cues.size)
        assertEquals(5_500L, cues[0].startMs)
        assertEquals(7_000L, cues[0].endMs)
        assertEquals(3_723_004L, cues[1].startMs)
        assertEquals(3_724_500L, cues[1].endMs)
    }

    @Test
    fun skipsInvalidCuesAndSortsByStart() {
        val vtt = """
            WEBVTT

            00:00:05.000 --> 00:00:06.000
            后

            00:00:04.000 --> 00:00:03.000
            倒挂

            00:00:01.000 --> 00:00:02.000

            00:00:00.500 --> 00:00:00.900
            前
        """.trimIndent()
        val cues = VttParser.parse(vtt)
        assertEquals(listOf("前", "后"), cues.map { it.text })
    }

    @Test
    fun ignoresNonVttContent() {
        assertTrue(VttParser.parse("1\n00:00:01,000 --> 00:00:02,000\nSRT 内容").isNotEmpty())
        assertTrue(VttParser.parse("只是一段普通文字").isEmpty())
    }

    @Test
    fun headerToleratesLeadingBlankLinesAndAdjacentCue() {
        val vtt = "\n\n  WEBVTT\n00:00:01.000 --> 00:00:02.000\n紧跟头部的字幕"
        val cues = VttParser.parse(vtt)
        assertEquals(1, cues.size)
        assertEquals(listOf("紧跟头部的字幕"), cues[0].lines)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(2_000L, cues[0].endMs)
    }

    @Test
    fun stripsDirectionalMarksAndHandlesCrOnlyLineEndings() {
        val vtt = "WEBVTT\r\r00:00:01.000 --> 00:00:02.000\r&lrm;你好&rlm;\r"
        val cues = VttParser.parse(vtt)
        assertEquals(1, cues.size)
        assertEquals("你好", cues[0].text)
    }

    @Test
    fun cueTextWithoutBlankLineBeforeNextCueIdentifierStaysSeparate() {
        val vtt = "WEBVTT\n\ncue-1\n00:00:01.000 --> 00:00:02.000\n第一条\n\ncue-2\n00:00:03.000 --> 00:00:04.000\n第二条\n\n"
        val cues = VttParser.parse(vtt)
        assertEquals(listOf("第一条", "第二条"), cues.map { it.text })
        assertEquals(listOf(1_000L, 3_000L), cues.map { it.startMs })
    }
}
