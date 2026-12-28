package com.zenkit.video.data

import android.content.Context
import com.zenkit.video.playback.ExoPlayerVideoPlayer

/** 手动依赖注入容器。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val videoSource: MediaStoreVideoSource by lazy { MediaStoreVideoSource(appContext.contentResolver) }
    val preferences: SharedPrefsVideoPreferences by lazy { SharedPrefsVideoPreferences(appContext) }
    val thumbnailLoader: VideoThumbnailLoader by lazy { VideoThumbnailLoader(appContext) }
    val player: ExoPlayerVideoPlayer by lazy { ExoPlayerVideoPlayer(appContext) }
}
