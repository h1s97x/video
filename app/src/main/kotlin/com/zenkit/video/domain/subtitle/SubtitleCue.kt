package com.zenkit.video.domain.subtitle

/**
 * 一条字幕：起始 / 结束时间（毫秒）+ 最多几行文本，外加可选的整条样式。
 * 样式字段都带默认值：解析器没有给出对应样式时保持默认（底部居中、不加粗、不斜体）。
 */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val lines: List<String>,
    /** 对齐位置：ASS / SSA 的样式或 `\an` 覆盖标签、SRT 的 `{\anN}`；默认底部居中。 */
    val alignment: SubtitleAlignment = SubtitleAlignment.DEFAULT,
    /** 是否整条加粗：ASS / SSA 样式或 `\b` 覆盖标签、SRT / WebVTT 的 `<b>`。 */
    val bold: Boolean = false,
    /** 是否整条斜体：ASS / SSA 样式或 `\i` 覆盖标签、SRT / WebVTT 的 `<i>`。 */
    val italic: Boolean = false,
) {
    val text: String get() = lines.joinToString("\n")
}

/** 字幕文件描述（用于自动匹配同名 .srt 与手动选择字幕）。 */
data class SubtitleFile(
    val displayName: String,
    val relativePath: String,
    val uri: String,
)
