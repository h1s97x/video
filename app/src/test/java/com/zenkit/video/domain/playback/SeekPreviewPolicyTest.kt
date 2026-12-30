package com.zenkit.video.domain.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class SeekPreviewPolicyTest {

    @Test
    fun targetMsClampsFractionAndHandlesInvalidDuration() {
        assertEquals(0L, SeekPreviewPolicy.targetMs(0.5f, 0L))
        assertEquals(0L, SeekPreviewPolicy.targetMs(0.5f, -1_000L))
        assertEquals(0L, SeekPreviewPolicy.targetMs(-0.3f, 10_000L))
        assertEquals(10_000L, SeekPreviewPolicy.targetMs(1.4f, 10_000L))
        assertEquals(5_000L, SeekPreviewPolicy.targetMs(0.5f, 10_000L))
        assertEquals(3_333L, SeekPreviewPolicy.targetMs(0.3333f, 10_000L))
        assertEquals(0L, SeekPreviewPolicy.targetMs(Float.NaN, 10_000L))
    }

    @Test
    fun frameTimeMsQuantizesDownwardsBySecond() {
        assertEquals(0L, SeekPreviewPolicy.frameTimeMs(0L))
        assertEquals(0L, SeekPreviewPolicy.frameTimeMs(-500L))
        assertEquals(0L, SeekPreviewPolicy.frameTimeMs(999L))
        assertEquals(1_000L, SeekPreviewPolicy.frameTimeMs(1_000L))
        assertEquals(1_000L, SeekPreviewPolicy.frameTimeMs(1_999L))
        assertEquals(3_000L, SeekPreviewPolicy.frameTimeMs(3_999L))
        assertEquals(2_500L, SeekPreviewPolicy.frameTimeMs(2_999L, intervalMs = 500L))
    }

    @Test
    fun frameTimeMsToleratesNonPositiveInterval() {
        assertEquals(1_234L, SeekPreviewPolicy.frameTimeMs(1_234L, intervalMs = 0L))
        assertEquals(1_234L, SeekPreviewPolicy.frameTimeMs(1_234L, intervalMs = -10L))
    }

    @Test
    fun frameKeyCombinesVideoIdAndTime() {
        assertEquals("7@2000", SeekPreviewPolicy.frameKey(7L, 2_000L))
        assertEquals("7@3000", SeekPreviewPolicy.frameKey(7L, 3_000L))
        assertEquals("8@2000", SeekPreviewPolicy.frameKey(8L, 2_000L))
        assertEquals(
            false,
            SeekPreviewPolicy.frameKey(7L, 2_000L) == SeekPreviewPolicy.frameKey(7L, 3_000L),
        )
    }

    @Test
    fun bubbleOffsetCentersAndClampsWithinTrack() {
        // 进度条 1000px、气泡 132px：中间位置居中对准拖动点
        assertEquals(434, SeekPreviewPolicy.bubbleOffsetPx(0.5f, 1_000, 132))
        // 最左 / 最右不溢出
        assertEquals(0, SeekPreviewPolicy.bubbleOffsetPx(0f, 1_000, 132))
        assertEquals(868, SeekPreviewPolicy.bubbleOffsetPx(1f, 1_000, 132))
        // 比例越界按边界处理
        assertEquals(0, SeekPreviewPolicy.bubbleOffsetPx(-1f, 1_000, 132))
        assertEquals(868, SeekPreviewPolicy.bubbleOffsetPx(2f, 1_000, 132))
        // 进度条比气泡还窄时贴在左端
        assertEquals(0, SeekPreviewPolicy.bubbleOffsetPx(0.5f, 100, 132))
    }

    @Test
    fun bubbleOffsetToleratesInvalidSizes() {
        assertEquals(0, SeekPreviewPolicy.bubbleOffsetPx(0.5f, 0, 132))
        assertEquals(0, SeekPreviewPolicy.bubbleOffsetPx(0.5f, 1_000, 0))
        assertEquals(0, SeekPreviewPolicy.bubbleOffsetPx(0.5f, -10, -10))
    }
}
