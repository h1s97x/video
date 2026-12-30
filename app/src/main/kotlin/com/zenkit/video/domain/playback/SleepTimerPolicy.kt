package com.zenkit.video.domain.playback

/** 睡眠定时选项：关闭 / 15、30、60 分钟倒计时 / 当前视频播完后。 */
enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("关闭", null),
    MIN_15("15 分钟", 15),
    MIN_30("30 分钟", 30),
    MIN_60("60 分钟", 60),
    END_OF_VIDEO("播完本视频", null);

    /** 是否为按分钟倒计时的选项（不含「播完本视频」）。 */
    val isTimed: Boolean get() = minutes != null

    companion object {
        /** 面板里可选的定时项（不含关闭）。 */
        val CHOICES: List<SleepTimerOption> = entries.filter { it != OFF }
    }
}

/** 睡眠定时状态：当前选项与限时选项的到期时刻（毫秒时间戳；非限时选项为 0）。 */
data class SleepTimerState(
    val option: SleepTimerOption = SleepTimerOption.OFF,
    val deadlineMs: Long = 0L,
) {
    val active: Boolean get() = option != SleepTimerOption.OFF

    companion object {
        val NONE = SleepTimerState()
    }
}

/** 睡眠定时的纯规则：启动时按选项算到期时刻，查询剩余时间与是否到期。 */
object SleepTimerPolicy {
    private const val MINUTE_MS = 60_000L

    /** 按 [option] 生成定时状态；限时选项的到期时刻 = [nowMs] + 分钟数，其余选项无到期时刻。 */
    fun start(option: SleepTimerOption, nowMs: Long): SleepTimerState {
        val minutes = option.minutes
        if (minutes == null) {
            return if (option == SleepTimerOption.OFF) SleepTimerState.NONE else SleepTimerState(option)
        }
        return SleepTimerState(option = option, deadlineMs = nowMs + minutes * MINUTE_MS)
    }

    /** 限时选项距离到期的剩余毫秒数（不小于 0）；非限时选项返回 0。 */
    fun remainingMs(state: SleepTimerState, nowMs: Long): Long {
        if (!state.option.isTimed) return 0L
        return (state.deadlineMs - nowMs).coerceAtLeast(0L)
    }

    /** 限时选项是否已到期（到达或超过到期时刻）。 */
    fun isExpired(state: SleepTimerState, nowMs: Long): Boolean =
        state.option.isTimed && nowMs >= state.deadlineMs
}
