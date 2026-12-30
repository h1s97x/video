package com.zenkit.video.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import com.zenkit.video.domain.playback.SeekPreviewPolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 进度条拖动预览的取帧器（不引入第三方库，也不落盘）：
 * - 用 MediaMetadataRetriever 按视频 Uri + 时间点取最近的关键帧（OPTION_CLOSEST_SYNC），避免逐个解码
 * - API 27+ 直接按预览宽度缩放取帧；旧系统取整帧后再降采样
 * - 内存 LruCache 按 byteCount 计费，容量取堆上限的 1/16；解码失败返回 null，由界面只显示时间气泡
 */
class VideoFrameLoader(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val appContext: Context = context.applicationContext

    private val cache = object : LruCache<String, Bitmap>(budgetBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun budgetBytes(): Int {
        val heapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val budgetKb = (heapKb / CACHE_BUDGET_DIVISOR).coerceAtLeast(2 * 1024)
        return budgetKb * 1024
    }

    /** 同步读取已缓存的预览帧（命中时直接显示，不触发解码）。 */
    fun cached(key: String): Bitmap? = cache.get(key)

    /**
     * 异步取 [videoUri] 在 [positionMs] 处的预览帧；[key] 用于缓存（见 [SeekPreviewPolicy.frameKey]）。
     * 调用线程可被取消，失败返回 null。
     */
    suspend fun load(
        videoUri: String,
        positionMs: Long,
        key: String,
        maxWidthPx: Int = SeekPreviewPolicy.FRAME_MAX_WIDTH_PX,
    ): Bitmap? {
        cache.get(key)?.let { return it }
        return withContext(io) {
            cache.get(key)?.let { return@withContext it }
            val bitmap = runCatching { extract(videoUri, positionMs, maxWidthPx) }
                .getOrNull()
                ?.takeUnless { it.isRecycled }
            if (bitmap != null) cache.put(key, bitmap)
            bitmap
        }
    }

    private fun extract(videoUri: String, positionMs: Long, maxWidthPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, Uri.parse(videoUri))
            val timeUs = positionMs.coerceAtLeast(0L) * 1000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val scaled = extractScaled(retriever, timeUs, maxWidthPx)
                if (scaled != null) return scaled
            }
            val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
            return scaleDown(frame, maxWidthPx)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** API 27+：按预览尺寸直接解码缩放帧（已考虑旋转元数据）；拿不到宽高时返回 null，由调用方回退取整帧。 */
    private fun extractScaled(retriever: MediaMetadataRetriever, timeUs: Long, maxWidthPx: Int): Bitmap? {
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val rotated = rotation == 90 || rotation == 270
        val displayWidth = if (rotated) height else width
        val displayHeight = if (rotated) width else height
        val dstWidth = maxWidthPx.coerceAtLeast(1)
        val dstHeight = (dstWidth.toLong() * displayHeight / displayWidth).toInt().coerceAtLeast(1)
        return retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, dstWidth, dstHeight)
    }

    private fun scaleDown(bitmap: Bitmap, maxWidthPx: Int): Bitmap {
        if (maxWidthPx <= 0 || bitmap.width <= maxWidthPx) return bitmap
        val height = (maxWidthPx.toLong() * bitmap.height / bitmap.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, maxWidthPx, height, true)
    }

    fun clear() {
        cache.evictAll()
    }

    companion object {
        /** 预览帧内存缓存预算占堆上限的比例分母。 */
        const val CACHE_BUDGET_DIVISOR = 16
    }
}
