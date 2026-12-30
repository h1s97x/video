package com.zenkit.video.domain.playback

import android.view.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MediaButtonPolicyTest {

    @Test
    fun downPressMapsToCommands() {
        assertEquals(
            MediaButtonCommand.PLAY,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            MediaButtonCommand.PAUSE,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            MediaButtonCommand.TOGGLE,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            MediaButtonCommand.TOGGLE,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            MediaButtonCommand.NEXT,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            MediaButtonCommand.PREVIOUS,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            MediaButtonCommand.STOP,
            MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_STOP, KeyEvent.ACTION_DOWN, 0),
        )
    }

    @Test
    fun releaseAndLongPressRepeatsAreIgnoredButStillHandled() {
        assertNull(MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.ACTION_UP, 0))
        assertNull(MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.ACTION_DOWN, 1))
        assertTrue(MediaButtonPolicy.handlesKey(KeyEvent.KEYCODE_HEADSETHOOK))
        assertTrue(MediaButtonPolicy.handlesKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
    }

    @Test
    fun unknownKeysFallBackToPlatform() {
        assertNull(MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 0))
        assertNull(MediaButtonPolicy.commandFor(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.ACTION_DOWN, 0))
        assertFalse(MediaButtonPolicy.handlesKey(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(MediaButtonPolicy.handlesKey(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD))
    }
}
