package com.zenkit.video.domain

import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.VideoScaleMode

/** 本地持久化偏好：最近播放 / 续播位置、倍速、画面缩放、视频库排序与手势引导已读标记。 */
interface VideoPreferences {
    fun loadHistory(): List<HistoryEntry>
    fun saveHistory(entries: List<HistoryEntry>)
    fun loadPlaybackSpeed(): Float
    fun savePlaybackSpeed(speed: Float)
    fun loadScaleMode(): VideoScaleMode = VideoScaleMode.DEFAULT
    fun saveScaleMode(mode: VideoScaleMode) {}
    fun loadSort(): VideoSort = VideoSort.DEFAULT
    fun saveSort(sort: VideoSort) {}
    fun loadGestureGuideSeen(): Boolean = false
    fun saveGestureGuideSeen(seen: Boolean) {}
}
