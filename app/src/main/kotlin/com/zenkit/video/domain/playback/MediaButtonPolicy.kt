package com.zenkit.video.domain.playback

import android.view.KeyEvent

/** 媒体按键（有线耳机 / 蓝牙 / 车载 / 系统媒体控制）映射出的播放命令。 */
enum class MediaButtonCommand { PLAY, PAUSE, TOGGLE, NEXT, PREVIOUS, STOP }

/**
 * 媒体按键 → 播放命令的纯规则：
 * - 只处理按下（ACTION_DOWN）且不是长按重复（repeatCount > 0 忽略），避免一次按键触发多次；
 * - 耳机线控（HEADSETHOOK）与播放暂停键都视为「切换」；
 * - [handlesKey] 之外的键码交回平台默认行为；已接管的键码连同抬起 / 重复事件一并吞掉，避免平台再触发一次。
 */
object MediaButtonPolicy {
    private val handledKeys: Set<Int> = setOf(
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_HEADSETHOOK,
        KeyEvent.KEYCODE_MEDIA_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_STOP,
    )

    /** 该键码是否由应用自己处理（处理的键码不再交给平台默认行为）。 */
    fun handlesKey(keyCode: Int): Boolean = keyCode in handledKeys

    /** 按下且非重复时返回命令；抬起 / 长按重复 / 不认识的键码返回 null。 */
    fun commandFor(keyCode: Int, action: Int, repeatCount: Int): MediaButtonCommand? {
        if (!handlesKey(keyCode)) return null
        if (action != KeyEvent.ACTION_DOWN || repeatCount > 0) return null
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> MediaButtonCommand.PLAY
            KeyEvent.KEYCODE_MEDIA_PAUSE -> MediaButtonCommand.PAUSE
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> MediaButtonCommand.TOGGLE
            KeyEvent.KEYCODE_MEDIA_NEXT -> MediaButtonCommand.NEXT
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> MediaButtonCommand.PREVIOUS
            else -> MediaButtonCommand.STOP
        }
    }
}
