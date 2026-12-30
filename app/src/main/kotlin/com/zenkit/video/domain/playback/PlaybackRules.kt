package com.zenkit.video.domain.playback

import kotlin.math.abs

/** 倍速：0.5×–2× 六档，切换时循环。 */
object PlaybackSpeed {
    val OPTIONS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    const val DEFAULT = 1.0f
    const val MIN = 0.5f
    const val MAX = 2.0f

    /** 把任意输入夹到可选档位里最接近的一档；NaN 回退到 1.0×，超出范围（含无穷）先夹到 0.5× / 2.0×。 */
    fun sanitize(speed: Float): Float {
        if (speed.isNaN()) return DEFAULT
        val clamped = speed.coerceIn(MIN, MAX)
        return OPTIONS.minByOrNull { abs(it - clamped) } ?: DEFAULT
    }

    /** 展示文案：0.5× / 0.75× / 1.0× / 1.25× / 1.5× / 2.0×。 */
    fun label(speed: Float): String = when (sanitize(speed)) {
        0.5f -> "0.5×"
        0.75f -> "0.75×"
        1.0f -> "1.0×"
        1.25f -> "1.25×"
        1.5f -> "1.5×"
        else -> "2.0×"
    }

    /** 是否处于默认的 1.0× 档位。 */
    fun isDefault(speed: Float): Boolean = sanitize(speed) == DEFAULT

    /** 面板里的档位说明：慢放 / 标准 / 快进。 */
    fun hint(speed: Float): String = when {
        sanitize(speed) < DEFAULT -> "慢放"
        sanitize(speed) == DEFAULT -> "标准"
        else -> "快进"
    }

    fun next(current: Float): Float {
        val index = OPTIONS.indexOf(sanitize(current))
        return OPTIONS[(index + 1) % OPTIONS.size]
    }

    fun previous(current: Float): Float {
        val index = OPTIONS.indexOf(sanitize(current))
        return OPTIONS[(index - 1 + OPTIONS.size) % OPTIONS.size]
    }
}

/** 循环模式：顺序播放（播完列表停止）→ 列表循环 → 单曲循环。 */
enum class RepeatMode(val label: String) {
    OFF("顺序播放"),
    ALL("列表循环"),
    ONE("单曲循环");

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        val DEFAULT: RepeatMode = OFF

        /** 从持久化的序号还原，非法值回退顺序播放。 */
        fun fromStored(value: Int): RepeatMode = entries.getOrNull(value) ?: DEFAULT
    }
}

/** 播放队列的纯规则：上一首 / 下一首 / 自动连播的目标下标。 */
object PlaybackQueue {
    fun clampIndex(index: Int, size: Int): Int = if (size <= 0) 0 else index.coerceIn(0, size - 1)

    /** 下一首目标；顺序播放到最后一集时返回 null（停止，不连播）。 */
    fun nextIndex(current: Int, size: Int, repeatMode: RepeatMode): Int? {
        if (size <= 0) return null
        val cur = clampIndex(current, size)
        return when (repeatMode) {
            RepeatMode.ONE -> cur
            RepeatMode.ALL -> (cur + 1) % size
            RepeatMode.OFF -> if (cur + 1 < size) cur + 1 else null
        }
    }

    /** 上一首目标；顺序播放 / 列表循环在首项时回到首项（重播当前），单曲循环保持当前。 */
    fun previousIndex(current: Int, size: Int, repeatMode: RepeatMode): Int? {
        if (size <= 0) return null
        val cur = clampIndex(current, size)
        return when (repeatMode) {
            RepeatMode.ONE -> cur
            RepeatMode.ALL -> (cur - 1 + size) % size
            RepeatMode.OFF -> if (cur > 0) cur - 1 else 0
        }
    }

    /** 当前视频播完后是否会自动切到下一个。 */
    fun shouldAutoAdvance(index: Int, size: Int, repeatMode: RepeatMode): Boolean =
        nextIndex(index, size, repeatMode) != null

    /** 手动点“下一首”：单曲循环也照常切到下一个（队列只有一条时回到自身）。顺序播放到末尾返回 null。 */
    fun manualNextIndex(current: Int, size: Int, repeatMode: RepeatMode): Int? {
        if (size <= 0) return null
        val cur = clampIndex(current, size)
        val mode = if (repeatMode == RepeatMode.ONE) RepeatMode.ALL else repeatMode
        return nextIndex(cur, size, mode)
    }

    /** 手动点“上一首”：单曲循环也照常切到上一个；顺序播放 / 列表循环在首项时返回当前（重播当前）。 */
    fun manualPreviousIndex(current: Int, size: Int, repeatMode: RepeatMode): Int {
        if (size <= 0) return 0
        val cur = clampIndex(current, size)
        val mode = if (repeatMode == RepeatMode.ONE) RepeatMode.ALL else repeatMode
        return previousIndex(cur, size, mode) ?: cur
    }
}
