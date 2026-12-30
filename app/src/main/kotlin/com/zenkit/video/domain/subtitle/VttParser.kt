package com.zenkit.video.domain.subtitle

/**
 * WebVTT（`.vtt`）字幕解析器。
 * - 跳过 `WEBVTT` 头和 `NOTE` / `STYLE` / `REGION` 块
 * - 每个 cue 可带一行标识；时间行 `00:01.000 --> 00:04.000`（也兼容 `,` 毫秒与 `MM:SS.mmm`），时间行后的 `line:` / `align:` 等设置忽略
 * - 去掉 `<v 说话人>`、`<c.xxx>`、`<00:00:01.000>` 等内联标签，还原 `&amp;` / `&lt;` / `&gt;` / `&nbsp;`；
 *   块内出现 `<b>` / `<i>` 时整条字幕按加粗 / 斜体显示
 * - 时间倒挂或文本为空的 cue 跳过，结果按起始时间排序
 */
object VttParser {
    private val TAG_PATTERN = Regex("""<[^>]+>""")
    private val BOLD_TAG_PATTERN = Regex("""</?b>""", RegexOption.IGNORE_CASE)
    private val ITALIC_TAG_PATTERN = Regex("""</?i>""", RegexOption.IGNORE_CASE)

    fun parse(content: String): List<SubtitleCue> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val cues = ArrayList<SubtitleCue>()
        var block = ArrayList<String>()

        fun flush() {
            if (block.isEmpty()) return
            val lines = block
            block = ArrayList()
            parseBlock(lines)?.let { cues.add(it) }
        }

        val lines = normalized.split('\n')
        var headerSkipped = false
        for (line in lines) {
            if (!headerSkipped) {
                // 文件开头允许有空行；第一条非空行若是 WEBVTT 头则跳过（即使后面没有空行，也不影响第一条 cue）
                if (line.isBlank()) continue
                headerSkipped = true
                if (line.trimStart().startsWith("WEBVTT", ignoreCase = true)) continue
            }
            if (line.isBlank()) {
                flush()
            } else {
                block.add(line)
            }
        }
        flush()
        return cues.sortedBy { it.startMs }
    }

    private fun parseBlock(block: List<String>): SubtitleCue? {
        val first = block.first().trim()
        if (first.startsWith("WEBVTT", ignoreCase = true)) return null
        if (first.startsWith("NOTE", ignoreCase = true) && !first.contains("-->")) return null
        if (first.equals("STYLE", ignoreCase = true) || first.equals("REGION", ignoreCase = true)) return null
        val arrowIndex = block.indexOfFirst { it.contains("-->") }
        if (arrowIndex < 0) return null
        val (startMs, endMs) = SubtitleTime.parseRange(block[arrowIndex]) ?: return null
        if (endMs <= startMs) return null
        val textLines = ArrayList<String>()
        val rawLines = ArrayList<String>()
        for (i in arrowIndex + 1 until block.size) {
            val cleaned = cleanLine(block[i])
            if (cleaned.isNotEmpty()) {
                textLines.add(cleaned)
                rawLines.add(block[i])
            }
        }
        if (textLines.isEmpty()) return null
        val joined = rawLines.joinToString("\n")
        return SubtitleCue(
            startMs = startMs,
            endMs = endMs,
            lines = textLines,
            bold = BOLD_TAG_PATTERN.containsMatchIn(joined),
            italic = ITALIC_TAG_PATTERN.containsMatchIn(joined),
        )
    }

    private fun cleanLine(raw: String): String =
        raw.replace(TAG_PATTERN, "")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&lrm;", "")
            .replace("&rlm;", "")
            .replace("&amp;", "&")
            .trim()
}
