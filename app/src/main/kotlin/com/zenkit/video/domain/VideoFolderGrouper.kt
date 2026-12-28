package com.zenkit.video.domain

/** 按目录（MediaStore bucket）聚合出的文件夹。 */
data class VideoFolder(
    val key: Long,
    val rawName: String,
    val name: String,
    val path: String,
    val count: Int,
    val totalSizeBytes: Long,
    val totalDurationMs: Long,
    val latestDateAddedSec: Long,
    val cover: VideoItem,
)

/** 把视频按目录聚合：目录按最新视频时间倒序，目录内视频按时间倒序，封面取最新一条。 */
object VideoFolderGrouper {
    fun folderKey(item: VideoItem): Long =
        if (item.bucketId > 0L) item.bucketId else -(item.relativePath.trim('/').lowercase().hashCode().toLong())

    fun group(items: List<VideoItem>): List<VideoFolder> {
        if (items.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Long, MutableList<VideoItem>>()
        for (item in VideoTimeline.sortNewestFirst(items)) {
            grouped.getOrPut(folderKey(item)) { ArrayList() }.add(item)
        }
        return grouped.map { (key, list) ->
            val cover = list.first()
            val path = VideoFormatter.displayPath(cover.relativePath)
            val rawName = cover.bucketName.trim().ifBlank {
                cover.relativePath.trimEnd('/').substringAfterLast('/')
            }
            VideoFolder(
                key = key,
                rawName = rawName,
                name = VideoFolderLabels.displayName(rawName),
                path = path,
                count = list.size,
                totalSizeBytes = list.sumOf { it.sizeBytes },
                totalDurationMs = list.sumOf { it.durationMs },
                latestDateAddedSec = cover.dateAddedSec,
                cover = cover,
            )
        }.sortedWith(
            compareByDescending<VideoFolder> { it.latestDateAddedSec }
                .thenByDescending { it.count }
                .thenBy { it.name },
        )
    }

    /** 某个目录下的视频（按时间倒序）。 */
    fun videosIn(items: List<VideoItem>, folderKey: Long): List<VideoItem> =
        VideoTimeline.sortNewestFirst(items.filter { folderKey(it) == folderKey })
}
