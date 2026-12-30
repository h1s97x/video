package com.zenkit.video.domain.subtitle

/**
 * 「手动选择的字幕」记忆的纯文本编解码：每个视频记住一份用户通过系统文件选择器选中的字幕文件。
 * 格式（三行）：版本头、URI、显示名；URI 与显示名里的 `\`、换行会被转义。
 * 版本不匹配、行数不对或 URI 为空时返回 null（视为没有记忆），不会抛异常。
 */
object SubtitlePickCodec {
    const val VERSION_HEADER = "video-subtitle-pick-v1"

    /** 编码成功返回文本；URI 为空时返回 null（不写入记忆）。 */
    fun encode(file: SubtitleFile): String? {
        if (file.uri.isBlank()) return null
        return buildString {
            append(VERSION_HEADER)
            append('\n').append(escape(file.uri))
            append('\n').append(escape(file.displayName))
        }
    }

    /** 解码失败（空值 / 旧版本 / 行数不足 / URI 为空）时返回 null。 */
    fun decode(text: String?): SubtitleFile? {
        if (text.isNullOrBlank()) return null
        val lines = text.split('\n').map { it.trimEnd('\r') }
        if (lines.size < 3 || lines[0].trim() != VERSION_HEADER) return null
        val uri = unescape(lines[1]).takeIf { it.isNotBlank() } ?: return null
        val name = unescape(lines[2]).ifBlank { fallbackName(uri) }
        return SubtitleFile(displayName = name, relativePath = "", uri = uri)
    }

    private fun fallbackName(uri: String): String =
        uri.substringAfterLast('/').ifBlank { "外挂字幕" }

    private fun escape(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                '\\' -> sb.append("\\\\")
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
