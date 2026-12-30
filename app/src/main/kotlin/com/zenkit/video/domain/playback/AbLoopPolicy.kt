package com.zenkit.video.domain.playback

/** A-B 片段循环状态：A 点（起点）与 B 点（终点），单位毫秒；都未设置时为 [NONE]。 */
data class AbLoopState(
    val aMs: Long? = null,
    val bMs: Long? = null,
) {
    val hasA: Boolean get() = aMs != null
    val isActive: Boolean get() = aMs != null && bMs != null

    companion object {
        val NONE = AbLoopState()
    }
}

/** 点按 A-B 胶囊后的结果：新状态，以及是否因 B 点距 A 点过近而被拒绝（此时状态不变）。 */
data class AbLoopMark(
    val state: AbLoopState,
    val rejected: Boolean = false,
)

/**
 * A-B 片段循环的纯规则：
 * - 第一次点按设 A 点；已有 A 点时再点设 B 点（需晚于 A 点至少 [MIN_GAP_MS]）；A、B 都设好后再点取消
 * - 播放位置到达 B 点（>= B）时跳回 A 点
 */
object AbLoopPolicy {
    const val MIN_GAP_MS = 1_000L

    /**
     * 以 [positionMs] 为当前播放位置、[durationMs] 为当前视频时长（未知为 0）推进 A-B 状态。
     * 位置会被夹到 [0, durationMs]；B 点距 A 点不足 [MIN_GAP_MS]（时长本身更短时按片长收紧）时拒绝并保留原状态。
     */
    fun mark(state: AbLoopState, positionMs: Long, durationMs: Long): AbLoopMark {
        val duration = durationMs.coerceAtLeast(0L)
        val pos = clampPosition(positionMs, duration)
        if (state.isActive) return AbLoopMark(AbLoopState.NONE)
        val a = state.aMs
        if (a == null) return AbLoopMark(AbLoopState(aMs = pos))
        val requiredGap = if (duration > 0L) minOf(MIN_GAP_MS, duration) else MIN_GAP_MS
        if (pos - a < requiredGap) return AbLoopMark(state, rejected = true)
        return AbLoopMark(AbLoopState(aMs = a, bMs = pos))
    }

    /** 播放位置已到达 B 点时返回应跳回的 A 点，否则返回 null（未设完 A、B 或尚未到达 B）。 */
    fun loopTarget(state: AbLoopState, positionMs: Long): Long? {
        val a = state.aMs ?: return null
        val b = state.bMs ?: return null
        return if (positionMs >= b) a else null
    }

    private fun clampPosition(positionMs: Long, durationMs: Long): Long {
        val pos = positionMs.coerceAtLeast(0L)
        return if (durationMs > 0L) pos.coerceAtMost(durationMs) else pos
    }
}
