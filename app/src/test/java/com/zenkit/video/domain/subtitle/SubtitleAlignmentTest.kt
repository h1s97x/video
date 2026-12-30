package com.zenkit.video.domain.subtitle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtitleAlignmentTest {

    @Test
    fun mapsAssNumpadValues() {
        val expected = listOf(
            SubtitleAlignment.BOTTOM_LEFT,
            SubtitleAlignment.BOTTOM_CENTER,
            SubtitleAlignment.BOTTOM_RIGHT,
            SubtitleAlignment.MIDDLE_LEFT,
            SubtitleAlignment.MIDDLE_CENTER,
            SubtitleAlignment.MIDDLE_RIGHT,
            SubtitleAlignment.TOP_LEFT,
            SubtitleAlignment.TOP_CENTER,
            SubtitleAlignment.TOP_RIGHT,
        )
        expected.forEachIndexed { index, alignment ->
            assertEquals(alignment, SubtitleAlignment.fromAssAn(index + 1))
        }
        assertNull(SubtitleAlignment.fromAssAn(0))
        assertNull(SubtitleAlignment.fromAssAn(10))
        assertNull(SubtitleAlignment.fromAssAn(-1))
    }

    @Test
    fun mapsLegacySsaAlignmentValues() {
        assertEquals(SubtitleAlignment.BOTTOM_LEFT, SubtitleAlignment.fromSsaAlignment(1))
        assertEquals(SubtitleAlignment.BOTTOM_CENTER, SubtitleAlignment.fromSsaAlignment(2))
        assertEquals(SubtitleAlignment.BOTTOM_RIGHT, SubtitleAlignment.fromSsaAlignment(3))
        assertEquals(SubtitleAlignment.TOP_LEFT, SubtitleAlignment.fromSsaAlignment(5))
        assertEquals(SubtitleAlignment.TOP_CENTER, SubtitleAlignment.fromSsaAlignment(6))
        assertEquals(SubtitleAlignment.TOP_RIGHT, SubtitleAlignment.fromSsaAlignment(7))
        assertEquals(SubtitleAlignment.MIDDLE_LEFT, SubtitleAlignment.fromSsaAlignment(9))
        assertEquals(SubtitleAlignment.MIDDLE_CENTER, SubtitleAlignment.fromSsaAlignment(10))
        assertEquals(SubtitleAlignment.MIDDLE_RIGHT, SubtitleAlignment.fromSsaAlignment(11))
        assertNull(SubtitleAlignment.fromSsaAlignment(4))
        assertNull(SubtitleAlignment.fromSsaAlignment(8))
        assertNull(SubtitleAlignment.fromSsaAlignment(0))
    }

    @Test
    fun reportsRowAndColumnFlags() {
        assertEquals(SubtitleAlignment.BOTTOM_CENTER, SubtitleAlignment.DEFAULT)
        assertTrue(SubtitleAlignment.TOP_CENTER.isTop)
        assertFalse(SubtitleAlignment.TOP_CENTER.isMiddle)
        assertTrue(SubtitleAlignment.MIDDLE_LEFT.isMiddle)
        assertTrue(SubtitleAlignment.MIDDLE_LEFT.isLeft)
        assertFalse(SubtitleAlignment.MIDDLE_LEFT.isRight)
        assertTrue(SubtitleAlignment.BOTTOM_RIGHT.isRight)
        assertFalse(SubtitleAlignment.BOTTOM_CENTER.isLeft || SubtitleAlignment.BOTTOM_CENTER.isRight)
        assertFalse(SubtitleAlignment.BOTTOM_CENTER.isTop || SubtitleAlignment.BOTTOM_CENTER.isMiddle)
    }
}
