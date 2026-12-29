package com.zenkit.video.domain.subtitle

/** 支持的外挂字幕格式；`.ssa` 与 ASS 同源，共用 [AssParser]。 */
enum class SubtitleFormat(val extension: String) {
    SRT("srt"),
    VTT("vtt"),
    ASS("ass"),
    ;

    companion object {
        /** 支持自动匹配与手动识别的字幕扩展名（小写）。 */
        val EXTENSIONS: Set<String> = setOf("srt", "vtt", "ass", "ssa")

        /** 按文件名后缀识别格式；不支持的扩展名返回 null。 */
        fun fromFileName(fileName: String?): SubtitleFormat? {
            if (fileName.isNullOrBlank()) return null
            val name = fileName.substringAfterLast('/').substringAfterLast('\\')
            val dot = name.lastIndexOf('.')
            if (dot <= 0 || dot == name.length - 1) return null
            return when (name.substring(dot + 1).lowercase()) {
                "srt" -> SRT
                "vtt" -> VTT
                "ass", "ssa" -> ASS
                else -> null
            }
        }

        /** 按内容特征识别格式：`WEBVTT` 头 → VTT；包含 `[Events]` 且带 `Dialogue:` → ASS；其余按 SRT 处理。 */
        fun detect(content: String): SubtitleFormat {
            val head = content.removePrefix("\uFEFF").trimStart()
            if (head.startsWith("WEBVTT", ignoreCase = true)) return VTT
            if (head.contains("[Events]", ignoreCase = true) && head.contains("Dialogue:", ignoreCase = true)) {
                return ASS
            }
            return SRT
        }
    }
}

/**
 * 统一的外挂字幕入口：按扩展名 / 内容识别 SRT、WebVTT、ASS / SSA 并解析为 [SubtitleCue]。
 * 先按文件名后缀选解析器、再按内容特征选，最后依次尝试其余解析器，
 * 以兼容“扩展名写错但内容是另一种格式”的字幕文件；全部解析不出条目返回空列表。
 */
object SubtitleParser {
    fun parse(content: String, fileName: String? = null): List<SubtitleCue> {
        if (content.isBlank()) return emptyList()
        val order = ArrayList<SubtitleFormat>(2)
        fileName?.let(SubtitleFormat::fromFileName)?.let { order += it }
        order += SubtitleFormat.detect(content)
        for (format in SubtitleFormat.entries) {
            if (format !in order) order += format
        }
        for (format in order) {
            val cues = when (format) {
                SubtitleFormat.SRT -> SrtParser.parse(content)
                SubtitleFormat.VTT -> VttParser.parse(content)
                SubtitleFormat.ASS -> AssParser.parse(content)
            }
            if (cues.isNotEmpty()) return cues
        }
        return emptyList()
    }
}

/** SRT / VTT / ASS 共用的时间解析：`HH:MM:SS,mmm`、`HH:MM:SS.mmm`、`H:MM:SS.cc`、`MM:SS.mmm`。 */
internal object SubtitleTime {
    private val TIME_PATTERN = Regex("""(?:(\d+):)?(\d{1,2}):(\d{1,2})[,.:](\d{1,3})""")
    private const val MAX_HOURS = (Long.MAX_VALUE - 3_599_999L) / 3_600_000L

    fun parse(text: String): Long? {
        val match = TIME_PATTERN.find(text.trim()) ?: return null
        val hours = match.groupValues[1].let { if (it.isEmpty()) 0L else it.toLongOrNull() ?: return null }
        val minutes = match.groupValues[2].toLongOrNull() ?: return null
        val seconds = match.groupValues[3].toLongOrNull() ?: return null
        val fraction = match.groupValues[4]
        // 1 位 = 十分之一秒，2 位 = 百分之一秒（ASS 的厘秒），3 位 = 毫秒；统一右补零到毫秒
        val millis = fraction.padEnd(3, '0').toLongOrNull() ?: return null
        if (minutes >= 60 || seconds >= 60) return null
        if (hours > MAX_HOURS) return null
        return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
    }

    fun parseRange(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size < 2) return null
        val start = parse(parts[0]) ?: return null
        val end = parse(parts[1]) ?: return null
        return start to end
    }
}
