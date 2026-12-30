package com.zenkit.video.domain.subtitle

/**
 * ASS / SSA（`.ass` / `.ssa`）字幕解析器：取文本、时间，以及整条字幕的基础样式。
 * - `[Events]` 段：按 `Format:` 行确定列顺序（缺省用标准 10 列），读取 `Dialogue:` 行，跳过 `Comment:`
 * - `[V4+ Styles]` / `[V4 Styles]` 段：按 `Format:` 行读取 `Style:` 的 `Name`、`Alignment`、`Bold`、`Italic`，
 *   对话按 `Style` 列继承对应样式；没有样式段或找不到样式时用默认值（底部居中、不加粗、不斜体）
 * - 行内覆盖标签：识别 `\an`（ASS 数字键盘对齐 1–9）、`\b`（0 关 / 非 0 开，单独出现恢复样式）、
 *   `\i`（0 关 / 1 开，单独出现恢复样式）、`\r`（恢复对话样式或指定样式），以最后一次出现的标签为准；
 *   其余标签（位置、颜色、字体、动画等）不解析，只剥离
 * - 时间格式 `H:MM:SS.cc`（厘秒），也兼容 `.mmm`
 * - 去掉 `{...}` 覆盖标签；`\N` / `\n` 转为换行，`\h` 转为空格；去掉残留的 `<...>` 标签
 * - 时间倒挂或文本为空的对话跳过，结果按起始时间排序
 */
object AssParser {
    private val DEFAULT_EVENT_COLUMNS = listOf(
        "layer", "start", "end", "style", "name", "marginl", "marginr", "marginv", "effect", "text",
    )
    private val DEFAULT_V4_PLUS_STYLE_COLUMNS = listOf(
        "name", "fontname", "fontsize", "primarycolour", "secondarycolour", "outlinecolour", "backcolour",
        "bold", "italic", "underline", "strikeout", "scalex", "scaley", "spacing", "angle",
        "borderstyle", "outline", "shadow", "alignment", "marginl", "marginr", "marginv", "encoding",
    )
    private val DEFAULT_V4_STYLE_COLUMNS = listOf(
        "name", "fontname", "fontsize", "primarycolour", "secondarycolour", "tertiarycolour", "backcolour",
        "bold", "italic", "borderstyle", "outline", "shadow", "alignment", "marginl", "marginr", "marginv",
        "alphalevel", "encoding",
    )
    private val OVERRIDE_PATTERN = Regex("""\{[^}]*\}""")
    private val OVERRIDE_BLOCK_PATTERN = Regex("""\{([^}]*)\}""")
    private val HTML_TAG_PATTERN = Regex("""<[^>]+>""")

    /** 从样式表或行内标签解析出的整条字幕样式；null 表示该项未被指定。 */
    private data class CueStyle(
        val alignment: SubtitleAlignment? = null,
        val bold: Boolean? = null,
        val italic: Boolean? = null,
    )

    private data class ResolvedStyle(
        var alignment: SubtitleAlignment,
        var bold: Boolean,
        var italic: Boolean,
    )

    private enum class Section { NONE, EVENTS, STYLES }

