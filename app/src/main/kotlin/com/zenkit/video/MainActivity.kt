package com.zenkit.video

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.video.ui.VideoApp
import com.zenkit.video.ui.VideoViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: VideoViewModel by viewModels {
        val container = (application as VideoApplication).container
        viewModelFactory {
            initializer {
                VideoViewModel(
                    repository = container.videoSource,
                    preferences = container.preferences,
                    player = container.player,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VideoApplication).container
        setContent {
            VideoApp(
                viewModel = viewModel,
                thumbnailLoader = container.thumbnailLoader,
                surfaceHost = container.player,
            )
        }
    }

    override fun onStop() {
        super.onStop()
        // 退到后台（或切到其他应用）时暂停播放并保存进度
        viewModel.onAppBackgrounded()
    }
}
