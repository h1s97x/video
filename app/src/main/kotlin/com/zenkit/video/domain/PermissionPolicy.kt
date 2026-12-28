package com.zenkit.video.domain

/**
 * 视频读取权限策略：
 * - Android 13（API 33）+：READ_MEDIA_VIDEO
 * - Android 14（API 34）+：额外声明 READ_MEDIA_VISUAL_USER_SELECTED，支持「仅选择的视频」部分授权
 * - 旧版：READ_EXTERNAL_STORAGE
 */
object PermissionPolicy {
    const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
    const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"

    fun requested(sdkInt: Int): List<String> = when {
        sdkInt >= 34 -> listOf(READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt >= 33 -> listOf(READ_MEDIA_VIDEO)
        else -> listOf(READ_EXTERNAL_STORAGE)
    }

    fun hasAccess(sdkInt: Int, granted: Set<String>): Boolean = when {
        sdkInt >= 34 -> READ_MEDIA_VISUAL_USER_SELECTED in granted || READ_MEDIA_VIDEO in granted
        sdkInt >= 33 -> READ_MEDIA_VIDEO in granted
        else -> READ_EXTERNAL_STORAGE in granted
    }

    fun hasFullAccess(sdkInt: Int, granted: Set<String>): Boolean = when {
        sdkInt >= 33 -> READ_MEDIA_VIDEO in granted
        else -> READ_EXTERNAL_STORAGE in granted
    }
}