    fun parse(content: String): List<SubtitleCue> {
        val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val cues = ArrayList<SubtitleCue>()
        val styles = HashMap<String, CueStyle>()
        var section = Section.NONE
        var eventColumns = DEFAULT_EVENT_COLUMNS
        var styleColumns = DEFAULT_V4_PLUS_STYLE_COLUMNS
        var legacyStyleAlignment = false
        for (rawLine in normalized.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("[")) {
                val header = line.lowercase()
                when (header) {
                    "[events]" -> {
                        section = Section.EVENTS
                        eventColumns = DEFAULT_EVENT_COLUMNS
                    }
                    "[v4+ styles]", "[v4 styles+]" -> {
                        section = Section.STYLES
                        styleColumns = DEFAULT_V4_PLUS_STYLE_COLUMNS
                        legacyStyleAlignment = false
                    }
                    "[v4 styles]" -> {
                        section = Section.STYLES
                        styleColumns = DEFAULT_V4_STYLE_COLUMNS
                        legacyStyleAlignment = true
                    }
                    else -> section = Section.NONE
                }
                continue
            }
            val lower = line.lowercase()
            when (section) {
                Section.EVENTS -> when {
                    lower.startsWith("format:") -> {
                        val parsed = parseColumns(line)
                        if ("start" in parsed && "end" in parsed && "text" in parsed) eventColumns = parsed
                    }
                    lower.startsWith("dialogue:") -> parseDialogue(line, eventColumns, styles)?.let { cues.add(it) }
                    else -> Unit // Comment: 与未知行忽略
                }
                Section.STYLES -> when {
                    lower.startsWith("format:") -> {
                        val parsed = parseColumns(line)
                        if ("name" in parsed) styleColumns = parsed
                    }
                    lower.startsWith("style:") -> parseStyle(line, styleColumns, legacyStyleAlignment)?.let { (name, style) ->
                        styles[name] = style
                    }
                    else -> Unit
                }
                Section.NONE -> Unit
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseColumns(line: String): List<String> =
        line.substringAfter(':').split(',').map { it.trim().lowercase() }

    private fun parseStyle(line: String, columns: List<String>, legacyAlignment: Boolean): Pair<String, CueStyle>? {
        val body = line.substringAfter(':').trimStart()
        val parts = body.split(",", limit = columns.size)
        if (parts.size < columns.size) return null
        val nameIndex = columns.indexOf("name")
        if (nameIndex < 0) return null
        val name = parts[nameIndex].trim().lowercase()
        if (name.isEmpty()) return null
        val alignment = columns.indexOf("alignment")
            .takeIf { it >= 0 }
            ?.let { parts[it].trim().toIntOrNull() }
            ?.let { if (legacyAlignment) SubtitleAlignment.fromSsaAlignment(it) else SubtitleAlignment.fromAssAn(it) }
        val bold = columns.indexOf("bold").takeIf { it >= 0 }?.let { parseAssBool(parts[it]) }
        val italic = columns.indexOf("italic").takeIf { it >= 0 }?.let { parseAssBool(parts[it]) }
        return name to CueStyle(alignment, bold, italic)
    }

    /** ASS 布尔值：`0` 为假，`-1` / `1` 等非 0 为真；无法解析返回 null。 */
    private fun parseAssBool(raw: String): Boolean? = raw.trim().toIntOrNull()?.let { it != 0 }

    private fun parseDialogue(line: String, columns: List<String>, styles: Map<String, CueStyle>): SubtitleCue? {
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
        val rawText = parts[textIndex]
        val baseStyle = columns.indexOf("style")
            .takeIf { it >= 0 }
            ?.let { styles[parts[it].trim().lowercase()] }
            ?: CueStyle()
        val textLines = cleanText(rawText)
        if (textLines.isEmpty()) return null
        val style = resolveOverrides(rawText, baseStyle, styles)
        return SubtitleCue(
            startMs = startMs,
            endMs = endMs,
            lines = textLines,
            alignment = style.alignment,
            bold = style.bold,
            italic = style.italic,
        )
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

    /** 按出现顺序处理 `{...}` 里的 `\an` / `\b` / `\i` / `\r` 标签，后出现的覆盖先出现的。 */
    private fun resolveOverrides(raw: String, base: CueStyle, styles: Map<String, CueStyle>): ResolvedStyle {
        val resolved = ResolvedStyle(
            alignment = base.alignment ?: SubtitleAlignment.DEFAULT,
            bold = base.bold ?: false,
            italic = base.italic ?: false,
        )
        for (block in OVERRIDE_BLOCK_PATTERN.findAll(raw)) {
            val content = block.groupValues[1]
            if (!content.contains('\\')) continue
            for (token in content.split('\\')) {
                if (token.isEmpty()) continue
                applyOverrideToken(token, base, styles, resolved)
            }
        }
        return resolved
    }

    private fun applyOverrideToken(
        token: String,
        base: CueStyle,
        styles: Map<String, CueStyle>,
        resolved: ResolvedStyle,
    ) {
        when {
            token.startsWith("an") -> {
                parseTagInt(token.substring(2))?.let(SubtitleAlignment::fromAssAn)?.let { resolved.alignment = it }
            }
            token == "b" -> resolved.bold = base.bold ?: false
            token.startsWith("b") && token[1].let { it.isDigit() || it == '(' } -> {
                parseTagInt(token.substring(1))?.let { resolved.bold = it > 0 }
            }
            token == "i" -> resolved.italic = base.italic ?: false
            token.startsWith("i") && token[1].let { it.isDigit() || it == '(' } -> {
                parseTagInt(token.substring(1))?.let { resolved.italic = it > 0 }
            }
            token.startsWith("r") -> {
                val styleName = token.substring(1).trim().lowercase()
                val target = if (styleName.isEmpty()) base else styles[styleName] ?: CueStyle()
                resolved.alignment = target.alignment ?: SubtitleAlignment.DEFAULT
                resolved.bold = target.bold ?: false
                resolved.italic = target.italic ?: false
            }
        }
    }

    /** 读取标签参数开头的整数，允许 `\an8` 与 `\an(8)` 两种写法；没有数字返回 null。 */
    private fun parseTagInt(text: String): Int? {
        val trimmed = text.removePrefix("(").trimStart()
        return trimmed.takeWhile { it.isDigit() }.toIntOrNull()
    }
}
