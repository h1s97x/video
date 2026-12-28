package com.zenkit.video.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用内视频缩略图加载器（不引入第三方图片库）：
 * - API 29+ 用 ContentResolver.loadThumbnail 取视频帧；旧版用 MediaStore.Video.Thumbnails
 * - LruCache 按 byteCount 计费，容量取堆上限的 1/8
 */
class VideoThumbnailLoader(
    context: Context,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    private val cache = object : LruCache<Long, Bitmap>(budgetBytes()) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }

    private fun budgetBytes(): Int {
        val heapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val budgetKb = (heapKb / 8).coerceAtLeast(4 * 1024)
        return budgetKb * 1024
    }

    /** 同步读取已缓存的缩略图（给 Compose 首帧占位用，不触发解码）。 */
    fun cached(id: Long): Bitmap? = cache.get(id)

    suspend fun load(
        id: Long,
        widthPx: Int = THUMB_WIDTH_PX,
        heightPx: Int = THUMB_HEIGHT_PX,
    ): Bitmap? {
        cache.get(id)?.let { return it }
        return withContext(io) {
            cache.get(id)?.let { return@withContext it }
            val bitmap = runCatching { decode(id, widthPx, heightPx) }.getOrNull()
            if (bitmap != null && !bitmap.isRecycled) cache.put(id, bitmap)
            bitmap
        }
    }

    private fun decode(id: Long, widthPx: Int, heightPx: Int): Bitmap? {
        val uri = Uri.parse("content://media/external/video/media/$id")
        return if (sdkInt >= Build.VERSION_CODES.Q) {
            resolver.loadThumbnail(uri, Size(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1)), null)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Video.Thumbnails.getThumbnail(
                resolver,
                id,
                MediaStore.Video.Thumbnails.MINI_KIND,
                null,
            )
        }
    }

    fun clear() {
        cache.evictAll()
    }

    companion object {
        const val THUMB_WIDTH_PX = 320
        const val THUMB_HEIGHT_PX = 180
    }
}
