package com.zenkit.video.domain.playback

/**
 * 播放历史的纯文本快照编解码（带版本号），存进 SharedPreferences。
 * 每行一条：`videoId|positionMs|durationMs|playedAtMs|title`，标题里的 `\`、`|`、换行会被转义。
 * 版本不匹配或行损坏时跳过该行，不影响其余记录。
 */
object HistoryCodec {
    const val VERSION_HEADER = "video-history-v1"
    private const val FIELD_SEPARATOR = '|'
    private const val FIELD_COUNT = 5

    fun encode(entries: List<HistoryEntry>): String {
        val sb = StringBuilder(VERSION_HEADER)
        for (entry in entries) {
            if (entry.videoId <= 0L) continue
            sb.append('\n')
            sb.append(entry.videoId).append(FIELD_SEPARATOR)
            sb.append(entry.positionMs.coerceAtLeast(0L)).append(FIELD_SEPARATOR)
            sb.append(entry.durationMs.coerceAtLeast(0L)).append(FIELD_SEPARATOR)
            sb.append(entry.playedAtMs.coerceAtLeast(0L)).append(FIELD_SEPARATOR)
            sb.append(escape(entry.title))
        }
        return sb.toString()
    }

    fun decode(text: String?): List<HistoryEntry> {
        if (text.isNullOrBlank()) return emptyList()
        val lines = text.split('\n').map { it.trimEnd('\r') }
        if (lines.firstOrNull()?.trim() != VERSION_HEADER) return emptyList()
        val result = ArrayList<HistoryEntry>()
        val seen = HashSet<Long>()
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val entry = parseLine(line) ?: continue
            if (!seen.add(entry.videoId)) continue
            result += entry
            if (result.size >= PlaybackHistory.MAX_ENTRIES) break
        }
        return result
    }

    private fun parseLine(line: String): HistoryEntry? {
        val parts = line.split(FIELD_SEPARATOR)
        if (parts.size < FIELD_COUNT) return null
        val videoId = parts[0].toLongOrNull() ?: return null
        if (videoId <= 0L) return null
        val positionMs = parts[1].toLongOrNull()?.coerceAtLeast(0L) ?: return null
        val durationMs = parts[2].toLongOrNull()?.coerceAtLeast(0L) ?: return null
        val playedAtMs = parts[3].toLongOrNull()?.coerceAtLeast(0L) ?: return null
        // 标题里转义后的 `|` 不会出现在未转义位置，剩余字段原样拼回以防将来扩展。
        val rawTitle = parts.subList(4, parts.size).joinToString(FIELD_SEPARATOR.toString())
        return HistoryEntry(
            videoId = videoId,
            title = unescape(rawTitle),
            positionMs = positionMs,
            durationMs = durationMs,
            playedAtMs = playedAtMs,
        )
    }

    private fun escape(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '|' -> sb.append("\\p")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescape(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    '\\' -> { sb.append('\\'); i += 2 }
                    'p' -> { sb.append('|'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    else -> { sb.append(ch); i += 1 }
                }
            } else {
                sb.append(ch)
                i += 1
            }
        }
        return sb.toString()
    }
}
