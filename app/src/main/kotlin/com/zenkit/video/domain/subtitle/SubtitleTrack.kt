package com.zenkit.video.domain.subtitle

/**
 * 按时间查找当前应显示的字幕（主查找为二分，O(log n)）。
 * 时间区间左闭右开；若字幕时间重叠，以较晚开始的一条为准；
 * 较晚开始的一条先结束时，回退到更早但仍覆盖当前位置的字幕（常见于时间轴有重叠的外挂字幕）。
 */
class SubtitleTrack(val cues: List<SubtitleCue>) {
    /** 前缀最大结束时间：快速判断「前 i 条里是否有任何一条还没结束」。 */
    private val maxEndPrefix: LongArray = LongArray(cues.size).also { prefix ->
        var maxEnd = Long.MIN_VALUE
        for (i in cues.indices) {
            if (cues[i].endMs > maxEnd) maxEnd = cues[i].endMs
            prefix[i] = maxEnd
        }
    }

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
        if (adjusted < cues[candidate].endMs) return cues[candidate]
        // 较晚开始的字幕已结束：前缀最大结束时间不超过当前位置说明更早的也全部结束
        if (maxEndPrefix[candidate] <= adjusted) return null
        var index = candidate - 1
        while (index >= 0 && maxEndPrefix[index] > adjusted) {
            val cue = cues[index]
            if (adjusted >= cue.startMs && adjusted < cue.endMs) return cue
            index--
        }
        return null
    }

    companion object {
        val EMPTY = SubtitleTrack(emptyList())
    }
}
