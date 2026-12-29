package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoScaleModeTest {

    @Test
    fun nextCyclesThroughAllModes() {
        assertEquals(VideoScaleMode.CROP, VideoScaleMode.FIT.next())
        assertEquals(VideoScaleMode.STRETCH, VideoScaleMode.CROP.next())
        assertEquals(VideoScaleMode.FIT, VideoScaleMode.STRETCH.next())
    }

    @Test
    fun fromStoredFallsBackToDefault() {
        assertEquals(VideoScaleMode.FIT, VideoScaleMode.fromStored(0))
        assertEquals(VideoScaleMode.CROP, VideoScaleMode.fromStored(1))
        assertEquals(VideoScaleMode.STRETCH, VideoScaleMode.fromStored(2))
        assertEquals(VideoScaleMode.DEFAULT, VideoScaleMode.fromStored(-1))
        assertEquals(VideoScaleMode.DEFAULT, VideoScaleMode.fromStored(99))
    }

    @Test
    fun labelsAreChinese() {
        assertEquals(listOf("原始", "裁剪", "铺满"), VideoScaleMode.entries.map { it.label })
    }
}
