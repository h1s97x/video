package com.zenkit.video.domain.playback

/**
 * 内嵌音轨的展示文案：优先用容器自带标题，其次语言名，再接声道数；都缺省时回退「音轨 N」。
 */
object AudioTrackLabel {

    private val LANGUAGE_NAMES = mapOf(
        "zh" to "中文",
        "zho" to "中文",
        "chi" to "中文",
        "cmn" to "中文",
        "yue" to "粤语",
        "en" to "英语",
        "eng" to "英语",
        "ja" to "日语",
        "jpn" to "日语",
        "ko" to "韩语",
        "kor" to "韩语",
        "fr" to "法语",
        "fra" to "法语",
        "fre" to "法语",
        "de" to "德语",
        "deu" to "德语",
        "ger" to "德语",
        "es" to "西班牙语",
        "spa" to "西班牙语",
        "ru" to "俄语",
        "rus" to "俄语",
    )

    /** 把 ISO 639 语言代码（可带地区后缀，如 zh-CN）翻译为中文名；未收录时原样返回小写代码，und/unknown 及空白返回 null。 */
    fun languageName(language: String?): String? {
        val code = language?.trim()?.lowercase()?.substringBefore('-') ?: return null
        if (code.isEmpty() || code == "und" || code == "unknown") return null
        return LANGUAGE_NAMES[code] ?: code
    }

    /** 声道数描述；0 或负数视为未知。 */
    fun channelName(channelCount: Int): String? = when {
        channelCount <= 0 -> null
        channelCount == 1 -> "单声道"
        channelCount == 2 -> "立体声"
        else -> "$channelCount 声道"
    }

    /** 拼出一条音轨的展示名：标题 / 语言名 / 声道数用「 · 」连接；都缺省时回退「音轨 [ordinal]」。 */
    fun describe(label: String?, language: String?, channelCount: Int, ordinal: Int): String {
        val parts = listOfNotNull(
            label?.trim()?.takeIf { it.isNotEmpty() },
            languageName(language),
            channelName(channelCount),
        )
        return if (parts.isEmpty()) "音轨 $ordinal" else parts.joinToString(" · ")
    }
}
