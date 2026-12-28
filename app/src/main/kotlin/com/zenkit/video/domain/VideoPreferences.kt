package com.zenkit.video.domain

import com.zenkit.video.domain.playback.HistoryEntry

/** 本地持久化偏好：最近播放 / 续播位置与倍速设置。 */
interface VideoPreferences {
    fun loadHistory(): List<HistoryEntry>
    fun saveHistory(entries: List<HistoryEntry>)
    fun loadPlaybackSpeed(): Float
    fun savePlaybackSpeed(speed: Float)
}
