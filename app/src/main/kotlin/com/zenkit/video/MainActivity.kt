package com.zenkit.video

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.video.domain.PipPolicy
import com.zenkit.video.playback.PlaybackService
import com.zenkit.video.ui.PlayerRoute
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

    /** 当前是否处于画中画小窗模式（由系统回调更新，Compose 据此隐藏控制层）。 */
    private val pipMode = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as VideoApplication).container
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val inPip = pipMode.value
            val route = state.player
            // 播放状态 / 画面比例变化时同步 PiP 参数：画面比例、播放暂停与上一首 / 下一首按钮、是否允许按 Home 自动进入
            LaunchedEffect(route?.currentVideo?.id, route?.isPlaying, route?.error, route?.videoAspect, inPip) {
                runCatching { setPictureInPictureParams(buildPipParams(route)) }
                    .onFailure { Log.w(TAG, "更新画中画参数失败", it) }
            }
            VideoApp(
                viewModel = viewModel,
                thumbnailLoader = container.thumbnailLoader,
                frameLoader = container.frameLoader,
                surfaceHost = container.player,
                inPip = inPip,
                onEnterPip = if (supportsPip()) ({ enterPip() }) else null,
            )
        }
    }

    /** Android 12 以下没有自动进入画中画能力：按 Home 时在播放中主动进入小窗。 */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
        val route = viewModel.state.value.player ?: return
        if (PipPolicy.canAutoEnter(hasVideo = true, isPlaying = route.isPlaying, hasError = route.error != null)) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode.value = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        // 退到后台 / 画中画 / 切到其他应用：只保存进度；播放继续（前台服务与通知栏可控制），
        // 文件选择器打开期间由 ViewModel 自动跳过。
        viewModel.onAppBackgrounded()
    }

    private fun supportsPip(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    private fun enterPip() {
        if (!supportsPip()) return
        val route = viewModel.state.value.player ?: return
        runCatching { enterPictureInPictureMode(buildPipParams(route)) }
            .onSuccess { Log.i(TAG, "请求进入画中画：accepted=$it") }
            .onFailure { Log.w(TAG, "进入画中画失败", it) }
    }

    /** 构造画中画参数：宽高比夹在系统允许范围内，附带播放暂停 / 上一首 / 下一首按钮。 */
    private fun buildPipParams(route: PlayerRoute?): PictureInPictureParams {
        val (width, height) = PipPolicy.rational(route?.videoAspect ?: PipPolicy.DEFAULT_ASPECT)
        val playing = route?.isPlaying == true
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(width, height))
            .setActions(pipActions(playing))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(
                PipPolicy.canAutoEnter(
                    hasVideo = route != null,
                    isPlaying = playing,
                    hasError = route?.error != null,
                ),
            )
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun pipActions(playing: Boolean): List<RemoteAction> = listOf(
        remoteAction(R.drawable.ic_stat_previous, R.string.action_previous, PlaybackService.ACTION_PREVIOUS, 12),
        remoteAction(
            iconRes = if (playing) R.drawable.ic_stat_pause else R.drawable.ic_stat_play,
            titleRes = if (playing) R.string.action_pause else R.string.action_play,
            action = PlaybackService.ACTION_TOGGLE,
            requestCode = 11,
        ),
        remoteAction(R.drawable.ic_stat_next, R.string.action_next, PlaybackService.ACTION_NEXT, 13),
    )

    private fun remoteAction(iconRes: Int, titleRes: Int, action: String, requestCode: Int): RemoteAction {
        val intent = Intent(this, PlaybackService::class.java).setAction(action)
        val pendingIntent = PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = getString(titleRes)
        return RemoteAction(Icon.createWithResource(this, iconRes), title, title, pendingIntent)
    }

    private companion object {
        const val TAG = "ZenKitVideo"
    }
}
