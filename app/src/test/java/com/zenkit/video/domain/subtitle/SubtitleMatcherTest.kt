package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtitleMatcherTest {

    @Test
    fun sidecarNameReplacesExtension() {
        assertEquals("movie.srt", SubtitleMatcher.sidecarName("movie.mp4"))
        assertEquals("我的视频.srt", SubtitleMatcher.sidecarName("我的视频.mp4"))
        assertEquals("noext.srt", SubtitleMatcher.sidecarName("noext"))
        assertEquals("a.b.srt", SubtitleMatcher.sidecarName("a.b.mkv"))
    }

    @Test
    fun baseNameStripsDirsAndLowercases() {
        assertEquals("movie", SubtitleMatcher.baseName("DCIM/Camera/Movie.MP4"))
        assertEquals("movie", SubtitleMatcher.baseName("C:\\videos\\movie.srt"))
        assertEquals(".hidden", SubtitleMatcher.baseName(".hidden"))
        assertEquals("", SubtitleMatcher.baseName("  "))
    }

    @Test
    fun matchesExactAndLanguageSuffixes() {
        assertTrue(SubtitleMatcher.matches("Movie.mp4", "movie.srt"))
        assertTrue(SubtitleMatcher.matches("movie.mkv", "MOVIE.SRT"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.zh.srt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.chs.srt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie_zh_cht.srt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie-en.srt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.简体.srt"))
        assertTrue(SubtitleMatcher.matches("电影.mp4", "电影.中英.srt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.vtt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.zh.vtt"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.ass"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.chs.ass"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.ssa"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "MOVIE.ASS"))
    }

    @Test
    fun rejectsUnrelatedOrNonLanguageSuffix() {
        assertFalse(SubtitleMatcher.matches("movie.mp4", "other.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie2.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie2.zh.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.trailer.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.zh.foo.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie..srt"))
        assertFalse(SubtitleMatcher.matches("", "movie.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", ""))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.txt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.mp4"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.zh.sub"))
    }

    @Test
    fun findMatchPicksFirstMatch() {
        val candidates = listOf("intro.srt", "movie.en.srt", "movie.srt")
        assertEquals("movie.en.srt", SubtitleMatcher.findMatch("movie.mp4", candidates))
        assertNull(SubtitleMatcher.findMatch("nothing.mp4", candidates))
    }

    @Test
    fun matchesHandlesDirectoriesSpacesAndMultipleLanguageTags() {
        assertTrue(SubtitleMatcher.matches("Movies/Movie.mp4", "Movies/Movie.ZH.SRT"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "C:\\subs\\MOVIE.chs_EN.ass"))
        assertTrue(SubtitleMatcher.matches("movie.mp4", "movie.zh.en.vtt"))
        assertTrue(SubtitleMatcher.matches(" movie.mp4 ", "movie .vtt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "moviezh.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.zh.en.foo.srt"))
        assertFalse(SubtitleMatcher.matches("movie.mp4", "movie.zh."))
        assertFalse(SubtitleMatcher.matches(".mp4", ".srt"))
    }

    @Test
    fun sidecarNameAndBaseNameTrimWhitespace() {
        assertEquals("movie.srt", SubtitleMatcher.sidecarName("  Movie.MP4  "))
        assertEquals("movie", SubtitleMatcher.baseName("  Movie.MP4  "))
        assertEquals("", SubtitleMatcher.baseName("C:\\videos\\"))
        assertNull(SubtitleMatcher.findMatch("movie.mp4", emptyList()))
    }

    @Test
    fun isSameFolderNormalizesSlashesCaseAndWhitespace() {
        assertTrue(SubtitleMatcher.isSameFolder("DCIM/Camera/", "dcim/camera/"))
        assertTrue(SubtitleMatcher.isSameFolder("/Movies/", "Movies"))
        assertTrue(SubtitleMatcher.isSameFolder("Movies\\Travel\\", "Movies/Travel/"))
        assertTrue(SubtitleMatcher.isSameFolder("  Download/  ", "Download/"))
        assertFalse(SubtitleMatcher.isSameFolder("Movies/", "Download/"))
        assertFalse(SubtitleMatcher.isSameFolder("Movies/", "Movies/Travel/"))
    }

    @Test
    fun isSameFolderReturnsFalseWhenEitherPathUnknown() {
        assertFalse(SubtitleMatcher.isSameFolder("", "Movies/"))
        assertFalse(SubtitleMatcher.isSameFolder("Movies/", ""))
        assertFalse(SubtitleMatcher.isSameFolder("   ", "Movies/"))
        assertFalse(SubtitleMatcher.isSameFolder(null, "Movies/"))
        assertFalse(SubtitleMatcher.isSameFolder("Movies/", null))
        assertFalse(SubtitleMatcher.isSameFolder("/", "/"))
    }
}
