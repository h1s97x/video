package com.zenkit.video.domain.subtitle

/** 一条字幕：起始 / 结束时间（毫秒）+ 最多几行文本。 */
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val lines: List<String>,
) {
    val text: String get() = lines.joinToString("\n")
}

/** 字幕文件描述（用于自动匹配同名 .srt 与手动选择字幕）。 */
data class SubtitleFile(
    val displayName: String,
    val relativePath: String,
    val uri: String,
)
