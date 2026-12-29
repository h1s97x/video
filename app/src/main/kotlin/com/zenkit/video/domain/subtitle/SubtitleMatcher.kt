package com.zenkit.video.domain.subtitle

/**
 * 同名外挂字幕的匹配规则：视频 `movie.mp4` 可匹配 `movie.srt` / `movie.vtt` / `movie.ass` / `movie.ssa`，
 * 也兼容 `movie.zh.srt`、`movie_chs.ass`、`movie.en.vtt` 这类带语言后缀的字幕。
 */
object SubtitleMatcher {
    private val LANGUAGE_TAGS = setOf(
        "zh", "chs", "cht", "chi", "zho", "cn", "sc", "tc", "gb", "big5",
        "en", "eng", "ja", "jpn", "jp", "ko", "kor", "kr",
        "default", "简体", "繁体", "中文", "中英", "双语",
    )

    /** 视频对应的同名 `.srt` 文件名：`movie.mp4` → `movie.srt`。 */
    fun sidecarName(videoDisplayName: String): String = baseName(videoDisplayName) + ".srt"

    /** 去掉目录、扩展名并转小写后的基础名。 */
    fun baseName(fileName: String): String {
        val name = fileName.substringAfterLast('/').substringAfterLast('\\').trim()
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        return base.trim().lowercase()
    }

    /** 字幕文件名是否对应这个视频（要求是支持的字幕扩展名：srt / vtt / ass / ssa）。 */
    fun matches(videoDisplayName: String, subtitleFileName: String): Boolean {
        if (SubtitleFormat.fromFileName(subtitleFileName) == null) return false
        val video = baseName(videoDisplayName)
        val subtitle = baseName(subtitleFileName)
        if (video.isEmpty() || subtitle.isEmpty()) return false
        if (video == subtitle) return true
        if (!subtitle.startsWith(video)) return false
        val separator = subtitle[video.length]
        if (separator != '.' && separator != '_' && separator != '-' && separator != ' ') return false
        val rest = subtitle.substring(video.length + 1)
            .split('.', '_', '-', ' ')
            .filter { it.isNotEmpty() }
        return rest.isNotEmpty() && rest.all { it in LANGUAGE_TAGS }
    }

    /** 从候选字幕文件中挑出第一个匹配项。 */
    fun findMatch(videoDisplayName: String, candidateFileNames: List<String>): String? =
        candidateFileNames.firstOrNull { matches(videoDisplayName, it) }

    /**
     * 视频与外挂字幕是否位于同一目录（忽略大小写、首尾斜杠与 Windows 反斜杠）。
     * 任意一侧路径为空（MediaStore 未提供目录信息）时返回 false，调用方应回退到仅按文件名匹配。
     */
    fun isSameFolder(videoRelativePath: String?, sidecarRelativePath: String?): Boolean {
        val video = normalizeFolder(videoRelativePath) ?: return false
        val sidecar = normalizeFolder(sidecarRelativePath) ?: return false
        return video == sidecar
    }

    private fun normalizeFolder(path: String?): String? =
        path?.trim()?.replace('\\', '/')?.trim('/')?.lowercase()?.ifEmpty { null }
}
