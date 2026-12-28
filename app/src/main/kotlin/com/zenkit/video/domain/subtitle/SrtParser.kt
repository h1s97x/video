package com.zenkit.video.domain.subtitle

/**
 * SRT 字幕解析器。
 * 兼容 `,` 与 `.` 毫秒分隔符、可选的 `MM:SS` 短时间、BOM、CRLF / CR 换行；
 * 去掉 `<i>`、`<font ...>`、`{\an8}` 这类样式标记；时间倒挂或空文本的块直接跳过。
 */
object SrtParser {
    private val TIME_PATTERN = Regex("""(?:(\d+):)?(\d{1,2}):(\d{1,2})[,.](\d{1,3})""")
    private val TAG_PATTERN = Regex("""<[^>]+>|\{[^}]*\}""")

    fun parse(content: String): List<SubtitleCue> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val cues = ArrayList<SubtitleCue>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (!line.contains("-->")) {
                i++
                continue
            }
            val times = parseArrowLine(line)
            i++
            if (times == null) continue
            val textLines = ArrayList<String>()
            while (i < lines.size && lines[i].isNotBlank()) {
                val cleaned = cleanLine(lines[i])
                if (cleaned.isNotEmpty()) textLines.add(cleaned)
                i++
            }
            if (textLines.isEmpty()) continue
            val (startMs, endMs) = times
            if (endMs <= startMs) continue
            cues.add(SubtitleCue(startMs, endMs, textLines))
        }
        return cues.sortedBy { it.startMs }
    }

    /** 解析 `00:01:02,500 --> 00:01:05,000` 这样的时间行；格式错误返回 null。 */
    fun parseArrowLine(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size < 2) return null
        val start = parseTimestamp(parts[0]) ?: return null
        val end = parseTimestamp(parts[1]) ?: return null
        return start to end
    }

    /** 解析 `HH:MM:SS,mmm`、`HH:MM:SS.mmm` 或 `MM:SS,mmm`；返回毫秒，格式错误返回 null。 */
    fun parseTimestamp(text: String): Long? {
        val match = TIME_PATTERN.find(text.trim()) ?: return null
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: return null
        val seconds = match.groupValues[3].toLongOrNull() ?: return null
        val millisText = match.groupValues[4].padEnd(3, '0')
        val millis = millisText.toLongOrNull() ?: return null
        if (minutes >= 60 || seconds >= 60) return null
        return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
    }

    private fun cleanLine(raw: String): String =
        raw.replace(TAG_PATTERN, "").trim()
}
