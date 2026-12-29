package com.zenkit.video.domain

import com.zenkit.video.sampleVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoFolderGrouperTest {

    @Test
    fun groupsByBucketWithTotalsAndNewestFirstOrdering() {
        val items = listOf(
            sampleVideo(1, bucketId = 100L, bucketName = "Camera", dateAddedSec = 500, sizeBytes = 100, durationMs = 10),
            sampleVideo(2, bucketId = 200L, bucketName = "Screenshots", dateAddedSec = 900, sizeBytes = 50, durationMs = 20),
            sampleVideo(3, bucketId = 100L, bucketName = "Camera", dateAddedSec = 700, sizeBytes = 200, durationMs = 30),
            sampleVideo(4, bucketId = 100L, bucketName = "Camera", dateAddedSec = 300, sizeBytes = 300, durationMs = 40),
        )

        val folders = VideoFolderGrouper.group(items)

        assertEquals(listOf("截图", "相机"), folders.map { it.name })
        val camera = folders[1]
        assertEquals(100L, camera.key)
        assertEquals("Camera", camera.rawName)
        assertEquals("DCIM/Camera", camera.path)
        assertEquals(3, camera.count)
        assertEquals(600L, camera.totalSizeBytes)
        assertEquals(80L, camera.totalDurationMs)
        assertEquals(700L, camera.latestDateAddedSec)
        assertEquals(3L, camera.cover.id)
        assertEquals(listOf(3L, 1L, 4L), VideoFolderGrouper.videosIn(items, 100L).map { it.id })
    }

    @Test
    fun fallsBackToPathSegmentWhenBucketNameBlank() {
        val item = sampleVideo(1, bucketId = 300L, bucketName = "", relativePath = "Movies/Travel/")
        val folder = VideoFolderGrouper.group(listOf(item)).single()
        assertEquals("Travel", folder.rawName)
        assertEquals("Travel", folder.name)
        assertEquals("Movies/Travel", folder.path)
    }

    @Test
    fun blankPathAndNameBecomeOther() {
        val item = sampleVideo(1, bucketId = 400L, bucketName = "", relativePath = "/")
        val folder = VideoFolderGrouper.group(listOf(item)).single()
        assertEquals("其他", folder.name)
        assertEquals("内部存储", folder.path)
    }

    @Test
    fun itemsWithoutBucketIdAreGroupedByRelativePath() {
        val a = sampleVideo(1, bucketId = 0L, bucketName = "", relativePath = "Download/")
        val b = sampleVideo(2, bucketId = 0L, bucketName = "", relativePath = "Download/")
        val c = sampleVideo(3, bucketId = 0L, bucketName = "", relativePath = "DCIM/Camera/")

        val folders = VideoFolderGrouper.group(listOf(a, b, c))

        assertEquals(2, folders.size)
        val download = folders.first { it.name == "下载" }
        assertEquals(2, download.count)
        assertEquals(VideoFolderGrouper.folderKey(a), VideoFolderGrouper.folderKey(b))
        assertTrue(VideoFolderGrouper.folderKey(a) != VideoFolderGrouper.folderKey(c))
    }

    @Test
    fun emptyInputProducesNoFolders() {
        assertTrue(VideoFolderGrouper.group(emptyList()).isEmpty())
        assertTrue(VideoFolderGrouper.videosIn(emptyList(), 1L).isEmpty())
    }

    @Test
    fun tiesBreakByCountThenName() {
        val alpha = sampleVideo(1, bucketId = 1L, bucketName = "Alpha", dateAddedSec = 500)
        val zeta = sampleVideo(2, bucketId = 2L, bucketName = "Zeta", dateAddedSec = 500)
        assertEquals(listOf("Alpha", "Zeta"), VideoFolderGrouper.group(listOf(zeta, alpha)).map { it.name })
        val zetaOlder = sampleVideo(3, bucketId = 2L, bucketName = "Zeta", dateAddedSec = 400)
        // 最新时间相同 → 条数多者在前
        assertEquals(listOf("Zeta", "Alpha"), VideoFolderGrouper.group(listOf(alpha, zeta, zetaOlder)).map { it.name })
    }

    @Test
    fun pathOnlyKeysAreCaseInsensitiveAndTrimSlashes() {
        val a = sampleVideo(1, bucketId = 0L, bucketName = "", relativePath = "Download/")
        val b = sampleVideo(2, bucketId = 0L, bucketName = "", relativePath = "/download/")
        assertEquals(VideoFolderGrouper.folderKey(a), VideoFolderGrouper.folderKey(b))
        val folders = VideoFolderGrouper.group(listOf(a, b))
        assertEquals(1, folders.size)
        assertEquals(2, folders.single().count)
        assertEquals("下载", folders.single().name)
    }

    @Test
    fun videosInUnknownKeyIsEmptyAndTieBreaksByIdDesc() {
        val a = sampleVideo(1, bucketId = 10L, dateAddedSec = 100)
        val b = sampleVideo(2, bucketId = 10L, dateAddedSec = 100)
        assertEquals(listOf(2L, 1L), VideoFolderGrouper.videosIn(listOf(a, b), 10L).map { it.id })
        assertTrue(VideoFolderGrouper.videosIn(listOf(a, b), 99L).isEmpty())
    }

    @Test
    fun folderNamePrefersBucketNameOverPathSegment() {
        val item = sampleVideo(1, bucketId = 5L, bucketName = "Camera", relativePath = "Download/")
        val folder = VideoFolderGrouper.group(listOf(item)).single()
        assertEquals("Camera", folder.rawName)
        assertEquals("相机", folder.name)
        assertEquals("Download", folder.path)
    }
}
