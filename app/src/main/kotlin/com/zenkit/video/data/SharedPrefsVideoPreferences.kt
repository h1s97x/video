package com.zenkit.video.data

import android.content.Context
import com.zenkit.video.domain.VideoPreferences
import com.zenkit.video.domain.playback.HistoryCodec
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.PlaybackSpeed

/** 播放历史与倍速设置的 SharedPreferences 持久化（键：`video_prefs` / `history` / `playback_speed`）。 */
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

    companion object {
        const val PREFS_NAME = "video_prefs"
        const val KEY_HISTORY = "history"
        const val KEY_PLAYBACK_SPEED = "playback_speed"
    }
}
