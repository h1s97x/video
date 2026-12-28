package com.zenkit.video.domain

/**
 * 一条本地视频记录，对应 MediaStore.Video 中的一行。
 * 纯 Kotlin 数据类，不依赖 Android，便于 JVM 单测。
 */
data class VideoItem(
    val id: Long,
    val displayName: String,
    val title: String,
    val mimeType: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
) {
    /** 对应的 MediaStore content URI，用于缩略图与播放。 */
    val contentUri: String
        get() = "content://media/external/video/media/$id"

    /** 面向用户的标题：标题为空时退回文件名，再退回占位文案。 */
    val displayTitle: String
        get() = title.trim().ifBlank { VideoTitles.fromDisplayName(displayName) }

    /** 所属目录的中文名（常见英文目录名做映射，未命中的保留原名）。 */
    val folderLabel: String
        get() = VideoFolderLabels.displayName(bucketName.ifBlank { relativePath.trimEnd('/').substringAfterLast('/') })

    /** 宽高比，宽高未知时按 16:9 处理。 */
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else DEFAULT_ASPECT

    companion object {
        const val DEFAULT_ASPECT = 16f / 9f
    }
}

/** 由文件名推导展示标题：去掉扩展名与首尾空白。 */
object VideoTitles {
    const val UNTITLED = "未命名视频"

    fun fromDisplayName(displayName: String?): String {
        val name = displayName?.trim().orEmpty()
        if (name.isEmpty()) return UNTITLED
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        return base.trim().ifEmpty { UNTITLED }
    }
}
