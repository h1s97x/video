package com.zenkit.video.domain.subtitle

/**
 * 字幕对齐位置：3×3 九宫格，与 ASS / SSA 的数字键盘编号（`\an1`–`\an9`）一一对应。
 * 仅底部居中用于 SRT / WebVTT 等没有对齐信息的字幕。
 */
enum class SubtitleAlignment {
    BOTTOM_LEFT,
    BOTTOM_CENTER,
    BOTTOM_RIGHT,
    MIDDLE_LEFT,
    MIDDLE_CENTER,
    MIDDLE_RIGHT,
    TOP_LEFT,
    TOP_CENTER,
    TOP_RIGHT,
    ;

    val isTop: Boolean
        get() = this == TOP_LEFT || this == TOP_CENTER || this == TOP_RIGHT

    val isMiddle: Boolean
        get() = this == MIDDLE_LEFT || this == MIDDLE_CENTER || this == MIDDLE_RIGHT

    val isLeft: Boolean
        get() = this == BOTTOM_LEFT || this == MIDDLE_LEFT || this == TOP_LEFT

    val isRight: Boolean
        get() = this == BOTTOM_RIGHT || this == MIDDLE_RIGHT || this == TOP_RIGHT

    companion object {
        val DEFAULT: SubtitleAlignment = BOTTOM_CENTER

        /**
         * ASS（V4+）的 `\an` 覆盖标签与 `Alignment` 样式列：1–9 按数字键盘排列
         * （1 左下、2 下中、3 右下、4 左中、5 居中、6 右中、7 左上、8 上中、9 右上）；其它值返回 null。
         */
        fun fromAssAn(value: Int): SubtitleAlignment? = when (value) {
            1 -> BOTTOM_LEFT
            2 -> BOTTOM_CENTER
            3 -> BOTTOM_RIGHT
            4 -> MIDDLE_LEFT
            5 -> MIDDLE_CENTER
            6 -> MIDDLE_RIGHT
            7 -> TOP_LEFT
            8 -> TOP_CENTER
            9 -> TOP_RIGHT
            else -> null
        }

        /**
         * SSA（V4 旧版）`Alignment` 样式列的取值：1–3 底部左 / 中 / 右，5–7 顶部左 / 中 / 右，9–11 中部左 / 中 / 右；
         * 其它值返回 null。
         */
        fun fromSsaAlignment(value: Int): SubtitleAlignment? = when (value) {
            1 -> BOTTOM_LEFT
            2 -> BOTTOM_CENTER
            3 -> BOTTOM_RIGHT
            5 -> TOP_LEFT
            6 -> TOP_CENTER
            7 -> TOP_RIGHT
            9 -> MIDDLE_LEFT
            10 -> MIDDLE_CENTER
            11 -> MIDDLE_RIGHT
            else -> null
        }
    }
}
