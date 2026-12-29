package com.zenkit.video.data

import java.io.File

/**
 * 缩略图磁盘 LRU 缓存（纯 Kotlin 文件操作，不依赖 Android，便于 JVM 单测）：
 * - 每个视频一个 `<id>.thumb` 文件，写入先落到临时文件再重命名，避免半截文件
 * - 读取时刷新文件修改时间作为「最近使用」时间
 * - 写入后超出字节上限或文件数上限时，从最久未使用的文件开始删除
 * - 所有 IO 异常都吞掉，缓存失败不影响实时解码
 */
class ThumbnailDiskCache(
    private val dir: File,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    fun fileFor(id: Long): File = File(dir, "$id$SUFFIX")

    fun read(id: Long): ByteArray? {
        if (id <= 0L) return null
        val file = fileFor(id)
        return runCatching {
            if (!file.isFile) return null
            val bytes = file.readBytes()
            file.setLastModified(System.currentTimeMillis())
            bytes
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun write(id: Long, bytes: ByteArray) {
        if (id <= 0L || bytes.isEmpty()) return
        runCatching {
            if (!dir.isDirectory && !dir.mkdirs()) return
            val file = fileFor(id)
            val tmp = File(dir, "$id$TMP_SUFFIX")
            tmp.writeBytes(bytes)
            val moved = tmp.renameTo(file) || run {
                file.delete()
                tmp.renameTo(file)
            }
            if (!moved) {
                tmp.delete()
                return
            }
            file.setLastModified(System.currentTimeMillis())
            trim(keep = file)
        }
    }

    fun remove(id: Long) {
        if (id <= 0L) return
        runCatching { fileFor(id).delete() }
    }

    fun clear() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    fun sizeBytes(): Long = runCatching {
        dir.listFiles { file -> file.isFile && file.name.endsWith(SUFFIX) }?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)

    private fun trim(keep: File) {
        val files = dir.listFiles { file -> file.isFile && file.name.endsWith(SUFFIX) }?.toMutableList() ?: return
        var totalBytes = files.sumOf { it.length() }
        var totalCount = files.size
        if (totalBytes <= maxBytes && totalCount <= maxEntries) return
        val oldestFirst = files.sortedBy { it.lastModified() }
        for (file in oldestFirst) {
            if (totalBytes <= maxBytes && totalCount <= maxEntries) break
            if (file == keep) continue
            val length = file.length()
            if (file.delete()) {
                totalBytes -= length
                totalCount--
            }
        }
    }

    companion object {
        const val SUFFIX = ".thumb"
        const val TMP_SUFFIX = ".tmp"
        const val DEFAULT_MAX_BYTES = 64L * 1024 * 1024
        const val DEFAULT_MAX_ENTRIES = 500
    }
}
