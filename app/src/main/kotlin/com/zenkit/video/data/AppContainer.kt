package com.zenkit.video.data

import android.content.Context
import com.zenkit.video.playback.ExoPlayerVideoPlayer
import java.io.File

/** 手动依赖注入容器。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val videoSource: MediaStoreVideoSource by lazy { MediaStoreVideoSource(appContext.contentResolver) }
    val preferences: SharedPrefsVideoPreferences by lazy { SharedPrefsVideoPreferences(appContext) }
    val thumbnailLoader: VideoThumbnailLoader by lazy {
        VideoThumbnailLoader(
            appContext,
            diskCache = ThumbnailDiskCache(File(appContext.cacheDir, "thumbnails")),
        )
    }
    val frameLoader: VideoFrameLoader by lazy { VideoFrameLoader(appContext) }
    val player: ExoPlayerVideoPlayer by lazy { ExoPlayerVideoPlayer(appContext) }
}
