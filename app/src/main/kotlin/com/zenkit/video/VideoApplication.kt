package com.zenkit.video

import android.app.Application
import com.zenkit.video.data.AppContainer

class VideoApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
