package com.zenkit.video.domain.playback

/**
 * 画面比例模式（仅影响画面显示，不改变视频本身）：
 * - [FIT]：保持原始宽高比完整显示，屏幕有黑边（默认）
 * - [CROP]：保持原始宽高比铺满屏幕，超出部分居中裁剪
 * - [STRETCH]：拉伸铺满整个屏幕（不保持原始比例）
 */
enum class VideoScaleMode(val label: String) {
    FIT("原始"),
    CROP("裁剪"),
    STRETCH("铺满");

    /** 按 原始 → 裁剪 → 铺满 循环切换。 */
    fun next(): VideoScaleMode = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT: VideoScaleMode = FIT

        /** 从持久化的序号还原，非法值回退默认模式。 */
        fun fromStored(value: Int): VideoScaleMode = entries.getOrNull(value) ?: DEFAULT
    }
}
