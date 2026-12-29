package com.zenkit.video.domain

/**
 * 视频库可见性规则：过滤位于隐藏目录（任一路径段以 `.` 开头，如 `Movies/.private/`）中的视频。
 * 纯 Kotlin 实现，便于 JVM 单测。
 */
object VideoVisibility {

    /**
     * [relativePath] 中是否包含隐藏目录段。
     * 忽略空段、当前目录 `.` 与上级目录 `..`，避免把相对路径占位符误判为隐藏目录。
     */
    fun isHiddenPath(relativePath: String): Boolean {
        if (relativePath.isBlank()) return false
        return relativePath.split('/').any { segment ->
            segment.startsWith(".") && segment != "." && segment != ".."
        }
    }

    /** 过滤掉位于隐藏目录中的视频，保持原有顺序。 */
    fun filterVisible(videos: List<VideoItem>): List<VideoItem> {
        if (videos.isEmpty()) return videos
        return videos.filterNot { isHiddenPath(it.relativePath) }
    }
}
