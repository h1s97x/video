package com.zenkit.video.domain.subtitle

import java.util.Locale
import kotlin.math.abs

/**
 * 字幕时间偏移规则：正值表示字幕延后出现（字幕比画面慢），负值表示字幕提前出现。
 * 步进 0.5 秒，范围 ±30 秒；只影响显示时机，不改写原字幕时间。
 */
object SubtitleOffset {
    const val STEP_MS = 500L
    const val MIN_MS = -30_000L
    const val MAX_MS = 30_000L
    const val DEFAULT_MS = 0L

    fun clamp(offsetMs: Long): Long = offsetMs.coerceIn(MIN_MS, MAX_MS)

    /** 在当前偏移基础上加减 [steps] 个步进（正数延后、负数提前），结果夹在允许范围内。 */
    fun shift(currentMs: Long, steps: Int): Long =
        clamp(clamp(currentMs) + steps.toLong() * STEP_MS)

    /** 界面文案：无偏移 / 字幕延后 0.5 秒 / 字幕提前 1 秒。 */
    fun label(offsetMs: Long): String {
        val ms = clamp(offsetMs)
        if (ms == 0L) return "无偏移"
        val seconds = abs(ms) / 1000.0
        val number = if (seconds % 1.0 == 0.0) {
            seconds.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", seconds)
        }
        return if (ms > 0L) "字幕延后 $number 秒" else "字幕提前 $number 秒"
    }
}
