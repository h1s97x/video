package com.zenkit.video.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 视频信息展示格式化：时长、大小、清晰度、进度、日期与路径。 */
object VideoFormatter {
    private val sizeUnits = arrayOf("B", "KB", "MB", "GB", "TB")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)

    fun formatDuration(durationMs: Long): String {
        val totalSec = if (durationMs <= 0L) 0L else durationMs / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < sizeUnits.lastIndex) {
            value /= 1024.0
            unit++
        }
        val rounded = roundedSize(value)
        val (text, shownUnit) = if (rounded >= 1024.0 && unit < sizeUnits.lastIndex) {
            // 例如 1023.99 KB 四舍五入后进位为「1 MB」，避免出现「1024 KB」
            roundedSize(rounded / 1024.0) to unit + 1
        } else {
            rounded to unit
        }
        val label = if (text == Math.floor(text)) {
            text.toLong().toString()
        } else {
            text.toString()
        }
        return "$label ${sizeUnits[shownUnit]}"
    }

    private fun roundedSize(value: Double): Double = Math.round(value * 10.0) / 10.0

    /** 由像素宽高估算清晰度档位：4K / 2K / 1080P / 720P / 480P / 标清；未知返回空串。 */
    fun formatResolution(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return ""
        val shortSide = minOf(width, height)
        val longSide = maxOf(width, height)
        return when {
            longSide >= 3800 && shortSide >= 2100 -> "4K"
            shortSide >= 1440 -> "2K"
            shortSide >= 1080 -> "1080P"
            shortSide >= 720 -> "720P"
            shortSide >= 480 -> "480P"
            else -> "标清"
        }
    }

    /** 列表副标题：「1080P · 128 MB」，清晰度未知时只显示大小。 */
    fun formatMeta(video: VideoItem): String {
        val resolution = formatResolution(video.width, video.height)
        val size = formatSize(video.sizeBytes)
        return if (resolution.isBlank()) size else "$resolution · $size"
    }

    /** 播放进度文案：「1:23 / 10:00」，位置与时长都会夹紧到合法区间。 */
    fun formatProgress(positionMs: Long, durationMs: Long): String {
        val duration = durationMs.coerceAtLeast(0L)
        val position = positionMs.coerceIn(0L, if (duration > 0L) duration else positionMs.coerceAtLeast(0L))
        return "${formatDuration(position)} / ${formatDuration(duration)}"
    }

    /** 文件夹汇总：「12 个视频 · 1.2 GB」。 */
    fun formatFolderSummary(count: Int, sizeBytes: Long): String = "${formatCount(count)} · ${formatSize(sizeBytes)}"

    fun formatCount(count: Int): String = "$count 个视频"

    fun formatDateTime(epochSec: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        if (epochSec <= 0L) return "未知"
        return Instant.ofEpochSecond(epochSec).atZone(zone).format(dateTimeFormatter)
    }

    /** 把相对路径整理成简洁的文件夹路径，例如 `DCIM/Camera`；空白返回「内部存储」。 */
    fun displayPath(relativePath: String): String {
        val trimmed = relativePath.trim().trim('/')
        if (trimmed.isEmpty()) return "内部存储"
        return trimmed
    }
}
