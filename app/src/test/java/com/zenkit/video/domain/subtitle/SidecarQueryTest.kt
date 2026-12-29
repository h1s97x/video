package com.zenkit.video.domain.subtitle

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SidecarQueryTest {

    private val extensions = SubtitleFormat.EXTENSIONS.sorted()

    @Test
    fun selectionCoversSubtitleAndNoneMediaTypes() {
        val selection = SidecarQuery.selection(extensions)
        assertTrue(selection.contains("media_type=?"))
        val typeClause = selection.substringBefore(" AND ")
        // 同时查 5（媒体库识别的字幕）与 0（.vtt / .ass / .ssa 等未映射 MIME 的普通文件）
        assertEquals(2, Regex("media_type=\\?").findAll(typeClause).count())
        assertTrue(selection.contains("media_type"))
        // 每个扩展名一个 LIKE 子句
        assertEquals(extensions.size, Regex("_display_name LIKE \\? ESCAPE").findAll(selection).count())
    }

    @Test
    fun selectionUsesUnderscoreDisplayNameColumn() {
        // Android 16 MediaProvider 严格校验会拒绝裸 display_name（Invalid token display_name）
        val selection = SidecarQuery.selection(extensions)
        assertTrue(selection.contains("_display_name LIKE ?"))
        assertTrue(!Regex("(^|[^_a-z])display_name").containsMatchIn(selection))
    }

    @Test
    fun argsListMediaTypesFirstThenNamePatterns() {
        val args = SidecarQuery.args("Movie", listOf("srt", "vtt", "ass", "ssa"))
        assertArrayEquals(
            arrayOf("5", "0", "Movie%.srt", "Movie%.vtt", "Movie%.ass", "Movie%.ssa"),
            args,
        )
    }

    @Test
    fun argsLowercaseExtensions() {
        val args = SidecarQuery.args("clip", listOf("SRT", "VTT"))
        assertArrayEquals(arrayOf("5", "0", "clip%.srt", "clip%.vtt"), args)
    }

    @Test
    fun escapeLikeEscapesWildcards() {
        assertEquals("100\\%\\_done", SidecarQuery.escapeLike("100%_done"))
        assertEquals("a\\\\b", SidecarQuery.escapeLike("a\\b"))
        assertEquals("clipLong", SidecarQuery.escapeLike("clipLong"))
    }

    @Test
    fun mediaTypeConstantsMatchObservedMediaStoreValues() {
        assertEquals(5, SidecarQuery.MEDIA_TYPE_SUBTITLE)
        assertEquals(0, SidecarQuery.MEDIA_TYPE_NONE)
    }

    @Test
    fun argsEscapeWildcardsInBaseNameAndLowercaseExtensions() {
        val args = SidecarQuery.args("100%_a\\b", listOf("SRT"))
        assertArrayEquals(arrayOf("5", "0", "100\\%\\_a\\\\b%.srt"), args)
    }

    @Test
    fun emptyExtensionsStillProduceOnlyMediaTypeArgs() {
        assertArrayEquals(arrayOf("5", "0"), SidecarQuery.args("clip", emptyList()))
        assertEquals("", SidecarQuery.escapeLike(""))
    }

    @Test
    fun selectionWithSingleExtensionHasOneNameClause() {
        val selection = SidecarQuery.selection(listOf("srt"))
        assertEquals(1, Regex("_display_name LIKE \\? ESCAPE").findAll(selection).count())
        assertTrue(selection.startsWith("(media_type=? OR media_type=?) AND ("))
    }
}
