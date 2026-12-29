package com.zenkit.video.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionPolicyTest {

    @Test
    fun requestedPermissionsDependOnSdk() {
        assertEquals(listOf(PermissionPolicy.READ_MEDIA_VIDEO, PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED), PermissionPolicy.requested(36))
        assertEquals(listOf(PermissionPolicy.READ_MEDIA_VIDEO, PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED), PermissionPolicy.requested(34))
        assertEquals(listOf(PermissionPolicy.READ_MEDIA_VIDEO), PermissionPolicy.requested(33))
        assertEquals(listOf(PermissionPolicy.READ_EXTERNAL_STORAGE), PermissionPolicy.requested(32))
        assertEquals(listOf(PermissionPolicy.READ_EXTERNAL_STORAGE), PermissionPolicy.requested(26))
    }

    @Test
    fun android14PartialAccessCountsAsAccessButNotFullAccess() {
        val selected = setOf(PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED)
        assertTrue(PermissionPolicy.hasAccess(34, selected))
        assertFalse(PermissionPolicy.hasFullAccess(34, selected))
        assertFalse(PermissionPolicy.hasAccess(34, emptySet()))
    }

    @Test
    fun android13RequiresReadMediaVideo() {
        assertTrue(PermissionPolicy.hasAccess(33, setOf(PermissionPolicy.READ_MEDIA_VIDEO)))
        assertTrue(PermissionPolicy.hasFullAccess(33, setOf(PermissionPolicy.READ_MEDIA_VIDEO)))
        assertFalse(PermissionPolicy.hasAccess(33, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)))
        assertFalse(PermissionPolicy.hasAccess(33, emptySet()))
    }

    @Test
    fun legacyAndroidUsesExternalStorage() {
        assertTrue(PermissionPolicy.hasAccess(32, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)))
        assertTrue(PermissionPolicy.hasFullAccess(26, setOf(PermissionPolicy.READ_EXTERNAL_STORAGE)))
        assertFalse(PermissionPolicy.hasAccess(32, setOf(PermissionPolicy.READ_MEDIA_VIDEO)))
    }

    @Test
    fun notificationPermissionNeededOnAndroid13AndAboveOnly() {
        assertTrue(PermissionPolicy.needsNotificationPermission(33, emptySet()))
        assertTrue(PermissionPolicy.needsNotificationPermission(36, setOf(PermissionPolicy.READ_MEDIA_VIDEO)))
        assertFalse(PermissionPolicy.needsNotificationPermission(33, setOf(PermissionPolicy.POST_NOTIFICATIONS)))
        assertFalse(PermissionPolicy.needsNotificationPermission(32, emptySet()))
        assertFalse(PermissionPolicy.needsNotificationPermission(26, emptySet()))
    }

    @Test
    fun combinedAndPartialGrantsOnAndroid14AndAbove() {
        val both = setOf(PermissionPolicy.READ_MEDIA_VIDEO, PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED)
        assertTrue(PermissionPolicy.hasAccess(35, both))
        assertTrue(PermissionPolicy.hasFullAccess(35, both))

        val videoOnly = setOf(PermissionPolicy.READ_MEDIA_VIDEO)
        assertTrue(PermissionPolicy.hasAccess(34, videoOnly))
        assertTrue(PermissionPolicy.hasFullAccess(34, videoOnly))

        val selectedPlusNotification = setOf(
            PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED,
            PermissionPolicy.POST_NOTIFICATIONS,
        )
        assertTrue(PermissionPolicy.hasAccess(35, selectedPlusNotification))
        assertFalse(PermissionPolicy.hasFullAccess(35, selectedPlusNotification))
        assertTrue(PermissionPolicy.needsNotificationPermission(36, both))

        // Android 13 只认 READ_MEDIA_VIDEO，部分访问标记不生效
        assertFalse(PermissionPolicy.hasAccess(33, setOf(PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED)))
        assertEquals(listOf(PermissionPolicy.READ_MEDIA_VIDEO), PermissionPolicy.requested(33))
    }
}
