package com.zenkit.video.domain

import com.zenkit.video.sampleVideo
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoFormatterTest {

    @Test
    fun formatDurationHandlesZeroShortAndLong() {
        assertEquals("0:00", VideoFormatter.formatDuration(0L))
        assertEquals("0:00", VideoFormatter.formatDuration(-5_000L))
        assertEquals("0:59", VideoFormatter.formatDuration(59_999L))
        assertEquals("1:01", VideoFormatter.formatDuration(61_000L))
        assertEquals("10:00", VideoFormatter.formatDuration(600_000L))
        assertEquals("1:01:01", VideoFormatter.formatDuration(3_661_000L))
        assertEquals("2:00:00", VideoFormatter.formatDuration(7_200_000L))
    }

    @Test
    fun formatSizeUsesBinaryUnitsWithOneDecimal() {
        assertEquals("0 B", VideoFormatter.formatSize(0L))
        assertEquals("512 B", VideoFormatter.formatSize(512L))
        assertEquals("1 KB", VideoFormatter.formatSize(1024L))
        assertEquals("1.5 KB", VideoFormatter.formatSize(1536L))
        assertEquals("1.5 MB", VideoFormatter.formatSize(1_572_864L))
        assertEquals("2 GB", VideoFormatter.formatSize(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatSizeCarriesOverWhenRoundingReachesNextUnit() {
        // 1048575 B = 1023.999 KB，四舍五入后应进位成「1 MB」而不是「1024 KB」
        assertEquals("1 MB", VideoFormatter.formatSize(1_048_575L))
        assertEquals("1 MB", VideoFormatter.formatSize(1024L * 1024 - 1))
        // 1 GB - 1 B 同理进位到 GB
        assertEquals("1 GB", VideoFormatter.formatSize(1024L * 1024 * 1024 - 1))
        // 上一单位内未到进位阈值时仍显示小数
        assertEquals("1023.9 KB", VideoFormatter.formatSize(1_048_500L))
        // 最大单位 TB 不再进位
        assertEquals("1024 TB", VideoFormatter.formatSize(1024L * 1024 * 1024 * 1024 * 1024))
    }

    @Test
    fun formatResolutionMapsCommonTiers() {
        assertEquals("4K", VideoFormatter.formatResolution(3840, 2160))
        assertEquals("4K", VideoFormatter.formatResolution(2160, 3840))
        assertEquals("2K", VideoFormatter.formatResolution(2560, 1440))
        assertEquals("1080P", VideoFormatter.formatResolution(1920, 1080))
        assertEquals("1080P", VideoFormatter.formatResolution(1080, 1920))
        assertEquals("720P", VideoFormatter.formatResolution(1280, 720))
        assertEquals("480P", VideoFormatter.formatResolution(854, 480))
        assertEquals("标清", VideoFormatter.formatResolution(640, 360))
        assertEquals("", VideoFormatter.formatResolution(0, 1080))
        assertEquals("", VideoFormatter.formatResolution(1920, 0))
    }

    @Test
    fun formatMetaCombinesResolutionAndSize() {
        val hd = sampleVideo(1, width = 1920, height = 1080, sizeBytes = 128L * 1024 * 1024)
        assertEquals("1080P · 128 MB", VideoFormatter.formatMeta(hd))
        val unknown = sampleVideo(2, width = 0, height = 0, sizeBytes = 1024L * 1024)
        assertEquals("1 MB", VideoFormatter.formatMeta(unknown))
    }

    @Test
    fun formatProgressClampsAndFormats() {
        assertEquals("1:23 / 10:00", VideoFormatter.formatProgress(83_000L, 600_000L))
        assertEquals("0:00 / 10:00", VideoFormatter.formatProgress(-100L, 600_000L))
        assertEquals("10:00 / 10:00", VideoFormatter.formatProgress(700_000L, 600_000L))
        assertEquals("0:05 / 0:00", VideoFormatter.formatProgress(5_000L, 0L))
    }

    @Test
    fun formatFolderSummaryAndCount() {
        assertEquals("12 个视频 · 1.5 GB", VideoFormatter.formatFolderSummary(12, 1536L * 1024 * 1024))
        assertEquals("0 个视频 · 0 B", VideoFormatter.formatFolderSummary(0, 0L))
        assertEquals("3 个视频", VideoFormatter.formatCount(3))
    }

    @Test
    fun formatDateTimeUsesChinesePattern() {
        val zone = ZoneId.of("Asia/Shanghai")
        // 2026-12-28 20:15:00 +08:00
        val epochSec = 1_798_460_100L
        assertEquals("2026年12月28日 20:15", VideoFormatter.formatDateTime(epochSec, zone))
        assertEquals("未知", VideoFormatter.formatDateTime(0L, zone))
    }

    @Test
    fun displayPathTrimsSlashesAndFallsBack() {
        assertEquals("DCIM/Camera", VideoFormatter.displayPath("DCIM/Camera/"))
        assertEquals("DCIM/Camera", VideoFormatter.displayPath("/DCIM/Camera/"))
        assertEquals("内部存储", VideoFormatter.displayPath("   "))
        assertEquals("内部存储", VideoFormatter.displayPath("/"))
    }

    @Test
    fun titlesStripExtensionAndFallback() {
        assertEquals("我的假期", VideoTitles.fromDisplayName("我的假期.mp4"))
        assertEquals("movie.2026", VideoTitles.fromDisplayName("movie.2026.mkv"))
        assertEquals("无扩展名", VideoTitles.fromDisplayName("无扩展名"))
        assertEquals(VideoTitles.UNTITLED, VideoTitles.fromDisplayName(""))
        assertEquals(VideoTitles.UNTITLED, VideoTitles.fromDisplayName("   "))
        assertEquals(VideoTitles.UNTITLED, VideoTitles.fromDisplayName(null))
    }

    @Test
    fun videoItemDerivesTitleFolderUriAndAspect() {
        val item = sampleVideo(
            id = 42,
            displayName = "旅行.mp4",
            title = "",
            bucketName = "Camera",
            width = 1080,
            height = 1920,
        )
        assertEquals("content://media/external/video/media/42", item.contentUri)
        assertEquals("旅行", item.displayTitle)
        assertEquals("相机", item.folderLabel)
        assertTrue(item.aspectRatio < 1f)

        val untitled = sampleVideo(id = 7, title = "", displayName = "")
        assertEquals(VideoTitles.UNTITLED, untitled.displayTitle)
    }

    @Test
    fun formatDurationHandlesMinuteHourBoundaries() {
        assertEquals("0:00", VideoFormatter.formatDuration(999L))
        assertEquals("0:01", VideoFormatter.formatDuration(1_000L))
        assertEquals("59:59", VideoFormatter.formatDuration(3_599_999L))
        assertEquals("1:00:00", VideoFormatter.formatDuration(3_600_000L))
        assertEquals("100:00:00", VideoFormatter.formatDuration(100L * 3_600_000L))
    }

    @Test
    fun formatSizeHandlesNegativeAndUnitBoundaries() {
        assertEquals("0 B", VideoFormatter.formatSize(-100L))
        assertEquals("1023 B", VideoFormatter.formatSize(1023L))
        assertEquals("1 KB", VideoFormatter.formatSize(1024L))
        assertEquals("1 TB", VideoFormatter.formatSize(1024L * 1024 * 1024 * 1024))
        assertEquals("1 TB", VideoFormatter.formatSize(1024L * 1024 * 1024 * 1024 - 1))
        assertEquals("1.5 TB", VideoFormatter.formatSize(1536L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatResolutionHandlesThresholdEdges() {
        assertEquals("4K", VideoFormatter.formatResolution(3840, 2100))
        assertEquals("2K", VideoFormatter.formatResolution(3799, 2160))
        assertEquals("2K", VideoFormatter.formatResolution(1920, 1440))
        assertEquals("1080P", VideoFormatter.formatResolution(1280, 1080))
        assertEquals("720P", VideoFormatter.formatResolution(1024, 720))
        assertEquals("480P", VideoFormatter.formatResolution(640, 480))
        assertEquals("标清", VideoFormatter.formatResolution(320, 240))
        assertEquals("", VideoFormatter.formatResolution(-1, 1080))
    }

    @Test
    fun formatProgressHandlesNegativeAndZeroDuration() {
        assertEquals("0:00 / 0:00", VideoFormatter.formatProgress(-100L, -5L))
        assertEquals("1:00 / 1:00", VideoFormatter.formatProgress(120_000L, 60_000L))
        assertEquals("0:00 / 0:00", VideoFormatter.formatProgress(0L, 0L))
    }

    @Test
    fun formatDateTimeHandlesEpochAndNegativeValues() {
        val shanghai = ZoneId.of("Asia/Shanghai")
        assertEquals("1970年1月1日 08:00", VideoFormatter.formatDateTime(1L, shanghai))
        assertEquals("1970年1月1日 00:00", VideoFormatter.formatDateTime(1L, ZoneId.of("UTC")))
        assertEquals("未知", VideoFormatter.formatDateTime(-1L, shanghai))
    }

    @Test
    fun displayPathAndTitlesHandleWhitespaceAndEdgeInputs() {
        assertEquals("DCIM/Camera", VideoFormatter.displayPath("\tDCIM/Camera\t"))
        assertEquals("内部存储", VideoFormatter.displayPath("///"))
        assertEquals("movie", VideoTitles.fromDisplayName("movie.  "))
        assertEquals("a.b", VideoTitles.fromDisplayName("a.b.c"))
    }

    @Test
    fun videoItemFallsBackForInvalidSizeAndFolder() {
        val zeroHeight = sampleVideo(id = 5, width = 1920, height = 0)
        assertEquals(VideoItem.DEFAULT_ASPECT, zeroHeight.aspectRatio)
        val negativeWidth = sampleVideo(id = 6, width = -10, height = 1080)
        assertEquals(VideoItem.DEFAULT_ASPECT, negativeWidth.aspectRatio)

        val moviesDir = sampleVideo(id = 7, bucketName = "", relativePath = "Movies/")
        assertEquals("电影", moviesDir.folderLabel)
        val rootDir = sampleVideo(id = 8, bucketName = "", relativePath = "/")
        assertEquals("其他", rootDir.folderLabel)
    }
}
