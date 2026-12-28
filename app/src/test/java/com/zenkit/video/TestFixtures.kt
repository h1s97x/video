package com.zenkit.video

import com.zenkit.video.domain.VideoItem

/** 测试用视频夹具：未显式指定的字段都有合理默认值。 */
fun sampleVideo(
    id: Long,
    displayName: String = "视频$id.mp4",
    title: String = "视频$id",
    mimeType: String = "video/mp4",
    dateAddedSec: Long = 1_700_000_000L + id,
    dateModifiedSec: Long = dateAddedSec,
    sizeBytes: Long = 10_000_000L + id,
    width: Int = 1920,
    height: Int = 1080,
    durationMs: Long = 60_000L,
    bucketId: Long = 100L,
    bucketName: String = "Camera",
    relativePath: String = "DCIM/Camera/",
): VideoItem = VideoItem(
    id = id,
    displayName = displayName,
    title = title,
    mimeType = mimeType,
    dateAddedSec = dateAddedSec,
    dateModifiedSec = dateModifiedSec,
    sizeBytes = sizeBytes,
    width = width,
    height = height,
    durationMs = durationMs,
    bucketId = bucketId,
    bucketName = bucketName,
    relativePath = relativePath,
)
