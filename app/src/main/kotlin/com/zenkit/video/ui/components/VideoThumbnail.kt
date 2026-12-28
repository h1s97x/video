package com.zenkit.video.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.zenkit.video.data.VideoThumbnailLoader
import com.zenkit.video.ui.theme.LocalVideoPalette
import com.zenkit.video.ui.theme.VideoShapes

/** 全局视频缩略图加载器（内存 LruCache + MediaStore 缩略图）。 */
val LocalThumbnailLoader = staticCompositionLocalOf<VideoThumbnailLoader> {
    error("LocalThumbnailLoader 未提供")
}

/**
 * 视频缩略图：
 * - 首帧直接取内存缓存，未命中时异步加载；加载中显示闪光占位
 * - 加载失败显示静态占位（底色 + 影片图标），不无限闪烁
 */
@Composable
fun VideoThumbnail(
    videoId: Long,
    modifier: Modifier = Modifier,
    shape: Shape = VideoShapes.Thumb,
) {
    val loader = LocalThumbnailLoader.current
    val palette = LocalVideoPalette.current
    var bitmap by remember(videoId) { mutableStateOf(loader.cached(videoId)) }
    var loading by remember(videoId) { mutableStateOf(bitmap == null) }
    LaunchedEffect(videoId) {
        if (bitmap == null) {
            bitmap = runCatching { loader.load(videoId) }.getOrNull()
        }
        loading = false
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.thumbPlaceholder),
        contentAlignment = Alignment.Center,
    ) {
        val frame: Bitmap? = bitmap
        if (frame != null) {
            Image(
                bitmap = frame.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            if (loading) {
                ShimmerBox(modifier = Modifier.matchParentSize(), shape = RectangleShape)
            }
            Icon(
                imageVector = VideoIcons.Film,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = palette.muted.copy(alpha = 0.55f),
            )
        }
    }
}
