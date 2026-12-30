package com.zenkit.video.data

import android.content.Context
import com.zenkit.video.domain.FolderLockPolicy
import com.zenkit.video.domain.VideoPreferences
import com.zenkit.video.domain.VideoSort
import com.zenkit.video.domain.playback.HistoryCodec
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleFile
import com.zenkit.video.domain.subtitle.SubtitleFontScale
import com.zenkit.video.domain.subtitle.SubtitleOutline
import com.zenkit.video.domain.subtitle.SubtitlePickCodec
import com.zenkit.video.domain.subtitle.SubtitleTextColor

/** 播放历史、倍速、循环模式、画面缩放、视频库排序、字幕样式、手动选择的字幕、手势引导标记与目录加锁记录的 SharedPreferences 持久化。 */
class SharedPrefsVideoPreferences(context: Context) : VideoPreferences {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadHistory(): List<HistoryEntry> =
        HistoryCodec.decode(prefs.getString(KEY_HISTORY, null))

    override fun saveHistory(entries: List<HistoryEntry>) {
        prefs.edit().putString(KEY_HISTORY, HistoryCodec.encode(entries)).apply()
    }

    override fun loadPlaybackSpeed(): Float =
        PlaybackSpeed.sanitize(prefs.getFloat(KEY_PLAYBACK_SPEED, PlaybackSpeed.DEFAULT))

    override fun savePlaybackSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_PLAYBACK_SPEED, PlaybackSpeed.sanitize(speed)).apply()
    }

    override fun loadRepeatMode(): RepeatMode =
        RepeatMode.fromStored(prefs.getInt(KEY_REPEAT_MODE, RepeatMode.DEFAULT.ordinal))

    override fun saveRepeatMode(mode: RepeatMode) {
        prefs.edit().putInt(KEY_REPEAT_MODE, mode.ordinal).apply()
    }

    override fun loadScaleMode(): VideoScaleMode =
        VideoScaleMode.fromStored(prefs.getInt(KEY_SCALE_MODE, VideoScaleMode.DEFAULT.ordinal))

    override fun saveScaleMode(mode: VideoScaleMode) {
        prefs.edit().putInt(KEY_SCALE_MODE, mode.ordinal).apply()
    }

    override fun loadSort(): VideoSort =
        VideoSort.fromStored(prefs.getInt(KEY_SORT, VideoSort.DEFAULT.ordinal))

    override fun saveSort(sort: VideoSort) {
        prefs.edit().putInt(KEY_SORT, sort.ordinal).apply()
    }

    override fun loadSubtitleScale(): SubtitleFontScale =
        SubtitleFontScale.fromStored(prefs.getInt(KEY_SUBTITLE_SCALE, SubtitleFontScale.DEFAULT.ordinal))

    override fun saveSubtitleScale(scale: SubtitleFontScale) {
        prefs.edit().putInt(KEY_SUBTITLE_SCALE, scale.ordinal).apply()
    }

    override fun loadSubtitleTextColor(): SubtitleTextColor =
        SubtitleTextColor.fromStored(prefs.getInt(KEY_SUBTITLE_TEXT_COLOR, SubtitleTextColor.DEFAULT.ordinal))

    override fun saveSubtitleTextColor(color: SubtitleTextColor) {
        prefs.edit().putInt(KEY_SUBTITLE_TEXT_COLOR, color.ordinal).apply()
    }

    override fun loadSubtitleBackground(): SubtitleBackground =
        SubtitleBackground.fromStored(prefs.getInt(KEY_SUBTITLE_BACKGROUND, SubtitleBackground.DEFAULT.ordinal))

    override fun saveSubtitleBackground(background: SubtitleBackground) {
        prefs.edit().putInt(KEY_SUBTITLE_BACKGROUND, background.ordinal).apply()
    }

    override fun loadSubtitleOutline(): SubtitleOutline =
        SubtitleOutline.fromStored(prefs.getInt(KEY_SUBTITLE_OUTLINE, SubtitleOutline.DEFAULT.ordinal))

    override fun saveSubtitleOutline(outline: SubtitleOutline) {
        prefs.edit().putInt(KEY_SUBTITLE_OUTLINE, outline.ordinal).apply()
    }

    override fun loadGestureGuideSeen(): Boolean = prefs.getBoolean(KEY_GESTURE_GUIDE_SEEN, false)

    override fun saveGestureGuideSeen(seen: Boolean) {
        prefs.edit().putBoolean(KEY_GESTURE_GUIDE_SEEN, seen).apply()
    }

    override fun loadPickedSubtitle(videoId: Long): SubtitleFile? {
        if (videoId <= 0L) return null
        return SubtitlePickCodec.decode(prefs.getString(pickedKey(videoId), null))
    }

    override fun savePickedSubtitle(videoId: Long, file: SubtitleFile?) {
        if (videoId <= 0L) return
        val editor = prefs.edit()
        val encoded = file?.let { SubtitlePickCodec.encode(it) }
        if (encoded == null) {
            editor.remove(pickedKey(videoId))
        } else {
            editor.putString(pickedKey(videoId), encoded)
        }
        editor.apply()
    }

    override fun loadFolderLocks(): Map<Long, String> =
        FolderLockPolicy.decode(prefs.getString(KEY_FOLDER_LOCKS, null))

    override fun saveFolderLocks(locks: Map<Long, String>) {
        val editor = prefs.edit()
        if (locks.isEmpty()) {
            editor.remove(KEY_FOLDER_LOCKS)
        } else {
            editor.putString(KEY_FOLDER_LOCKS, FolderLockPolicy.encode(locks))
        }
        editor.apply()
    }

    /** 每个视频一条记忆：key 前缀 + MediaStore 视频 id。 */
    private fun pickedKey(videoId: Long): String = "$KEY_PICKED_SUBTITLE_PREFIX$videoId"

    companion object {
        const val PREFS_NAME = "video_prefs"
        const val KEY_HISTORY = "history"
        const val KEY_PLAYBACK_SPEED = "playback_speed"
        const val KEY_REPEAT_MODE = "repeat_mode"
        const val KEY_SCALE_MODE = "scale_mode"
        const val KEY_SORT = "sort"
        const val KEY_SUBTITLE_SCALE = "subtitle_scale"
        const val KEY_SUBTITLE_TEXT_COLOR = "subtitle_text_color"
        const val KEY_SUBTITLE_BACKGROUND = "subtitle_background"
        const val KEY_SUBTITLE_OUTLINE = "subtitle_outline"
        const val KEY_GESTURE_GUIDE_SEEN = "gesture_guide_seen"

        /** 手动选择的字幕（SAF）按视频 id 分 key 存放，前缀后接视频 id。 */
        const val KEY_PICKED_SUBTITLE_PREFIX = "picked_subtitle_"

        /** 目录单独加锁的密码记录（整份编码为一个字符串）。 */
        const val KEY_FOLDER_LOCKS = "folder_locks"
    }
}
