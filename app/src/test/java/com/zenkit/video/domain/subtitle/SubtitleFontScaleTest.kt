package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubtitleFontScaleTest {

    @Test
    fun entriesCoverSmallNormalLarge() {
        assertEquals(listOf("小", "标准", "大"), SubtitleFontScale.entries.map { it.label })
        assertEquals(SubtitleFontScale.NORMAL, SubtitleFontScale.DEFAULT)
        assertTrue(SubtitleFontScale.SMALL.factor < SubtitleFontScale.NORMAL.factor)
        assertTrue(SubtitleFontScale.NORMAL.factor < SubtitleFontScale.LARGE.factor)
        assertEquals(1.0f, SubtitleFontScale.DEFAULT.factor)
    }

    @Test
    fun nextWrapsAround() {
        assertEquals(SubtitleFontScale.LARGE, SubtitleFontScale.NORMAL.next())
        assertEquals(SubtitleFontScale.SMALL, SubtitleFontScale.LARGE.next())
        assertEquals(SubtitleFontScale.NORMAL, SubtitleFontScale.SMALL.next())
    }

    @Test
    fun scaledMultipliesBaseFontSize() {
        assertEquals(16f, SubtitleFontScale.NORMAL.scaled(16f))
        assertEquals(13.6f, SubtitleFontScale.SMALL.scaled(16f), 0.001f)
        assertEquals(20.8f, SubtitleFontScale.LARGE.scaled(16f), 0.001f)
        assertEquals(0f, SubtitleFontScale.LARGE.scaled(0f))
    }

    @Test
    fun fromStoredRestoresValidOrdinalsAndFallsBackToNormal() {
        SubtitleFontScale.entries.forEach { scale ->
            assertEquals(scale, SubtitleFontScale.fromStored(scale.ordinal))
        }
        assertEquals(SubtitleFontScale.DEFAULT, SubtitleFontScale.fromStored(-1))
        assertEquals(SubtitleFontScale.DEFAULT, SubtitleFontScale.fromStored(3))
        assertEquals(SubtitleFontScale.DEFAULT, SubtitleFontScale.fromStored(Int.MAX_VALUE))
        assertEquals(SubtitleFontScale.DEFAULT, SubtitleFontScale.fromStored(Int.MIN_VALUE))
    }
}
