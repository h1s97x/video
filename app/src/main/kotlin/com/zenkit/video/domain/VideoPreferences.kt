package com.zenkit.video.domain

import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleFontScale

/** 本地持久化偏好：最近播放 / 续播位置、倍速、循环模式、画面缩放、视频库排序、字幕字号与手势引导已读标记。 */
interface VideoPreferences {
    fun loadHistory(): List<HistoryEntry>
    fun saveHistory(entries: List<HistoryEntry>)
    fun loadPlaybackSpeed(): Float
    fun savePlaybackSpeed(speed: Float)
    fun loadRepeatMode(): RepeatMode = RepeatMode.DEFAULT
    fun saveRepeatMode(mode: RepeatMode) {}
    fun loadScaleMode(): VideoScaleMode = VideoScaleMode.DEFAULT
    fun saveScaleMode(mode: VideoScaleMode) {}
    fun loadSort(): VideoSort = VideoSort.DEFAULT
    fun saveSort(sort: VideoSort) {}
    fun loadSubtitleScale(): SubtitleFontScale = SubtitleFontScale.DEFAULT
    fun saveSubtitleScale(scale: SubtitleFontScale) {}
    fun loadGestureGuideSeen(): Boolean = false
    fun saveGestureGuideSeen(seen: Boolean) {}
}
