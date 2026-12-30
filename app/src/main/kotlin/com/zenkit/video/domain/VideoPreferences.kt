package com.zenkit.video.domain

import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleFile
import com.zenkit.video.domain.subtitle.SubtitleFontScale
import com.zenkit.video.domain.subtitle.SubtitleOutline
import com.zenkit.video.domain.subtitle.SubtitleTextColor

/**
 * 本地持久化偏好：最近播放 / 续播位置、倍速、循环模式、画面缩放、视频库排序、字幕样式、
 * 每个视频手动选择的字幕（SAF）、手势引导已读标记与目录单独加锁的密码记录。
 */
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
    fun loadSubtitleTextColor(): SubtitleTextColor = SubtitleTextColor.DEFAULT
    fun saveSubtitleTextColor(color: SubtitleTextColor) {}
    fun loadSubtitleBackground(): SubtitleBackground = SubtitleBackground.DEFAULT
    fun saveSubtitleBackground(background: SubtitleBackground) {}
    fun loadSubtitleOutline(): SubtitleOutline = SubtitleOutline.DEFAULT
    fun saveSubtitleOutline(outline: SubtitleOutline) {}
    fun loadGestureGuideSeen(): Boolean = false
    fun saveGestureGuideSeen(seen: Boolean) {}

    /** 读取某个视频上次手动选择的字幕（SAF 文件）；没有记忆时返回 null。 */
    fun loadPickedSubtitle(videoId: Long): SubtitleFile? = null

    /** 记住某个视频手动选择的字幕；传 null 表示清除记忆。 */
    fun savePickedSubtitle(videoId: Long, file: SubtitleFile?) {}

    /** 读取已加锁目录（目录 key → 密码记录，记录只含盐与摘要、不含明文密码）。 */
    fun loadFolderLocks(): Map<Long, String> = emptyMap()

    /** 保存已加锁目录；传空 map 表示已无加锁目录。 */
    fun saveFolderLocks(locks: Map<Long, String>) {}
}
