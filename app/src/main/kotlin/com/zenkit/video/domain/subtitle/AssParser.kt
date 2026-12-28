package com.zenkit.video.domain.subtitle

/**
 * ASS / SSA（`.ass` / `.ssa`）字幕解析器（只取文本与时间，忽略样式）。
 * - 只解析 `[Events]` 段：按 `Format:` 行确定列顺序（缺省用标准 10 列），读取 `Dialogue:` 行，跳过 `Comment:`
 * - 时间格式 `H:MM:SS.cc`（厘秒），也兼容 `.mmm`
 * - 去掉 `{...}` 覆盖标签；`\N` / `\n` 转为换行，`\h` 转为空格；去掉残留的 `<...>` 标签
 * - 时间倒挂或文本为空的对话跳过，结果按起始时间排序
 */
object AssParser {
    private val DEFAULT_COLUMNS = listOf(
        "layer", "start", "end", "style", "name", "marginl", "marginr", "marginv", "effect", "text",
    )
    private val OVERRIDE_PATTERN = Regex("""\{[^}]*\}""")
    private val HTML_TAG_PATTERN = Regex("""<[^>]+>""")

    fun parse(content: String): List<SubtitleCue> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val cues = ArrayList<SubtitleCue>()
        var inEvents = false
        var columns = DEFAULT_COLUMNS
        for (rawLine in normalized.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("[")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                if (inEvents) columns = DEFAULT_COLUMNS
                continue
            }
            if (!inEvents) continue
            val lower = line.lowercase()
            when {
                lower.startsWith("format:") -> {
                    val parsed = line.substringAfter(':').split(',').map { it.trim().lowercase() }
                    if ("start" in parsed && "end" in parsed && "text" in parsed) columns = parsed
                }
                lower.startsWith("dialogue:") -> parseDialogue(line, columns)?.let { cues.add(it) }
                else -> Unit // Comment: 与未知行忽略
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseDialogue(line: String, columns: List<String>): SubtitleCue? {
        val body = line.substringAfter(':').trimStart()
        val parts = body.split(",", limit = columns.size)
        if (parts.size < columns.size) return null
        val startIndex = columns.indexOf("start")
        val endIndex = columns.indexOf("end")
        val textIndex = columns.indexOf("text")
        if (startIndex < 0 || endIndex < 0 || textIndex < 0) return null
        val startMs = parseTimestamp(parts[startIndex]) ?: return null
        val endMs = parseTimestamp(parts[endIndex]) ?: return null
        if (endMs <= startMs) return null
        val textLines = cleanText(parts[textIndex])
        if (textLines.isEmpty()) return null
        return SubtitleCue(startMs, endMs, textLines)
    }

    /** 解析 `0:00:01.20` 这类 ASS 时间；失败返回 null。 */
    fun parseTimestamp(text: String): Long? = SubtitleTime.parse(text)

    private fun cleanText(raw: String): List<String> {
        val cleaned = raw
            .replace(OVERRIDE_PATTERN, "")
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .replace("\\h", " ")
            .replace(HTML_TAG_PATTERN, "")
        return cleaned.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }
}
