package com.zenkit.video.domain.subtitle

/**
 * 按时间查找当前应显示的字幕（二分查找，O(log n)）。
 * 时间区间左闭右开；若字幕时间重叠，以较晚开始的一条为准。
 */
class SubtitleTrack(val cues: List<SubtitleCue>) {
    val size: Int get() = cues.size
    val isEmpty: Boolean get() = cues.isEmpty()

    /**
     * 按播放位置取字幕；[offsetMs] 为正表示字幕整体延后（查询时用 `positionMs - offsetMs`）。
     */
    fun cueAt(positionMs: Long, offsetMs: Long = 0L): SubtitleCue? {
        val adjusted = positionMs - offsetMs
        if (cues.isEmpty() || adjusted < 0L) return null
        // 找最后一个 startMs <= adjusted 的条目
        var low = 0
        var high = cues.size - 1
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startMs <= adjusted) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidate < 0) return null
        val cue = cues[candidate]
        return if (adjusted < cue.endMs) cue else null
    }

    companion object {
        val EMPTY = SubtitleTrack(emptyList())
    }
}
