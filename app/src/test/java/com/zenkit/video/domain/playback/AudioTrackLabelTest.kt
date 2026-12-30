package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AudioTrackLabelTest {

    @Test
    fun joinsLabelLanguageAndChannels() {
        assertEquals("导演解说 · 中文 · 立体声", AudioTrackLabel.describe("导演解说", "zh-CN", 2, 1))
        assertEquals("English 5.1 · 英语 · 6 声道", AudioTrackLabel.describe(" English 5.1 ", "eng", 6, 2))
    }

    @Test
    fun skipsMissingParts() {
        assertEquals("英语", AudioTrackLabel.describe(null, "en", 0, 1))
        assertEquals("日语 · 单声道", AudioTrackLabel.describe("  ", "jpn", 1, 2))
        assertEquals("中文", AudioTrackLabel.describe(null, "zh", -1, 3))
    }

    @Test
    fun fallsBackToOrdinalWhenNothingDescribesTrack() {
        assertEquals("音轨 2", AudioTrackLabel.describe(null, "und", 0, 2))
        assertEquals("音轨 3", AudioTrackLabel.describe("   ", "unknown", 0, 3))
    }

    @Test
    fun translatesKnownLanguagesAndKeepsUnknownCodes() {
        assertEquals("中文", AudioTrackLabel.languageName("zh"))
        assertEquals("中文", AudioTrackLabel.languageName("ZHO"))
        assertEquals("粤语", AudioTrackLabel.languageName("yue"))
        assertEquals("法语", AudioTrackLabel.languageName("fre"))
        assertEquals("德语", AudioTrackLabel.languageName("ger"))
        assertEquals("俄语", AudioTrackLabel.languageName("ru-RU"))
        assertEquals("th", AudioTrackLabel.languageName("TH"))
        assertNull(AudioTrackLabel.languageName("und"))
        assertNull(AudioTrackLabel.languageName("unknown"))
        assertNull(AudioTrackLabel.languageName(" "))
        assertNull(AudioTrackLabel.languageName(null))
    }

    @Test
    fun describesChannelCounts() {
        assertNull(AudioTrackLabel.channelName(0))
        assertNull(AudioTrackLabel.channelName(-2))
        assertEquals("单声道", AudioTrackLabel.channelName(1))
        assertEquals("立体声", AudioTrackLabel.channelName(2))
        assertEquals("6 声道", AudioTrackLabel.channelName(6))
    }
}
