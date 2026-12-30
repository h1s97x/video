package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** SubtitleTextColor / SubtitleBackground / SubtitleOutline 的默认值、循环与容错反序列化。 */
class SubtitleStyleTest {

    @Test
    fun textColorDefaultsCyclesAndFallsBack() {
        assertEquals(SubtitleTextColor.WHITE, SubtitleTextColor.DEFAULT)
        assertEquals(0xFFFFFFFF.toInt(), SubtitleTextColor.WHITE.argb)
        val entries = SubtitleTextColor.entries
        entries.forEachIndexed { index, color ->
            assertEquals(entries[(index + 1) % entries.size], color.next())
            assertTrue(color.label.isNotBlank())
        }
        assertEquals(SubtitleTextColor.DEFAULT, SubtitleTextColor.fromStored(null))
        assertEquals(SubtitleTextColor.DEFAULT, SubtitleTextColor.fromStored(-1))
        assertEquals(SubtitleTextColor.DEFAULT, SubtitleTextColor.fromStored(entries.size))
        assertEquals(SubtitleTextColor.entries[2], SubtitleTextColor.fromStored(2))
    }

    @Test
    fun backgroundDefaultsCyclesAndFallsBack() {
        assertEquals(SubtitleBackground.DIM, SubtitleBackground.DEFAULT)
        assertEquals(0x00000000, SubtitleBackground.NONE.argb)
        assertNotEquals(SubtitleBackground.NONE.argb, SubtitleBackground.DIM.argb)
        val entries = SubtitleBackground.entries
        entries.forEachIndexed { index, background ->
            assertEquals(entries[(index + 1) % entries.size], background.next())
            assertTrue(background.label.isNotBlank())
        }
        assertEquals(SubtitleBackground.DEFAULT, SubtitleBackground.fromStored(null))
        assertEquals(SubtitleBackground.DEFAULT, SubtitleBackground.fromStored(99))
        assertEquals(SubtitleBackground.DARK, SubtitleBackground.fromStored(SubtitleBackground.DARK.ordinal))
    }

    @Test
    fun outlineDefaultsCyclesAndFallsBack() {
        assertEquals(SubtitleOutline.NONE, SubtitleOutline.DEFAULT)
        assertEquals(0f, SubtitleOutline.NONE.widthDp)
        val entries = SubtitleOutline.entries
        entries.forEachIndexed { index, outline ->
            assertEquals(entries[(index + 1) % entries.size], outline.next())
            assertTrue(outline.label.isNotBlank())
        }
        assertTrue(SubtitleOutline.THIN.widthDp > SubtitleOutline.NONE.widthDp)
        assertTrue(SubtitleOutline.THICK.widthDp > SubtitleOutline.THIN.widthDp)
        // 有描边时必须是可见的不透明色
        assertNotEquals(0, SubtitleOutline.THICK.argb ushr 24)
        assertEquals(SubtitleOutline.DEFAULT, SubtitleOutline.fromStored(null))
        assertEquals(SubtitleOutline.DEFAULT, SubtitleOutline.fromStored(-5))
        assertEquals(SubtitleOutline.THIN, SubtitleOutline.fromStored(SubtitleOutline.THIN.ordinal))
    }
}
