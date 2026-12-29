package com.zenkit.video.data

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThumbnailDiskCacheTest {

    private val dir: File = File.createTempFile("thumb-cache-", "").let { file ->
        file.delete()
        file.mkdirs()
        file
    }

    @AfterTest
    fun cleanup() {
        dir.deleteRecursively()
    }

    @Test
    fun writeThenReadReturnsBytes() {
        val cache = ThumbnailDiskCache(dir)
        val bytes = byteArrayOf(1, 2, 3, 4)
        cache.write(7L, bytes)
        assertContentEquals(bytes, cache.read(7L))
        assertTrue(cache.fileFor(7L).exists())
        assertNull(cache.read(8L))
    }

    @Test
    fun invalidIdAndEmptyBytesAreIgnored() {
        val cache = ThumbnailDiskCache(dir)
        assertNull(cache.read(1L))
        assertNull(cache.read(0L))
        assertNull(cache.read(-5L))
        cache.write(1L, ByteArray(0))
        assertNull(cache.read(1L))
        cache.write(0L, byteArrayOf(1))
        cache.write(-1L, byteArrayOf(1))
        assertFalse(File(dir, "0.thumb").exists())
        assertFalse(File(dir, "-1.thumb").exists())
        assertEquals(0L, cache.sizeBytes())
    }

    @Test
    fun readRefreshesLastModifiedForLru() {
        val cache = ThumbnailDiskCache(dir)
        cache.write(1L, byteArrayOf(1))
        cache.write(2L, byteArrayOf(2))
        val old = 1_000_000L
        cache.fileFor(1L).setLastModified(old)
        cache.fileFor(2L).setLastModified(old + 10_000L)
        // 读取 1 后其最近访问时间变新
        assertContentEquals(byteArrayOf(1), cache.read(1L))
        assertTrue(cache.fileFor(1L).lastModified() > old + 10_000L)
    }

    @Test
    fun trimEvictsOldestWhenByteLimitExceeded() {
        val cache = ThumbnailDiskCache(dir, maxBytes = 10L, maxEntries = 100)
        cache.write(1L, ByteArray(4) { 1 })
        cache.fileFor(1L).setLastModified(1_000L)
        cache.write(2L, ByteArray(4) { 2 })
        cache.fileFor(2L).setLastModified(2_000L)
        cache.write(3L, ByteArray(4) { 3 })
        // 总大小 12 > 10，淘汰最旧的第 1 条
        assertFalse(cache.fileFor(1L).exists())
        assertTrue(cache.fileFor(2L).exists())
        assertTrue(cache.fileFor(3L).exists())
        assertEquals(8L, cache.sizeBytes())
    }

    @Test
    fun trimKeepsNewlyWrittenEntryEvenIfOversized() {
        val cache = ThumbnailDiskCache(dir, maxBytes = 4L, maxEntries = 100)
        cache.write(1L, ByteArray(8))
        assertTrue(cache.fileFor(1L).exists())
        assertEquals(8L, cache.sizeBytes())
    }

    @Test
    fun trimEvictsOldestWhenEntryLimitExceeded() {
        val cache = ThumbnailDiskCache(dir, maxBytes = 1_000L, maxEntries = 2)
        cache.write(1L, byteArrayOf(1))
        cache.fileFor(1L).setLastModified(1_000L)
        cache.write(2L, byteArrayOf(2))
        cache.fileFor(2L).setLastModified(2_000L)
        cache.write(3L, byteArrayOf(3))
        assertFalse(cache.fileFor(1L).exists())
        assertTrue(cache.fileFor(2L).exists())
        assertTrue(cache.fileFor(3L).exists())
    }

    @Test
    fun removeAndClearDeleteFiles() {
        val cache = ThumbnailDiskCache(dir)
        cache.write(1L, byteArrayOf(1))
        cache.write(2L, byteArrayOf(2))
        cache.remove(1L)
        assertNull(cache.read(1L))
        assertTrue(cache.fileFor(2L).exists())
        cache.clear()
        assertFalse(cache.fileFor(2L).exists())
        assertEquals(0L, cache.sizeBytes())
        // 对不存在目录会自动创建，对非法 id 删除无异常
        val missing = ThumbnailDiskCache(File(dir, "missing"), maxBytes = 10, maxEntries = 2)
        assertNull(missing.read(1L))
        missing.write(1L, byteArrayOf(1))
        assertContentEquals(byteArrayOf(1), missing.read(1L))
        missing.remove(99L)
        missing.clear()
        assertEquals(0L, missing.sizeBytes())
    }

    @Test
    fun overwriteReplacesBytesAndLeavesNoTempFile() {
        val cache = ThumbnailDiskCache(dir)
        cache.write(1L, byteArrayOf(1, 2, 3))
        cache.write(1L, byteArrayOf(4, 5))
        assertContentEquals(byteArrayOf(4, 5), cache.read(1L))
        assertFalse(File(dir, "1.tmp").exists())
        assertEquals(1, dir.listFiles()?.count { it.name.endsWith(".thumb") })
        assertEquals(2L, cache.sizeBytes())
    }

    @Test
    fun sizeIgnoresTempAndOtherFilesAndClearRemovesAll() {
        val cache = ThumbnailDiskCache(dir)
        cache.write(1L, byteArrayOf(1, 2))
        File(dir, "note.txt").writeBytes(ByteArray(100))
        File(dir, "9.tmp").writeBytes(ByteArray(50))
        assertEquals(2L, cache.sizeBytes())
        cache.clear()
        assertTrue(dir.listFiles().isNullOrEmpty())
    }

    @Test
    fun zeroEntryLimitKeepsOnlyNewlyWrittenEntry() {
        val cache = ThumbnailDiskCache(dir, maxBytes = 1_000L, maxEntries = 0)
        cache.write(1L, byteArrayOf(1))
        cache.fileFor(1L).setLastModified(1_000L)
        cache.write(2L, byteArrayOf(2))
        assertFalse(cache.fileFor(1L).exists())
        assertTrue(cache.fileFor(2L).exists())
    }

    @Test
    fun blockedDirectoryOrTargetDoesNotThrow() {
        // 缓存目录被普通文件占用：写入和读取都静默失败
        val blockedDir = File(dir, "not-a-dir").apply { writeText("x") }
        val blocked = ThumbnailDiskCache(blockedDir)
        blocked.write(1L, byteArrayOf(1))
        assertNull(blocked.read(1L))
        assertEquals(0L, blocked.sizeBytes())

        // 目标路径被非空目录占用：写入失败并清理临时文件，不抛异常
        val collision = File(dir, "9.thumb").apply { mkdirs() }
        File(collision, "child").writeText("x")
        val cache = ThumbnailDiskCache(dir)
        assertNull(cache.read(9L))
        cache.write(9L, byteArrayOf(9))
        assertFalse(File(dir, "9.tmp").exists())
        assertEquals(0L, cache.sizeBytes())
    }
}
