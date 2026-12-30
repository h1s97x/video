package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssParserTest {

    @Test
    fun parsesDialoguesWithStandardColumns() {
        val ass = """
            [Script Info]
            Title: 测试
            ScriptType: v4.00+

            [V4+ Styles]
            Format: Name, Fontname, Fontsize
            Style: Default,Arial,20

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,你好，世界
            Comment: 0,0:00:02.00,0:00:02.50,Default,,0,0,0,,注释不显示
            Dialogue: 0,0:00:04.25,0:00:06.00,Default,,0,0,0,,第一行\N第二行
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(2, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(3_500L, cues[0].endMs)
        assertEquals("你好，世界", cues[0].text)
        assertEquals(4_250L, cues[1].startMs)
        assertEquals(6_000L, cues[1].endMs)
        assertEquals("第一行\n第二行", cues[1].text)
    }

    @Test
    fun stripsOverrideBlocksAndNormalizesEscapes() {
        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,{\pos(320,240)\fad(200,200)}前面{\i1}斜体{\i0}后面
            Dialogue: 0,0:00:03.00,0:00:04.00,Default,,0,0,0,,上半句\n下半句\h尾
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(2, cues.size)
        assertEquals("前面斜体后面", cues[0].text)
        assertEquals("上半句\n下半句 尾", cues[1].text)
    }

    @Test
    fun respectsCustomFormatOrderAndTextCommas() {
        val ass = """
            [Events]
            Format: Start, End, Style, Text
            Dialogue: 0:00:01.50,0:00:04.00,Default,你好, 世界, 再见
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(1, cues.size)
        assertEquals(1_500L, cues[0].startMs)
        assertEquals(4_000L, cues[0].endMs)
        assertEquals("你好, 世界, 再见", cues[0].text)
    }

    @Test
    fun supportsSsaScriptAndMillisecondTimestamps() {
        val ssa = """
            [Events]
            Format: Marked, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: Marked=0,0:00:01.123,0:00:02.456,Default,NTP,0000,0000,0000,,SSA 文本
        """.trimIndent()
        val cues = AssParser.parse(ssa)
        assertEquals(1, cues.size)
        assertEquals(1_123L, cues[0].startMs)
        assertEquals(2_456L, cues[0].endMs)
        assertEquals("SSA 文本", cues[0].text)
    }

    @Test
    fun ignoresDialoguesOutsideEventsSection() {
        val ass = """
            [Script Info]
            Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,段外不解析

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:05.00,0:00:06.00,Default,,0,0,0,,段内
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(listOf("段内"), cues.map { it.text })
    }

    @Test
    fun skipsInvalidDialoguesAndSortsByStart() {
        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:05.00,0:00:06.00,Default,,0,0,0,,后
            Dialogue: 0,0:00:04.00,0:00:03.00,Default,,0,0,0,,时间倒挂
            Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,{\pos(1,2)}
            Dialogue: 坏时间,0:00:02.00,Default,,0,0,0,,坏行
            Dialogue: 0,0:00:00.50,0:00:00.90,Default,,0,0,0,,前
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(listOf("前", "后"), cues.map { it.text })
    }

    @Test
    fun parseTimestampHandlesCentiseconds() {
        assertEquals(3_723_004L, AssParser.parseTimestamp("1:02:03.004"))
        assertEquals(1_200L, AssParser.parseTimestamp("0:00:01.20"))
        assertNull(AssParser.parseTimestamp("abc"))
        assertTrue(AssParser.parse("没有任何事件").isEmpty())
    }

    @Test
    fun lowercaseEventsSectionWithoutFormatUsesDefaultColumns() {
        val ass = "[events]\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,默认十列"
        val cues = AssParser.parse(ass)
        assertEquals(1, cues.size)
        assertEquals("默认十列", cues[0].text)
        assertEquals(1_000L, cues[0].startMs)
    }

    @Test
    fun invalidFormatLineFallsBackToDefaultColumns() {
        val ass = listOf(
            "[Events]",
            "Format: Layer, Start, End",
            "Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,仍按默认列解析",
        ).joinToString("\n")
        assertEquals(listOf("仍按默认列解析"), AssParser.parse(ass).map { it.text })
    }

    @Test
    fun stopsReadingEventsAfterNextSectionStarts() {
        val ass = listOf(
            "[Events]",
            "Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text",
            "Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,段内",
            "[V4+ Styles]",
            "Dialogue: 0,0:00:03.00,0:00:04.00,Default,,0,0,0,,段外忽略",
        ).joinToString("\n")
        assertEquals(listOf("段内"), AssParser.parse(ass).map { it.text })
    }

    @Test
    fun stripsHtmlTagsAndHandlesBomCrOnlyInput() {
        val ass = "\uFEFF[Events]\rFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\r" +
            "Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,{\\an8}第一行<font color=\"red\">红</font>\\N第二行"
        val cue = AssParser.parse(ass).single()
        assertEquals("第一行红\n第二行", cue.text)
        assertEquals(SubtitleAlignment.TOP_CENTER, cue.alignment)
    }

    @Test
    fun inheritsBasicStylesFromV4PlusStyleTable() {
        val ass = """
            [Script Info]
            ScriptType: v4.00+

            [V4+ Styles]
            Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
            Style: Default,Arial,20,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,-1,0,0,0,100,100,0,0,1,2,2,2,10,10,10,1
            Style: TopNote,Arial,18,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,0,-1,0,0,100,100,0,0,1,2,0,8,10,10,10,1

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,默认样式
            Dialogue: 0,0:00:03.00,0:00:04.00,TopNote,,0,0,0,,顶部斜体
            Dialogue: 0,0:00:05.00,0:00:06.00,Missing,,0,0,0,,未知样式
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(3, cues.size)
        assertEquals(SubtitleAlignment.BOTTOM_CENTER, cues[0].alignment)
        assertTrue(cues[0].bold)
        assertFalse(cues[0].italic)
        assertEquals("默认样式", cues[0].text)
        assertEquals(SubtitleAlignment.TOP_CENTER, cues[1].alignment)
        assertFalse(cues[1].bold)
        assertTrue(cues[1].italic)
        assertEquals(SubtitleAlignment.DEFAULT, cues[2].alignment)
        assertFalse(cues[2].bold || cues[2].italic)
        assertEquals("未知样式", cues[2].text)
    }

    @Test
    fun mapsLegacySsaStyleAlignment() {
        val ssa = """
            [V4 Styles]
            Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, TertiaryColour, BackColour, Bold, Italic, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, AlphaLevel, Encoding
            Style: Default,Arial,20,16777215,0,0,0,0,0,1,2,2,6,10,10,10,0,1

            [Events]
            Format: Marked, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: Marked=0,0:00:01.00,0:00:02.00,Default,NTP,0000,0000,0000,,旧版顶部
        """.trimIndent()
        val cue = AssParser.parse(ssa).single()
        assertEquals(SubtitleAlignment.TOP_CENTER, cue.alignment)
        assertFalse(cue.bold || cue.italic)
    }

    @Test
    fun appliesInlineOverrideTagsWithLastOneWinning() {
        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,{\an8\b1\i1}上中加粗斜体
            Dialogue: 0,0:00:03.00,0:00:04.00,Default,,0,0,0,,{\an8}顶部{\an(2)\i0}回到底部
            Dialogue: 0,0:00:05.00,0:00:06.00,Default,,0,0,0,,{\bord2\blur1\be1\fs40\pos(1,2)\an(7)}只认对齐标签
            Dialogue: 0,0:00:07.00,0:00:08.00,Default,,0,0,0,,{\b700}粗体权重
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(4, cues.size)
        assertEquals(SubtitleAlignment.TOP_CENTER, cues[0].alignment)
        assertTrue(cues[0].bold)
        assertTrue(cues[0].italic)
        assertEquals("上中加粗斜体", cues[0].text)
        assertEquals(SubtitleAlignment.BOTTOM_CENTER, cues[1].alignment)
        assertFalse(cues[1].italic)
        assertEquals(SubtitleAlignment.TOP_LEFT, cues[2].alignment)
        assertFalse(cues[2].bold || cues[2].italic)
        assertTrue(cues[3].bold)
        assertEquals("粗体权重", cues[3].text)
    }

    @Test
    fun resetTagRestoresDialogueStyleOrNamedStyle() {
        val ass = """
            [V4+ Styles]
            Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
            Style: Default,Arial,20,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,-1,0,0,0,100,100,0,0,1,2,2,2,10,10,10,1
            Style: TopNote,Arial,18,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,0,-1,0,0,100,100,0,0,1,2,0,8,10,10,10,1

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,{\an8\i1}临时{\r}复位到默认样式
            Dialogue: 0,0:00:03.00,0:00:04.00,Default,,0,0,0,,{\an8\i1}临时{\rTopNote}切到顶部样式
        """.trimIndent()
        val cues = AssParser.parse(ass)
        assertEquals(2, cues.size)
        assertEquals(SubtitleAlignment.BOTTOM_CENTER, cues[0].alignment)
        assertTrue(cues[0].bold)
        assertFalse(cues[0].italic)
        assertEquals("临时复位到默认样式", cues[0].text)
        assertEquals(SubtitleAlignment.TOP_CENTER, cues[1].alignment)
        assertFalse(cues[1].bold)
        assertTrue(cues[1].italic)
        assertEquals("临时切到顶部样式", cues[1].text)
    }
}
