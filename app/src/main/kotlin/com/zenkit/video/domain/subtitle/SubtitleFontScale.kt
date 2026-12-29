package com.zenkit.video.domain.subtitle

/**
 * 字幕字号三档：小 / 标准 / 大。
 * 只缩放叠加层文字大小（字号与行高按同一比例缩放），不改变字幕内容与位置。
 */
enum class SubtitleFontScale(val label: String, val factor: Float) {
    SMALL("小", 0.85f),
    NORMAL("标准", 1.0f),
    LARGE("大", 1.3f);

    /** 按从 小 → 标准 → 大 → 小 循环切换。 */
    fun next(): SubtitleFontScale = entries[(ordinal + 1) % entries.size]

    /** 把基准字号（sp 数值）按档位比例缩放。 */
    fun scaled(baseSp: Float): Float = baseSp * factor

    companion object {
        val DEFAULT: SubtitleFontScale = NORMAL

        /** 从持久化的序号还原，非法值回退标准档。 */
        fun fromStored(value: Int): SubtitleFontScale = entries.getOrNull(value) ?: DEFAULT
    }
}
