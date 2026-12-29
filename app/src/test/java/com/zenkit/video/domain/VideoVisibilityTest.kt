package com.zenkit.video.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoVisibilityTest {

    @Test
    fun hiddenPathDetectsDotDirectories() {
        assertTrue(VideoVisibility.isHiddenPath(".hidden/"))
        assertTrue(VideoVisibility.isHiddenPath("Movies/.private/"))
        assertTrue(VideoVisibility.isHiddenPath("Movies/.private/sub/"))
        assertTrue(VideoVisibility.isHiddenPath("/.trash/"))
        assertTrue(VideoVisibility.isHiddenPath("DCIM/.thumbnails/"))
        assertFalse(VideoVisibility.isHiddenPath(""))
        assertFalse(VideoVisibility.isHiddenPath("/"))
        assertFalse(VideoVisibility.isHiddenPath("Movies/"))
        assertFalse(VideoVisibility.isHiddenPath("Movies/secret/"))
        assertFalse(VideoVisibility.isHiddenPath("Download/zenkit-files-demo/"))
        // 仅当前目录 / 上级目录占位符不算隐藏目录
        assertFalse(VideoVisibility.isHiddenPath("./Movies/"))
        assertFalse(VideoVisibility.isHiddenPath("Movies/../Download/"))
        assertFalse(VideoVisibility.isHiddenPath("."))
        assertFalse(VideoVisibility.isHiddenPath(".."))
    }

    @Test
    fun filterVisibleRemovesHiddenAndKeepsOrder() {
        val videos = listOf(
            VideoItem(id = 1L, displayName = "a.mp4", title = "a", mimeType = "video/mp4", dateAddedSec = 10L, dateModifiedSec = 10L, sizeBytes = 1L, width = 1, height = 1, durationMs = 1_000L, bucketId = 1L, bucketName = "Movies", relativePath = "Movies/"),
            VideoItem(id = 2L, displayName = "b.mp4", title = "b", mimeType = "video/mp4", dateAddedSec = 20L, dateModifiedSec = 20L, sizeBytes = 1L, width = 1, height = 1, durationMs = 1_000L, bucketId = 1L, bucketName = ".hidden", relativePath = "Movies/.hidden/"),
            VideoItem(id = 3L, displayName = "c.mp4", title = "c", mimeType = "video/mp4", dateAddedSec = 30L, dateModifiedSec = 30L, sizeBytes = 1L, width = 1, height = 1, durationMs = 1_000L, bucketId = 2L, bucketName = "Download", relativePath = "Download/"),
        )
        assertEquals(listOf(1L, 3L), VideoVisibility.filterVisible(videos).map { it.id })
        assertTrue(VideoVisibility.filterVisible(emptyList()).isEmpty())
    }

    @Test
    fun hiddenPathEdgeCasesAndAllVisibleListReturnedAsIs() {
        assertTrue(VideoVisibility.isHiddenPath("Movies/.hidden"))
        assertTrue(VideoVisibility.isHiddenPath("..hidden/"))
        assertTrue(VideoVisibility.isHiddenPath(".../"))
        assertFalse(VideoVisibility.isHiddenPath("./.."))
        assertFalse(VideoVisibility.isHiddenPath("Movies/./Download/"))
        assertFalse(VideoVisibility.isHiddenPath("   "))

        val visible = listOf(
            VideoItem(id = 1L, displayName = "a.mp4", title = "a", mimeType = "video/mp4", dateAddedSec = 10L, dateModifiedSec = 10L, sizeBytes = 1L, width = 1, height = 1, durationMs = 1_000L, bucketId = 1L, bucketName = "Movies", relativePath = "Movies/"),
            VideoItem(id = 2L, displayName = "b.mp4", title = "b", mimeType = "video/mp4", dateAddedSec = 20L, dateModifiedSec = 20L, sizeBytes = 1L, width = 1, height = 1, durationMs = 1_000L, bucketId = 2L, bucketName = "Download", relativePath = "Download/"),
        )
        assertEquals(visible, VideoVisibility.filterVisible(visible))
    }
}
