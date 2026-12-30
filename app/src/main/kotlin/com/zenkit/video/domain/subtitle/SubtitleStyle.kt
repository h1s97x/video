package com.zenkit.video.domain.subtitle

/** 字幕文字颜色（基础预设色，跨视频保留）。 */
enum class SubtitleTextColor(val label: String, val argb: Int) {
    WHITE("白色", 0xFFFFFFFF.toInt()),
    YELLOW("黄色", 0xFFFFE066.toInt()),
    GREEN("绿色", 0xFF7DFFA0.toInt()),
    CYAN("青色", 0xFF7FE3FF.toInt()),
    PINK("粉色", 0xFFFF9ECB.toInt());

    fun next(): SubtitleTextColor = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT: SubtitleTextColor = WHITE

        fun fromStored(ordinal: Int?): SubtitleTextColor = entries.getOrNull(ordinal ?: -1) ?: DEFAULT
    }
}

/** 字幕背景底色。 */
enum class SubtitleBackground(val label: String, val argb: Int) {
    NONE("无背景", 0x00000000),
    DIM("半透明", 0x59000000),
    DARK("深色", 0x99000000.toInt());

    fun next(): SubtitleBackground = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT: SubtitleBackground = DIM

        fun fromStored(ordinal: Int?): SubtitleBackground = entries.getOrNull(ordinal ?: -1) ?: DEFAULT
    }
}

/** 字幕描边（在文字外圈绘制轮廓，提升亮背景下的可读性）。 */
enum class SubtitleOutline(val label: String, val widthDp: Float, val argb: Int) {
    NONE("无描边", 0f, 0x00000000),
    THIN("细描边", 1.5f, 0xFF000000.toInt()),
    THICK("粗描边", 3f, 0xFF000000.toInt());

    fun next(): SubtitleOutline = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT: SubtitleOutline = NONE

        fun fromStored(ordinal: Int?): SubtitleOutline = entries.getOrNull(ordinal ?: -1) ?: DEFAULT
    }
}
