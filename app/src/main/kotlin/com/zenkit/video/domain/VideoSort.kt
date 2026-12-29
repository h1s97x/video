package com.zenkit.video.domain

/**
 * 视频库排序方式：
 * - [NEWEST] / [OLDEST]：按添加时间（全部页签下 NEWEST 仍按日期分组展示）
 * - [NAME]：按标题（不区分大小写）
 * - [LARGEST]：按文件大小从大到小
 * - [LONGEST]：按视频时长从长到短
 */
enum class VideoSort(val label: String) {
    NEWEST("最新"),
    OLDEST("最旧"),
    NAME("名称"),
    LARGEST("最大"),
    LONGEST("最长");

    /** 是否使用日期分组的时间线展示（仅默认的「最新」）。 */
    val isTimeline: Boolean get() = this == NEWEST

    companion object {
        val DEFAULT: VideoSort = NEWEST

        /** 从持久化的序号还原，非法值回退默认排序。 */
        fun fromStored(value: Int): VideoSort = entries.getOrNull(value) ?: DEFAULT
    }
}

/** 视频排序纯函数：并列时保持稳定（按添加时间倒序、id 倒序）。 */
object VideoSorter {
    fun sort(videos: List<VideoItem>, sort: VideoSort): List<VideoItem> = when (sort) {
        VideoSort.NEWEST -> videos.sortedWith(
            compareByDescending<VideoItem> { it.dateAddedSec }.thenByDescending { it.id },
        )
        VideoSort.OLDEST -> videos.sortedWith(
            compareBy<VideoItem> { it.dateAddedSec }.thenBy { it.id },
        )
        VideoSort.NAME -> videos.sortedWith(
            compareBy<VideoItem> { it.displayTitle.lowercase() }
                .thenByDescending { it.dateAddedSec }
                .thenByDescending { it.id },
        )
        VideoSort.LARGEST -> videos.sortedWith(
            compareByDescending<VideoItem> { it.sizeBytes }
                .thenByDescending { it.dateAddedSec }
                .thenByDescending { it.id },
        )
        VideoSort.LONGEST -> videos.sortedWith(
            compareByDescending<VideoItem> { it.durationMs }
                .thenByDescending { it.dateAddedSec }
                .thenByDescending { it.id },
        )
    }
}
