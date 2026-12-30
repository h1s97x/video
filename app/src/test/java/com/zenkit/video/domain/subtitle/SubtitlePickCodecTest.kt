package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SubtitlePickCodecTest {

    @Test
    fun encodeThenDecodeKeepsUriAndName() {
        val file = SubtitleFile(displayName = "我的字幕.srt", relativePath = "Movies/", uri = "content://doc/1")
        val encoded = SubtitlePickCodec.encode(file)
        val decoded = SubtitlePickCodec.decode(encoded)
        assertEquals(file.uri, decoded?.uri)
        assertEquals(file.displayName, decoded?.displayName)
        assertEquals("", decoded?.relativePath)
    }

    @Test
    fun specialCharactersSurviveRoundTrip() {
        val file = SubtitleFile(
            displayName = "奇\\怪\n名字|带换行.srt",
            relativePath = "",
            uri = "content://doc/a\\b\nc",
        )
        val decoded = SubtitlePickCodec.decode(SubtitlePickCodec.encode(file))
        assertEquals(file.uri, decoded?.uri)
        assertEquals(file.displayName, decoded?.displayName)
    }

    @Test
    fun blankUriIsNotEncoded() {
        assertNull(SubtitlePickCodec.encode(SubtitleFile("字幕.srt", "", "  ")))
    }

    @Test
    fun decodeRejectsBlankUnknownAndBrokenPayloads() {
        assertNull(SubtitlePickCodec.decode(null))
        assertNull(SubtitlePickCodec.decode(""))
        assertNull(SubtitlePickCodec.decode("   "))
        // 版本不匹配
        assertNull(SubtitlePickCodec.decode("video-subtitle-pick-v0\ncontent://doc/1\n字幕.srt"))
        // 行数不足
        assertNull(SubtitlePickCodec.decode(SubtitlePickCodec.VERSION_HEADER + "\ncontent://doc/1"))
        // URI 为空
        assertNull(SubtitlePickCodec.decode(SubtitlePickCodec.VERSION_HEADER + "\n\n字幕.srt"))
    }

    @Test
    fun decodeFallsBackToUriTailWhenNameIsBlank() {
        val decoded = SubtitlePickCodec.decode(SubtitlePickCodec.VERSION_HEADER + "\ncontent://doc/abc\n\n")
        assertEquals("content://doc/abc", decoded?.uri)
        assertEquals("abc", decoded?.displayName)
        val noTail = SubtitlePickCodec.decode(SubtitlePickCodec.VERSION_HEADER + "\ncontent://doc/\n\n")
        assertEquals("外挂字幕", noTail?.displayName)
    }
}
