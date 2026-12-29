package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtitleParserTest {

    @Test
    fun formatFromFileNameRecognizesSupportedExtensions() {
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.fromFileName("movie.srt"))
        assertEquals(SubtitleFormat.VTT, SubtitleFormat.fromFileName("DCIM/Movie.VTT"))
        assertEquals(SubtitleFormat.ASS, SubtitleFormat.fromFileName("movie.ass"))
        assertEquals(SubtitleFormat.ASS, SubtitleFormat.fromFileName("movie.zh.ssa"))
        assertNull(SubtitleFormat.fromFileName("movie.txt"))
        assertNull(SubtitleFormat.fromFileName("srt"))
        assertNull(SubtitleFormat.fromFileName(null))
        assertEquals(setOf("srt", "vtt", "ass", "ssa"), SubtitleFormat.EXTENSIONS)
    }

    @Test
    fun detectUsesContentFeatures() {
        assertEquals(SubtitleFormat.VTT, SubtitleFormat.detect("\uFEFFWEBVTT\n\n00:00.000 --> 00:01.000\nx"))
        assertEquals(SubtitleFormat.ASS, SubtitleFormat.detect("[Script Info]\n[Events]\nDialogue: 0,0:00:01.00,0:00:02.00,D,,0,0,0,,x"))
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.detect("1\n00:00:01,000 --> 00:00:02,000\nx"))
    }

    @Test
    fun parseDispatchesByFileNameAndContent() {
        val srt = "1\n00:00:01,000 --> 00:00:02,000\nSRT"
        val vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nVTT"
        val ass = "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:02.00,D,,0,0,0,,ASS"
        assertEquals("SRT", SubtitleParser.parse(srt, "a.srt").single().text)
        assertEquals("VTT", SubtitleParser.parse(vtt, "a.vtt").single().text)
        assertEquals("ASS", SubtitleParser.parse(ass, "a.ass").single().text)
        assertEquals("ASS", SubtitleParser.parse(ass, "a.ssa").single().text)
    }

    @Test
    fun parseFallsBackWhenExtensionMismatchesContent() {
        val vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nVTT 内容"
        val ass = "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:02.00,D,,0,0,0,,ASS 内容"
        assertEquals("VTT 内容", SubtitleParser.parse(vtt, "误命名为.srt").single().text)
        assertEquals("ASS 内容", SubtitleParser.parse(ass, "误命名为.srt").single().text)
        assertEquals("VTT 内容", SubtitleParser.parse(vtt, null).single().text)
        assertEquals("ASS 内容", SubtitleParser.parse(ass, null).single().text)
    }

    @Test
    fun parseReturnsEmptyForBlankOrGarbage() {
        assertTrue(SubtitleParser.parse("").isEmpty())
        assertTrue(SubtitleParser.parse("   \n\t ").isEmpty())
        assertTrue(SubtitleParser.parse("只是一段普通文字", "readme.txt").isEmpty())
        assertTrue(SubtitleParser.parse("WEBVTT\n\nNOTE 只有注释", "empty.vtt").isEmpty())
    }

    @Test
    fun fromFileNameHandlesWindowsPathsCaseAndBadSuffixes() {
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.fromFileName("C:\\Videos\\Clip.SRT"))
        assertEquals(SubtitleFormat.ASS, SubtitleFormat.fromFileName("dir.v2/movie.SSA"))
        assertNull(SubtitleFormat.fromFileName("dir.v1/README"))
        assertNull(SubtitleFormat.fromFileName("movie."))
        assertNull(SubtitleFormat.fromFileName(".srt"))
        assertNull(SubtitleFormat.fromFileName("   "))
    }

    @Test
    fun detectHandlesBlankLowercaseAndIncompleteAss() {
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.detect("   \n\t"))
        assertEquals(SubtitleFormat.VTT, SubtitleFormat.detect("  webvtt\n\n00:00.000 --> 00:01.000\nx"))
        assertEquals(
            SubtitleFormat.ASS,
            SubtitleFormat.detect("[script info]\n[events]\ndialogue: 0,0:00:01.00,0:00:02.00,D,,0,0,0,,x"),
        )
        // 只有 [Events] 没有 Dialogue 时按 SRT 处理
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.detect("[Events]\nFormat: Layer, Start, End, Text"))
    }

    @Test
    fun subtitleTimeParsesFractionVariantsAndRejectsOutOfRange() {
        assertEquals(1_500L, SubtitleTime.parse("00:00:01,5"))
        assertEquals(1_000L, SubtitleTime.parse("00:00:01:000"))
        assertEquals(3_723_004L, SubtitleTime.parse("1:02:03.004"))
        assertNull(SubtitleTime.parse(""))
        assertNull(SubtitleTime.parse("abc"))
        assertNull(SubtitleTime.parse("00:60:00,000"))
        assertNull(SubtitleTime.parse("00:00:60,000"))
        assertNull(SubtitleTime.parse("99999999999999999999:00:00,000"))
        assertNull(SubtitleTime.parse("9223372036854775807:00:00,000"))
        assertNull(SubtitleTime.parse("${Long.MAX_VALUE / 3_600_000L + 1}:00:00,000"))
        assertEquals(3_600_000L, SubtitleTime.parse("1:00:00.000"))
        assertEquals(1_000L to 2_000L, SubtitleTime.parseRange("00:00:01,000 --> 00:00:02,000 align:start"))
        assertNull(SubtitleTime.parseRange("00:00:01,000"))
        assertNull(SubtitleTime.parseRange("00:00:01,000 --> bad"))
    }
}
