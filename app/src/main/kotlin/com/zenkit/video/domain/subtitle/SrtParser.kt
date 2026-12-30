package com.zenkit.video.domain.subtitle

/**
 * SRT 字幕解析器。
 * 兼容 `,` 与 `.` 毫秒分隔符、可选的 `MM:SS` 短时间、BOM、CRLF / CR 换行；
 * 也兼容漏写块间空行的字幕块（遇到「下一条时间行」或「纯数字序号 + 时间行」即结束当前块）；
 * 去掉 `<i>`、`<font ...>`、`{\an8}` 这类样式标记，但会识别块内的 `{\anN}` 对齐与 `<b>` / `<i>` 粗斜体作为整条样式；
 * 时间倒挂、时间溢出或空文本的块直接跳过。
 */
object SrtParser {
    private val TIME_PATTERN = Regex("""(?:(\d+):)?(\d{1,2}):(\d{1,2})[,.](\d{1,3})""")
    private val TAG_PATTERN = Regex("""<[^>]+>|\{[^}]*\}""")
    private val AN_TAG_PATTERN = Regex("""\\an(\d)""")
    private val BOLD_TAG_PATTERN = Regex("""</?b>""", RegexOption.IGNORE_CASE)
    private val ITALIC_TAG_PATTERN = Regex("""</?i>""", RegexOption.IGNORE_CASE)
    private const val MAX_HOURS = (Long.MAX_VALUE - 3_599_999L) / 3_600_000L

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
            val rawLines = ArrayList<String>()
            while (i < lines.size && lines[i].isNotBlank()) {
                if (startsNextCue(lines, i)) break
                rawLines.add(lines[i])
                i++
            }
            val textLines = rawLines.map(::cleanLine).filter { it.isNotEmpty() }
            if (textLines.isEmpty()) continue
            val (startMs, endMs) = times
            if (endMs <= startMs) continue
            val joined = rawLines.joinToString("\n")
            val alignment = AN_TAG_PATTERN.findAll(joined).lastOrNull()
                ?.groupValues?.get(1)?.toIntOrNull()
                ?.let(SubtitleAlignment::fromAssAn)
                ?: SubtitleAlignment.DEFAULT
            cues.add(
                SubtitleCue(
                    startMs = startMs,
                    endMs = endMs,
                    lines = textLines,
                    alignment = alignment,
                    bold = BOLD_TAG_PATTERN.containsMatchIn(joined),
                    italic = ITALIC_TAG_PATTERN.containsMatchIn(joined),
                ),
            )
        }
        return cues.sortedBy { it.startMs }
    }

    /** 当前行是否是下一条字幕的开头（时间行，或「纯数字序号 + 下一行时间行」），用于没有空行分隔的块。 */
    private fun startsNextCue(lines: List<String>, index: Int): Boolean {
        val line = lines[index]
        if (line.contains("-->")) return parseArrowLine(line) != null
        val trimmed = line.trim()
        if (trimmed.isEmpty() || !trimmed.all { it.isDigit() }) return false
        if (index + 1 >= lines.size || !lines[index + 1].contains("-->")) return false
        return parseArrowLine(lines[index + 1]) != null
    }

    /** 解析 `00:01:02,500 --> 00:01:05,000` 这样的时间行；格式错误返回 null。 */
    fun parseArrowLine(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size < 2) return null
        val start = parseTimestamp(parts[0]) ?: return null
        val end = parseTimestamp(parts[1]) ?: return null
        return start to end
    }

    /** 解析 `HH:MM:SS,mmm`、`HH:MM:SS.mmm` 或 `MM:SS,mmm`；返回毫秒，格式错误或小时数溢出返回 null。 */
    fun parseTimestamp(text: String): Long? {
        val match = TIME_PATTERN.find(text.trim()) ?: return null
        val hours = match.groupValues[1].let { if (it.isEmpty()) 0L else it.toLongOrNull() ?: return null }
        val minutes = match.groupValues[2].toLongOrNull() ?: return null
        val seconds = match.groupValues[3].toLongOrNull() ?: return null
        val millisText = match.groupValues[4].padEnd(3, '0')
        val millis = millisText.toLongOrNull() ?: return null
        if (minutes >= 60 || seconds >= 60) return null
        if (hours > MAX_HOURS) return null
        return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
    }

    private fun cleanLine(raw: String): String =
        raw.replace(TAG_PATTERN, "").trim()
}
