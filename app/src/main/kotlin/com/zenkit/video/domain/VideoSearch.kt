package com.zenkit.video.domain

/**
 * 视频搜索：按空格（含全角空格）拆分为多个关键词，全部命中才算匹配。
 * 匹配范围：标题、文件名、目录中文名、原始目录名、相对路径；不区分大小写。
 */
object VideoSearch {
    fun keywords(query: String): List<String> =
        query.trim().split(WHITESPACE).map { it.lowercase() }.filter { it.isNotEmpty() }

    fun filter(items: List<VideoItem>, query: String): List<VideoItem> {
        val words = keywords(query)
        if (words.isEmpty()) return items
        return items.filter { matches(it, words) }
    }

    fun matches(item: VideoItem, words: List<String>): Boolean {
        if (words.isEmpty()) return true
        val haystack = buildString {
            append(item.displayTitle).append('\n')
            append(item.displayName).append('\n')
            append(item.folderLabel).append('\n')
            append(item.bucketName).append('\n')
            append(item.relativePath)
        }.lowercase()
        return words.all { haystack.contains(it) }
    }

    fun filterFolders(folders: List<VideoFolder>, query: String): List<VideoFolder> {
        val words = keywords(query)
        if (words.isEmpty()) return folders
        return folders.filter { folder ->
            val haystack = "${folder.name}\n${folder.rawName}\n${folder.path}".lowercase()
            words.all { haystack.contains(it) }
        }
    }

    fun filterByTitle(items: List<VideoItem>, query: String): List<VideoItem> {
        val words = keywords(query)
        if (words.isEmpty()) return items
        return items.filter { item ->
            val haystack = "${item.displayTitle}\n${item.displayName}\n${item.folderLabel}".lowercase()
            words.all { haystack.contains(it) }
        }
    }

    private val WHITESPACE = Regex("[\\s\\u3000]+")
}
