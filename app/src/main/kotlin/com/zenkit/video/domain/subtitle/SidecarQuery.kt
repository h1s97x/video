package com.zenkit.video.domain.subtitle

/**
 * MediaStore.Files 外挂字幕查询条件构造（纯 Kotlin，不依赖 android 框架，便于单测）。
 *
 * 实测 Android 16：`.srt` 行 `media_type = 5`（字幕），而 `.vtt` / `.ass` / `.ssa` 系统没有映射 MIME，
 * 扫描结果是 `media_type = 0`（无类型）；Android 9 及以下没有字幕类型，同样是 0。
 * 只按 `media_type = 5` 查询会漏掉 WebVTT / ASS 字幕，所以两种类型都要包含，
 * 再用「视频基础名 + 支持的扩展名」前缀匹配收窄，最后交给 [SubtitleMatcher] 过滤。
 */
object SidecarQuery {
    /** `MEDIA_TYPE_NONE`：.vtt / .ass / .ssa 以及旧系统上的 .srt 都落在这个类型。 */
    const val MEDIA_TYPE_NONE = 0

    /** `MEDIA_TYPE_SUBTITLE`：系统识别为字幕的 .srt 等文件。 */
    const val MEDIA_TYPE_SUBTITLE = 5

    /**
     * MediaStore 列名。必须用带下划线的实际列名 `_display_name`（即 `MediaStore.MediaColumns.DISPLAY_NAME`）：
     * 实测 Android 16 上 MediaProvider 的严格 SQL 校验会拒绝不带下划线的 `display_name`，
     * 抛出 `IllegalArgumentException: Invalid token display_name`，导致整个查询失败。
     */
    private const val COLUMN_MEDIA_TYPE = "media_type"
    private const val COLUMN_DISPLAY_NAME = "_display_name"

    /**
     * 构造 selection，形如：
     * `(media_type=? OR media_type=?) AND (display_name LIKE ? ESCAPE '\' OR display_name LIKE ? ESCAPE '\' ...)`
     * 参数需与 [args] 返回值保持同一顺序。
     */
    fun selection(extensions: Collection<String>): String {
        val nameClause = extensions.joinToString(" OR ") { "$COLUMN_DISPLAY_NAME LIKE ? ESCAPE '\\'" }
        return "($COLUMN_MEDIA_TYPE=? OR $COLUMN_MEDIA_TYPE=?) AND ($nameClause)"
    }

    /**
     * 构造 selectionArgs：前两个参数是字幕类型（5、0），之后按 [extensions] 顺序给出
     * `转义后的基础名%.扩展名` 前缀模式（SQLite LIKE 对 ASCII 大小写不敏感，可匹配 `.SRT` 等大写后缀）。
     */
    fun args(baseName: String, extensions: List<String>): Array<String> {
        val prefix = escapeLike(baseName) + "%"
        return Array(2 + extensions.size) { index ->
            when {
                index == 0 -> MEDIA_TYPE_SUBTITLE.toString()
                index == 1 -> MEDIA_TYPE_NONE.toString()
                else -> "$prefix.${extensions[index - 2].lowercase()}"
            }
        }
    }

    /** 转义 LIKE 通配符（`%`、`_`）与转义符本身，避免 `100%_done.mp4` 这类文件名误匹配。 */
    fun escapeLike(text: String): String = buildString(text.length) {
        for (ch in text) {
            if (ch == '%' || ch == '_' || ch == '\\') append('\\')
            append(ch)
        }
    }
}
