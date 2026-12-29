package com.zenkit.video.domain

import com.zenkit.video.sampleVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoSearchTest {

    private val items = listOf(
        sampleVideo(1, title = "海边日落", bucketId = 100L, bucketName = "Camera", relativePath = "DCIM/Camera/"),
        sampleVideo(2, title = "Python 教程 01", bucketId = 200L, bucketName = "Download", relativePath = "Download/"),
        sampleVideo(3, title = "旅行 Vlog", displayName = "Trip_Vlog.mov", bucketId = 300L, bucketName = "Movies", relativePath = "Movies/"),
    )

    @Test
    fun blankQueryReturnsEverything() {
        assertEquals(items, VideoSearch.filter(items, ""))
        assertEquals(items, VideoSearch.filter(items, "   "))
        assertEquals(items, VideoSearch.filter(items, "\u3000"))
        assertTrue(VideoSearch.keywords("  ").isEmpty())
    }

    @Test
    fun singleKeywordMatchesTitleCaseInsensitive() {
        assertEquals(listOf(2L), VideoSearch.filter(items, "python").map { it.id })
        assertEquals(listOf(1L), VideoSearch.filter(items, "日落").map { it.id })
    }

    @Test
    fun multipleKeywordsUseAndSemantics() {
        assertEquals(listOf(2L), VideoSearch.filter(items, "python 教程").map { it.id })
        assertTrue(VideoSearch.filter(items, "python 日落").isEmpty())
        assertEquals(listOf(3L), VideoSearch.filter(items, "旅行 vlog").map { it.id })
    }

    @Test
    fun matchesFolderLabelFileNameAndPath() {
        assertEquals(listOf(3L), VideoSearch.filter(items, "电影").map { it.id }, "目录中文名可命中")
        assertEquals(listOf(3L), VideoSearch.filter(items, "trip_vlog").map { it.id }, "文件名可命中")
        assertEquals(listOf(1L), VideoSearch.filter(items, "dcim").map { it.id }, "相对路径可命中")
        assertEquals(listOf(2L), VideoSearch.filter(items, "\u3000下载").map { it.id }, "全角空格分隔")
    }

    @Test
    fun filterFoldersMatchesNameAndPath() {
        val folders = VideoFolderGrouper.group(items)
        assertEquals(listOf("下载"), VideoSearch.filterFolders(folders, "download").map { it.name })
        assertEquals(listOf("电影"), VideoSearch.filterFolders(folders, "电影").map { it.name })
        assertEquals(folders, VideoSearch.filterFolders(folders, ""))
        assertTrue(VideoSearch.filterFolders(folders, "不存在").isEmpty())
    }

    @Test
    fun filterByTitleOnlyLooksAtTitleFileNameAndFolder() {
        assertEquals(listOf(3L), VideoSearch.filterByTitle(items, "vlog").map { it.id })
        assertTrue(VideoSearch.filterByTitle(items, "dcim").isEmpty(), "最近播放只按标题 / 文件名 / 目录名筛选")
    }

    @Test
    fun keywordsSplitOnTabsNewlinesAndFullWidthSpaces() {
        assertEquals(listOf("a", "b", "c"), VideoSearch.keywords(" A\tB\nC\u3000"))
        assertEquals(listOf("python", "教程"), VideoSearch.keywords("  python   教程  "))
    }

    @Test
    fun filterHandlesEmptyListAndExtraWhitespace() {
        assertTrue(VideoSearch.filter(emptyList(), "x").isEmpty())
        assertEquals(listOf(2L), VideoSearch.filter(items, "   python    教程  ").map { it.id })
        assertTrue(VideoSearch.filterByTitle(emptyList(), "x").isEmpty())
    }

    @Test
    fun filterFoldersRequiresAllKeywordsInSameFolder() {
        val folders = VideoFolderGrouper.group(items)
        assertEquals(listOf("下载"), VideoSearch.filterFolders(folders, "download 下载").map { it.name })
        assertTrue(VideoSearch.filterFolders(folders, "download camera").isEmpty())
        assertTrue(VideoSearch.filterFolders(folders, "   ").size == folders.size)
    }

    @Test
    fun filterByTitleMatchesFileNameAndFolderLabelForUntitledVideo() {
        val extra = listOf(
            sampleVideo(4, title = "", displayName = "Trip_2026.mov", bucketName = "Download", relativePath = "Download/"),
        )
        assertEquals(listOf(4L), VideoSearch.filterByTitle(extra, "trip").map { it.id })
        assertEquals(listOf(4L), VideoSearch.filterByTitle(extra, "下载").map { it.id })
        assertEquals(listOf(4L), VideoSearch.filterByTitle(extra, "trip_2026.mov").map { it.id })
    }
}
