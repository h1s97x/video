package com.zenkit.video.domain.playback

/**
 * 一条播放记录：记住每个视频看到哪里、什么时候看的。
 * `positionMs` 为上一次记录的播放位置；看完时保存为总时长（续播策略会视为从头开始）。
 */
data class HistoryEntry(
    val videoId: Long,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val playedAtMs: Long,
) {
    val fraction: Float get() = ResumePolicy.fraction(positionMs, durationMs)
    val percent: Int get() = ResumePolicy.percent(positionMs, durationMs)
    val finished: Boolean get() = ResumePolicy.isFinished(positionMs, durationMs)

    /** 是否存在有效的续播位置（≥3 秒且未接近结尾）。 */
    val hasResumeProgress: Boolean get() = ResumePolicy.resumePosition(positionMs, durationMs) > 0L
}

/** 断点续播与观看进度规则。 */
object ResumePolicy {
    /** 少于 3 秒的进度不续播，直接从片头开始。 */
    const val MIN_RESUME_MS = 3_000L

    /** 距离结尾不足 5 秒视为已看完，再次打开从头播放。 */
    const val END_MARGIN_MS = 5_000L

    fun resumePosition(savedMs: Long, durationMs: Long): Long {
        if (savedMs < MIN_RESUME_MS) return 0L
        if (durationMs > 0L && savedMs >= durationMs - END_MARGIN_MS) return 0L
        return savedMs.coerceAtLeast(0L)
    }

    fun isFinished(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0L && positionMs >= durationMs - END_MARGIN_MS

    fun clampPosition(positionMs: Long, durationMs: Long): Long {
        val pos = positionMs.coerceAtLeast(0L)
        return if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
    }

    fun fraction(positionMs: Long, durationMs: Long): Float =
        if (durationMs <= 0L) 0f else clampPosition(positionMs, durationMs).toFloat() / durationMs.toFloat()

    fun percent(positionMs: Long, durationMs: Long): Int {
        if (durationMs <= 0L) return 0
        return Math.round(fraction(positionMs, durationMs) * 100f).coerceIn(0, 100)
    }
}

/** 最近播放列表维护：新记录置顶、同 id 去重、最多保留 [MAX_ENTRIES] 条。 */
object PlaybackHistory {
    const val MAX_ENTRIES = 30

    fun record(entries: List<HistoryEntry>, entry: HistoryEntry): List<HistoryEntry> {
        if (entry.videoId <= 0L) return entries
        val rest = entries.filterNot { it.videoId == entry.videoId }
        return (listOf(entry) + rest).take(MAX_ENTRIES)
    }

    fun remove(entries: List<HistoryEntry>, videoId: Long): List<HistoryEntry> =
        entries.filterNot { it.videoId == videoId }

    fun find(entries: List<HistoryEntry>, videoId: Long): HistoryEntry? =
        entries.firstOrNull { it.videoId == videoId }

    /** 按最近播放时间倒序（编码 / 解码后不依赖存储顺序）。 */
    fun sortRecent(entries: List<HistoryEntry>): List<HistoryEntry> =
        entries.sortedWith(compareByDescending<HistoryEntry> { it.playedAtMs }.thenByDescending { it.videoId })
}
