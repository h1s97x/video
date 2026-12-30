package com.zenkit.video.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.SurfaceView
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zenkit.video.data.VideoFrameLoader
import com.zenkit.video.domain.VideoFormatter
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.gesture.GestureMath
import com.zenkit.video.domain.gesture.GestureMode
import com.zenkit.video.domain.gesture.TapZone
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.SeekPreviewPolicy
import com.zenkit.video.domain.playback.SleepTimerOption
import com.zenkit.video.domain.playback.SleepTimerPolicy
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleAlignment
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleFontScale
import com.zenkit.video.domain.subtitle.SubtitleOffset
import com.zenkit.video.domain.subtitle.SubtitleOutline
import com.zenkit.video.domain.subtitle.SubtitleTextColor
import com.zenkit.video.domain.subtitle.SubtitleTrack
import com.zenkit.video.playback.EmbeddedAudioTrack
import com.zenkit.video.playback.EmbeddedTextTrack
import com.zenkit.video.playback.PlaybackPhase
import com.zenkit.video.playback.VideoSurfaceHost
import com.zenkit.video.ui.components.LoadingBlock
import com.zenkit.video.ui.components.VideoIcons
import com.zenkit.video.ui.components.WatchProgressBar
import com.zenkit.video.ui.components.pressBounce
import com.zenkit.video.ui.components.rememberHaptics
import com.zenkit.video.ui.theme.LocalVideoPalette
import com.zenkit.video.ui.theme.VideoMotion
import com.zenkit.video.ui.theme.VideoShapes
import kotlinx.coroutines.delay
import kotlin.math.abs

/** 播放器底部弹出的设置面板。 */
private enum class PlayerSheet { SPEED, QUEUE, SUBTITLE, TIMER, AUDIO }

/** 拖动 / 双击时屏幕上方短暂出现的提示（进度 / 亮度 / 音量）。 */
private data class PlayerHud(val icon: ImageVector?, val label: String, val fraction: Float?)

/** 拖动进度条时预览气泡的宽度：缩略帧 124dp + 左右各 4dp 内边距（用固定值定位，避免首帧测量前偏移）。 */
private val SeekPreviewBubbleWidth = 132.dp

/**
 * 全屏播放器：
 * - 黑底 + 按视频宽高比自适应的 SurfaceView，控制层全部自绘（无 media3-ui）
 * - 手势：单击显隐控制、双击左 / 右 / 中 = 快退 10 秒 / 快进 10 秒 / 播放暂停、长按 2 倍速；
 *   横滑调进度、左半屏竖滑调亮度、右半屏竖滑调音量
 * - 底部控制：进度条、倍速、画面比例、循环模式、A-B 循环、睡眠定时、字幕、音轨（多音轨时）、播放队列；字幕外挂 SRT 叠加显示，可调时间偏移
 * - 进入播放器隐藏系统栏并保持常亮，退出时恢复亮度、系统栏与竖屏方向
 * - 画中画（inPip）：隐藏控制层、手势与提示，只保留画面与字幕；退出小窗恢复控制层
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    route: PlayerRoute,
    viewModel: VideoViewModel,
    surfaceHost: VideoSurfaceHost,
    onClose: () -> Unit,
    frameLoader: VideoFrameLoader? = null,
    modifier: Modifier = Modifier,
    inPip: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    showGestureGuide: Boolean = false,
    onDismissGestureGuide: () -> Unit = {},
) {
    val palette = LocalVideoPalette.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val haptics = rememberHaptics()
    val currentRoute by rememberUpdatedState(route)
    val video = route.currentVideo
    val videoId = video?.id

    // ---------- 本地界面状态 ----------
    var positionMs by remember { mutableStateOf(0L) }
    var timerNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var controlsVisible by remember { mutableStateOf(true) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var hud by remember { mutableStateOf<PlayerHud?>(null) }
    // 顶部栏 / 底部控制栏实测高度：控制层可见时这些区域不触发全屏手势，避免与现有控件冲突
    var topControlHeight by remember { mutableIntStateOf(0) }
    var bottomControlHeight by remember { mutableIntStateOf(0) }
    var dragBlocked by remember { mutableStateOf(false) }
    var dragMode by remember { mutableStateOf(GestureMode.NONE) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var longPressActive by remember { mutableStateOf(false) }
    // 触控锁定（防误触）：锁定后忽略单击以外的手势，点屏幕顶部「解锁」或按返回键恢复
    var touchLocked by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }

    // 手势拖动过程中的临时值
    var startX by remember { mutableFloatStateOf(0f) }
    var totalDx by remember { mutableFloatStateOf(0f) }
    var totalDy by remember { mutableFloatStateOf(0f) }
    var dragStartPosition by remember { mutableLongStateOf(0L) }
    var dragSeekTarget by remember { mutableLongStateOf(0L) }
    var dragStartBrightness by remember { mutableFloatStateOf(0.5f) }
    var dragStartVolume by remember { mutableIntStateOf(0) }

    // 每 250ms 读取一次播放位置：刷新进度、字幕并交给 ViewModel 节流写历史
    LaunchedEffect(videoId) {
        positionMs = 0L
        touchLocked = false
        showUnlock = false
        while (true) {
            val pos = viewModel.currentPositionMs()
            if (dragMode != GestureMode.SEEK && dragFraction == null) positionMs = pos
            timerNowMs = System.currentTimeMillis()
            viewModel.onPositionTick(pos)
            delay(250L)
        }
    }

    // 播放中 3.5 秒无操作自动隐藏控制层；暂停 / 拖动 / 长按倍速 / 弹窗 / 引导层 / 触控锁定 / 播完时保持隐藏或显示
    LaunchedEffect(controlsVisible, route.isPlaying, route.phase, dragMode, sheet, longPressActive, showGestureGuide, touchLocked) {
        if (controlsVisible && route.isPlaying && route.phase == PlaybackPhase.READY &&
            dragMode == GestureMode.NONE && sheet == null && !longPressActive && !showGestureGuide && !touchLocked
        ) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // HUD 短暂显示后自动消失；仍在拖动或长按倍速时不隐藏，松手后再开始计时
    LaunchedEffect(hud, dragMode, longPressActive) {
        if (hud != null && dragMode == GestureMode.NONE && !longPressActive) {
            delay(1100L)
            hud = null
        }
    }

    // 底部面板打开时，系统返回键先关闭面板而不是直接退出播放器
    BackHandler(enabled = sheet != null) { sheet = null }

    // 睡眠定时触发：提示一次，并清除已消费的触发标记
    LaunchedEffect(route.sleepTimerFired) {
        val fired = route.sleepTimerFired ?: return@LaunchedEffect
        hud = PlayerHud(
            icon = VideoIcons.Timer,
            label = if (fired == SleepTimerOption.END_OF_VIDEO) "本视频已播完，已停止播放" else "睡眠定时已到，已暂停播放",
            fraction = null,
        )
        viewModel.consumeSleepTimerFired()
    }

    // 首次进入播放器的手势引导层打开时，系统返回键先关闭引导层
    BackHandler(enabled = showGestureGuide && !inPip) { onDismissGestureGuide() }

    // 触控锁定时，系统返回键先解锁而不是退出播放器
    BackHandler(enabled = touchLocked && !inPip) {
        touchLocked = false
        showUnlock = false
        controlsVisible = true
    }

    // 进入画中画：收起控制层 / 面板 / 手势状态；退出小窗回到全屏时恢复控制层
    LaunchedEffect(inPip) {
        if (inPip) {
            sheet = null
            hud = null
            dragMode = GestureMode.NONE
            dragFraction = null
            longPressActive = false
            touchLocked = false
            showUnlock = false
            controlsVisible = false
        } else {
            controlsVisible = true
        }
    }

    // 画面比例变化时同步给播放内核（SurfaceView 的缩放方式由 ExoPlayer 处理）
    LaunchedEffect(route.scaleMode) {
        surfaceHost.setVideoScalingMode(route.scaleMode)
    }

    // 续播提示约 5 秒后自动收起
    LaunchedEffect(videoId, route.resumeFromMs) {
        if (route.resumeFromMs > 0L) {
            delay(5000L)
            viewModel.dismissResumeHint()
        }
    }

    // 进入播放器：不锁定方向、常亮、隐藏系统栏；退出时全部恢复
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        runCatching { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            resetBrightness(window)
            runCatching { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        }
    }

    // ---------- 手动选择字幕文件（SAF） ----------
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.endExternalPicker()
        if (uri != null) {
            // 记住的字幕要在下次打开 / 重启后仍能读取，因此申请持久化读权限；部分提供方不支持，失败时忽略
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = queryDisplayName(context, uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "外挂字幕.srt"
            viewModel.loadSubtitleFromUri(uri.toString(), name)
        }
    }
    val launchSubtitlePicker: () -> Unit = {
        viewModel.beginExternalPicker()
        // 保持 */* ：多数文件提供方把 .srt / .ass 标成 application/octet-stream，按 MIME 过滤会看不到字幕文件
        runCatching { subtitlePicker.launch(arrayOf("*/*")) }.onFailure { viewModel.endExternalPicker() }
    }

    // ---------- 「所有文件访问权限」（Android 11+ 自动匹配 .vtt / .ass 字幕需要） ----------
    var allFilesAccess by remember { mutableStateOf(hasAllFilesAccess()) }
    val allFilesAccessLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val granted = hasAllFilesAccess()
        allFilesAccess = granted
        if (granted) viewModel.retryAutoSubtitle()
    }
    val requestAllFilesAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSettings = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            val ok = runCatching { allFilesAccessLauncher.launch(appSettings) }.isSuccess
            if (!ok) {
                val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                runCatching { allFilesAccessLauncher.launch(fallback) }
            }
        }
    }

    val toggleOrientation: () -> Unit = {
        val isLandscape = activity?.resources?.configuration?.orientation == Configuration.ORIENTATION_LANDSCAPE
        runCatching {
            activity?.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
        hud = PlayerHud(null, if (isLandscape) "已切换为竖屏" else "已切换为横屏", null)
    }

    val unlockTouch: () -> Unit = {
        haptics.tick()
        touchLocked = false
        showUnlock = false
        controlsVisible = true
    }
    val lockTouch: () -> Unit = {
        haptics.tick()
        if (longPressActive) {
            longPressActive = false
            viewModel.stopBoostSpeed()
        }
        sheet = null
        hud = null
        showUnlock = false
        touchLocked = true
        controlsVisible = false
    }

    // 当前字幕文本：选中内嵌轨时显示内核回调的内嵌字幕，否则按时间偏移查外挂字幕
    val subtitle = route.subtitle
    val track = remember(subtitle.cues) { SubtitleTrack(subtitle.cues) }
    val externalCue = if (!route.embeddedActive && subtitle.hasTrack && subtitle.visible) {
        track.cueAt(positionMs, subtitle.offsetMs)
    } else {
        null
    }
    val subtitleText = if (route.embeddedActive) route.embeddedCue else externalCue?.text

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // 1. 画面：原始 / 裁剪 / 铺满由 ExoPlayer 的缩放模式处理
        VideoSurfaceStage(aspect = route.videoAspect, scaleMode = route.scaleMode, host = surfaceHost)

        // 2. 手势层（铺满全屏；画中画小窗不接收手势）
        if (!inPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(videoId, touchLocked, controlsVisible, topControlHeight, bottomControlHeight) {
                        if (touchLocked) {
                            // 触控锁定：只响应单击，用于显示 / 隐藏解锁提示
                            detectTapGestures(onTap = { showUnlock = !showUnlock })
                        } else {
                            detectTapGestures(
                                onTap = { offset ->
                                    val blocked = GestureMath.isControlOverlay(
                                        y = offset.y,
                                        height = size.height.toFloat(),
                                        topBarHeight = topControlHeight.toFloat(),
                                        bottomBarHeight = bottomControlHeight.toFloat(),
                                        controlsVisible = controlsVisible,
                                    )
                                    if (!blocked) {
                                        controlsVisible = if (currentRoute.isPlaying) !controlsVisible else true
                                    }
                                },
                                onLongPress = {
                                    val routeNow = currentRoute
                                    if (routeNow.error == null && routeNow.isPlaying &&
                                        routeNow.phase == PlaybackPhase.READY && routeNow.speed < GestureMath.BOOST_SPEED
                                    ) {
                                        haptics.tick()
                                        longPressActive = true
                                        viewModel.startBoostSpeed()
                                        hud = PlayerHud(null, "${PlaybackSpeed.label(GestureMath.BOOST_SPEED)} 倍速播放中", null)
                                    }
                                },
                                onPress = {
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        if (longPressActive) {
                                            longPressActive = false
                                            viewModel.stopBoostSpeed()
                                            hud = null
                                        }
                                    }
                                },
                                onDoubleTap = { offset ->
                                    val blocked = GestureMath.isControlOverlay(
                                        y = offset.y,
                                        height = size.height.toFloat(),
                                        topBarHeight = topControlHeight.toFloat(),
                                        bottomBarHeight = bottomControlHeight.toFloat(),
                                        controlsVisible = controlsVisible,
                                    )
                                    if (!blocked) {
                                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                        val zone = GestureMath.tapZone(offset.x, widthPx)
                                        if (zone == TapZone.CENTER) {
                                            val ended = currentRoute.phase == PlaybackPhase.ENDED
                                            val wasPlaying = currentRoute.isPlaying
                                            haptics.tick()
                                            viewModel.togglePlayPause()
                                            controlsVisible = true
                                            hud = when {
                                                ended -> PlayerHud(VideoIcons.Play, "重新播放", null)
                                                wasPlaying -> PlayerHud(VideoIcons.Pause, "已暂停", null)
                                                else -> PlayerHud(VideoIcons.Play, "继续播放", null)
                                            }
                                        } else {
                                            val duration = currentRoute.durationMs
                                            val pos = viewModel.currentPositionMs()
                                            val target = GestureMath.tapSeekTarget(pos, zone, duration)
                                            viewModel.seekTo(target)
                                            haptics.tick()
                                            positionMs = target
                                            val prefix = if (zone == TapZone.LEFT) "快退" else "快进"
                                            hud = PlayerHud(
                                                icon = null,
                                                label = "$prefix ${VideoFormatter.formatDuration(abs(target - pos))} · ${VideoFormatter.formatDuration(target)}",
                                                fraction = if (duration > 0L) target.toFloat() / duration else null,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                    .pointerInput(videoId, touchLocked, controlsVisible, topControlHeight, bottomControlHeight) {
                        if (!touchLocked) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragBlocked = GestureMath.isControlOverlay(
                                        y = offset.y,
                                        height = size.height.toFloat(),
                                        topBarHeight = topControlHeight.toFloat(),
                                        bottomBarHeight = bottomControlHeight.toFloat(),
                                        controlsVisible = controlsVisible,
                                    )
                                    dragMode = GestureMode.NONE
                                    startX = offset.x
                                    totalDx = 0f
                                    totalDy = 0f
                                    dragStartPosition = viewModel.currentPositionMs()
                                    dragSeekTarget = dragStartPosition
                                    dragStartBrightness = currentBrightness(activity?.window)
                                    dragStartVolume = audioManager?.let { am ->
                                        runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
                                    } ?: 0
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (!dragBlocked) {
                                        totalDx += dragAmount.x
                                        totalDy += dragAmount.y
                                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                        val heightPx = size.height.toFloat().coerceAtLeast(1f)
                                        if (dragMode == GestureMode.NONE) {
                                            dragMode = GestureMath.detectMode(
                                                totalDx = totalDx,
                                                totalDy = totalDy,
                                                startX = startX,
                                                width = widthPx,
                                                thresholdPx = viewConfiguration.touchSlop * 1.2f,
                                            )
                                        }
                                        when (dragMode) {
                                            GestureMode.SEEK -> {
                                                val duration = currentRoute.durationMs
                                                val target = GestureMath.seekTarget(dragStartPosition, totalDx, widthPx, duration)
                                                dragSeekTarget = target
                                                positionMs = target
                                                val delta = GestureMath.formatDelta(target - dragStartPosition)
                                                hud = PlayerHud(
                                                    icon = null,
                                                    label = "${VideoFormatter.formatDuration(target)} / ${VideoFormatter.formatDuration(duration)} · $delta",
                                                    fraction = if (duration > 0L) target.toFloat() / duration else null,
                                                )
                                            }
                                            GestureMode.BRIGHTNESS -> {
                                                val window = activity?.window
                                                val target = GestureMath.brightnessTarget(
                                                    dragStartBrightness,
                                                    GestureMath.verticalFraction(totalDy, heightPx),
                                                )
                                                applyBrightness(window, target)
                                                hud = PlayerHud(
                                                    icon = VideoIcons.Sun,
                                                    label = "亮度 ${GestureMath.brightnessPercent(target)}%",
                                                    fraction = target,
                                                )
                                            }
                                            GestureMode.VOLUME -> {
                                                val am = audioManager
                                                if (am != null) {
                                                    val max = runCatching { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrDefault(0)
                                                    val target = GestureMath.volumeTarget(
                                                        dragStartVolume,
                                                        GestureMath.verticalFraction(totalDy, heightPx),
                                                        max,
                                                    )
                                                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                                                    hud = PlayerHud(
                                                        icon = VideoIcons.Speaker,
                                                        label = "音量 ${GestureMath.volumePercent(target, max)}%",
                                                        fraction = if (max > 0) target.toFloat() / max else 0f,
                                                    )
                                                }
                                            }
                                            GestureMode.NONE -> Unit
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (!dragBlocked && dragMode == GestureMode.SEEK) {
                                        viewModel.seekTo(dragSeekTarget)
                                        positionMs = dragSeekTarget
                                    }
                                    dragBlocked = false
                                    dragMode = GestureMode.NONE
                                },
                                onDragCancel = {
                                    dragBlocked = false
                                    dragMode = GestureMode.NONE
                                },
                            )
                        }
                    },
            )
        }

        // 触控锁定后的解锁提示：点「解锁」或按返回键恢复控制层与手势
        AnimatedVisibility(
            visible = touchLocked && showUnlock && !inPip,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .padding(top = 96.dp)
                    .clip(VideoShapes.Pill)
                    .background(Color(0xCC000000))
                    .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = VideoIcons.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "触控已锁定",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                val unlockInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "解锁",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .clip(VideoShapes.Pill)
                        .clickable(
                            interactionSource = unlockInteraction,
                            indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                            role = Role.Button,
                            onClick = unlockTouch,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // 3. 错误覆盖层（阻断下层手势；小窗中不显示；退出时保留最后文案淡出）
        val error = route.error
        var lastError by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(error) {
            if (error != null) lastError = error
        }
        AnimatedVisibility(
            visible = error != null && !inPip,
            enter = fadeIn(tween(220)) +
                scaleIn(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.EmphasizedEasing), initialScale = 0.96f),
            exit = fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val shownError = error ?: lastError
            if (shownError != null) {
                ErrorOverlay(
                    message = shownError,
                    onRetry = {
                        val id = route.currentVideo?.id
                        if (id != null) {
                            viewModel.closePlayer()
                            viewModel.openPlayer(route.queue, id)
                        }
                    },
                    onClose = onClose,
                )
            }
        }

        // 4. 字幕叠加层（外挂字幕按自身对齐 / 粗体 / 斜体渲染；内嵌字幕与无样式字幕保持底部居中）
        if (subtitleText != null && error == null) {
            val outlineWidthPx = with(LocalDensity.current) { route.subtitleOutline.widthDp.dp.toPx() }
            val hasOutline = route.subtitleOutline.widthDp > 0f
            val fontSize = route.subtitleFontScale.scaled(if (inPip) 13f else 16f).sp
            val lineHeight = route.subtitleFontScale.scaled(if (inPip) 18f else 23f).sp
            val cue = if (route.embeddedActive) null else externalCue
            val alignment = cue?.alignment ?: SubtitleAlignment.DEFAULT
            val fontWeight = if (cue?.bold == true) FontWeight.Bold else FontWeight.Medium
            val fontStyle = if (cue?.italic == true) FontStyle.Italic else FontStyle.Normal
            val textAlign = when {
                alignment.isLeft -> TextAlign.Start
                alignment.isRight -> TextAlign.End
                else -> TextAlign.Center
            }
            val boxAlignment = when (alignment) {
                SubtitleAlignment.BOTTOM_LEFT -> Alignment.BottomStart
                SubtitleAlignment.BOTTOM_CENTER -> Alignment.BottomCenter
                SubtitleAlignment.BOTTOM_RIGHT -> Alignment.BottomEnd
                SubtitleAlignment.MIDDLE_LEFT -> Alignment.CenterStart
                SubtitleAlignment.MIDDLE_CENTER -> Alignment.Center
                SubtitleAlignment.MIDDLE_RIGHT -> Alignment.CenterEnd
                SubtitleAlignment.TOP_LEFT -> Alignment.TopStart
                SubtitleAlignment.TOP_CENTER -> Alignment.TopCenter
                SubtitleAlignment.TOP_RIGHT -> Alignment.TopEnd
            }
            val positionModifier = when {
                alignment.isTop ->
                    Modifier
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = if (inPip) 8.dp else 72.dp)
                alignment.isMiddle -> Modifier.padding(start = 20.dp, end = 20.dp)
                else ->
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = if (inPip) 8.dp else 104.dp)
            }
            Box(
                modifier = Modifier
                    .align(boxAlignment)
                    .then(positionModifier)
                    .then(
                        if (route.subtitleBackground == SubtitleBackground.NONE) {
                            Modifier
                        } else {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(route.subtitleBackground.argb))
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (hasOutline) {
                    Text(
                        text = subtitleText,
                        color = Color(route.subtitleOutline.argb),
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontWeight = fontWeight,
                        fontStyle = fontStyle,
                        textAlign = textAlign,
                        style = TextStyle(drawStyle = Stroke(width = outlineWidthPx)),
                    )
                }
                Text(
                    text = subtitleText,
                    color = Color(route.subtitleTextColor.argb),
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    textAlign = textAlign,
                    style = TextStyle(
                        shadow = if (hasOutline) {
                            null
                        } else {
                            Shadow(color = Color.Black, offset = Offset(0f, 2f), blurRadius = 6f)
                        },
                    ),
                )
            }
        }

        // 5. 缓冲指示
        val buffering = route.phase == PlaybackPhase.BUFFERING && error == null
        if (buffering && !inPip) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(44.dp),
                color = Color.White,
                strokeWidth = 3.dp,
            )
        }

        // 6. 顶部栏：返回 / 标题与序号 / 横竖屏（从上滑入淡入，收起时上滑淡出）
        AnimatedVisibility(
            visible = controlsVisible && error == null && !inPip && !touchLocked,
            enter = fadeIn(tween(VideoMotion.FAST_MS)) +
                slideInVertically(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.StandardEasing)) { -it / 5 },
            exit = fadeOut(tween(VideoMotion.FAST_MS)) +
                slideOutVertically(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.StandardEasing)) { -it / 5 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { topControlHeight = it.height }
                    .background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundGlassButton(
                    icon = VideoIcons.Back,
                    contentDescription = "返回",
                    onClick = onClose,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video?.displayTitle.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    val meta = if (video != null) "${VideoFormatter.formatMeta(video)} · ${video.folderLabel}" else ""
                    Text(
                        text = "${route.index + 1} / ${route.queue.size}" + if (meta.isNotEmpty()) " · $meta" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (onEnterPip != null) {
                    RoundGlassButton(
                        icon = VideoIcons.Pip,
                        contentDescription = "画中画",
                        onClick = onEnterPip,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                RoundGlassButton(
                    icon = VideoIcons.Rotate,
                    contentDescription = "横竖屏切换",
                    onClick = toggleOrientation,
                )
                Spacer(Modifier.width(8.dp))
                RoundGlassButton(
                    icon = VideoIcons.Lock,
                    contentDescription = "锁定触控",
                    onClick = lockTouch,
                )
            }
        }

        // 7. 中间播放控制：上一首 / 播放暂停（播完为重播）/ 下一首（淡入微放大，收起时缩小淡出）
        val showTransport = error == null && !buffering && !inPip && !touchLocked &&
            (controlsVisible || route.phase == PlaybackPhase.ENDED)
        AnimatedVisibility(
            visible = showTransport,
            enter = fadeIn(tween(VideoMotion.FAST_MS)) +
                scaleIn(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.EmphasizedEasing), initialScale = 0.88f),
            exit = fadeOut(tween(VideoMotion.FAST_MS)) +
                scaleOut(tween(VideoMotion.FAST_MS, easing = VideoMotion.StandardEasing), targetScale = 0.92f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                TransportButton(
                    icon = VideoIcons.SkipPrevious,
                    contentDescription = "上一首",
                    enabled = route.hasMultiple,
                    onClick = {
                        haptics.tick()
                        viewModel.previous()
                    },
                )
                val ended = route.phase == PlaybackPhase.ENDED
                val bigIcon = when {
                    ended -> VideoIcons.Rotate
                    route.isPlaying -> VideoIcons.Pause
                    else -> VideoIcons.Play
                }
                val bigDesc = when {
                    ended -> "重播"
                    route.isPlaying -> "暂停"
                    else -> "播放"
                }
                TransportButton(
                    icon = bigIcon,
                    contentDescription = bigDesc,
                    enabled = true,
                    size = 68.dp,
                    iconSize = 30.dp,
                    filled = true,
                    onClick = {
                        haptics.tick()
                        viewModel.togglePlayPause()
                    },
                )
                TransportButton(
                    icon = VideoIcons.SkipNext,
                    contentDescription = "下一首",
                    enabled = route.hasMultiple,
                    onClick = {
                        haptics.tick()
                        viewModel.next()
                    },
                )
            }
        }

        // 8. 底部控制：进度条 + 倍速 / 循环 / 字幕 / 队列（从下滑入淡入，收起时下滑淡出）
        AnimatedVisibility(
            visible = controlsVisible && error == null && !inPip && !touchLocked,
            enter = fadeIn(tween(VideoMotion.FAST_MS)) +
                slideInVertically(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.StandardEasing)) { it / 6 },
            exit = fadeOut(tween(VideoMotion.FAST_MS)) +
                slideOutVertically(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.StandardEasing)) { it / 6 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val duration = route.durationMs
            val sliderValue = dragFraction ?: if (duration > 0L) {
                (positionMs.coerceIn(0L, duration).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val shownPosition = dragFraction?.let { (it * duration).toLong() } ?: positionMs
            // 拖动进度条时的预览：时间气泡 + 防抖后取出的缩略帧（取帧失败只显示时间）
            val previewTargetMs = dragFraction?.takeIf { duration > 0L }?.let { SeekPreviewPolicy.targetMs(it, duration) }
            val previewTimeMs = previewTargetMs?.let { SeekPreviewPolicy.frameTimeMs(it) }
            val previewKey = if (video != null && previewTimeMs != null) {
                SeekPreviewPolicy.frameKey(video.id, previewTimeMs)
            } else {
                null
            }
            var previewFrame by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
            LaunchedEffect(previewKey) {
                if (previewKey == null || previewTimeMs == null || video == null || frameLoader == null) {
                    previewFrame = null
                    return@LaunchedEffect
                }
                val cached = frameLoader.cached(previewKey)
                if (cached == null) delay(SeekPreviewPolicy.DEBOUNCE_MS)
                val bitmap = cached ?: frameLoader.load(video.contentUri, previewTimeMs, previewKey)
                if (bitmap != null) previewFrame = previewKey to bitmap
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { bottomControlHeight = it.height }
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3000000))))
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = VideoFormatter.formatDuration(shownPosition),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.width(46.dp),
                    )
                    var sliderWidthPx by remember { mutableIntStateOf(0) }
                    var bubbleHeightPx by remember { mutableIntStateOf(0) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .onSizeChanged { sliderWidthPx = it.width },
                    ) {
                        Slider(
                            value = sliderValue,
                            onValueChange = { dragFraction = it },
                            onValueChangeFinished = {
                                val fraction = dragFraction
                                dragFraction = null
                                if (fraction != null && duration > 0L) {
                                    val target = SeekPreviewPolicy.targetMs(fraction, duration)
                                    viewModel.seekTo(target)
                                    positionMs = target
                                }
                            },
                            enabled = duration > 0L,
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                disabledThumbColor = Color.White.copy(alpha = 0.4f),
                                disabledActiveTrackColor = Color.White.copy(alpha = 0.4f),
                                disabledInactiveTrackColor = Color.White.copy(alpha = 0.2f),
                            ),
                        )
                        if (previewTargetMs != null && previewKey != null) {
                            val density = LocalDensity.current
                            val bubbleWidthPx = with(density) { SeekPreviewBubbleWidth.roundToPx() }
                            val gapPx = with(density) { 6.dp.roundToPx() }
                            val offsetX = SeekPreviewPolicy.bubbleOffsetPx(dragFraction ?: 0f, sliderWidthPx, bubbleWidthPx)
                            val offsetY = -(bubbleHeightPx + gapPx)
                            SeekPreviewBubble(
                                targetMs = previewTargetMs,
                                frame = previewFrame?.takeIf { it.first == previewKey }?.second,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset { IntOffset(offsetX, offsetY) }
                                    .onSizeChanged { bubbleHeightPx = it.height },
                            )
                        }
                    }
                    Text(
                        text = VideoFormatter.formatDuration(duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(46.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassChip(
                        text = PlaybackSpeed.label(route.speed),
                        icon = null,
                        active = !PlaybackSpeed.isDefault(route.speed) || longPressActive,
                        onClick = { sheet = PlayerSheet.SPEED },
                    )
                    GlassChip(
                        text = "上一帧",
                        icon = null,
                        active = false,
                        onClick = {
                            viewModel.stepFrame(forward = false)
                            hud = PlayerHud(null, "上一帧", null)
                        },
                    )
                    GlassChip(
                        text = "下一帧",
                        icon = null,
                        active = false,
                        onClick = {
                            viewModel.stepFrame(forward = true)
                            hud = PlayerHud(null, "下一帧", null)
                        },
                    )
                    GlassChip(
                        text = "画面 ${route.scaleMode.label}",
                        icon = null,
                        active = route.scaleMode != VideoScaleMode.DEFAULT,
                        onClick = {
                            val next = route.scaleMode.next()
                            viewModel.setScaleMode(next)
                            hud = PlayerHud(null, "画面比例：${next.label}", null)
                        },
                    )
                    GlassChip(
                        text = route.repeatMode.label,
                        icon = if (route.repeatMode == RepeatMode.ONE) VideoIcons.RepeatOne else VideoIcons.RepeatAll,
                        active = route.repeatMode != RepeatMode.OFF,
                        onClick = viewModel::cycleRepeat,
                    )
                    GlassChip(
                        text = when {
                            route.abLoop.isActive -> "A-B 循环中"
                            route.abLoop.hasA -> "A-B 设 B 点"
                            else -> "A-B"
                        },
                        icon = null,
                        active = route.abLoop.hasA,
                        onClick = {
                            val mark = viewModel.toggleAbLoop()
                            if (mark != null) {
                                val a = mark.state.aMs
                                val b = mark.state.bMs
                                hud = PlayerHud(
                                    icon = null,
                                    label = when {
                                        mark.rejected -> "B 点需晚于 A 点至少 1 秒"
                                        mark.state.isActive && a != null && b != null ->
                                            "A-B 循环 ${VideoFormatter.formatDuration(a)} – ${VideoFormatter.formatDuration(b)}"
                                        mark.state.hasA && a != null ->
                                            "已设 A 点 ${VideoFormatter.formatDuration(a)}，再点设 B 点"
                                        else -> "已取消 A-B 循环"
                                    },
                                    fraction = null,
                                )
                            }
                        },
                    )
                    val timerRemaining = SleepTimerPolicy.remainingMs(route.sleepTimer, timerNowMs)
                    GlassChip(
                        text = when {
                            route.sleepTimer.option == SleepTimerOption.END_OF_VIDEO -> "定时 播完本视频"
                            route.sleepTimer.option.isTimed -> "定时 ${VideoFormatter.formatDuration(timerRemaining)}"
                            else -> "定时"
                        },
                        icon = VideoIcons.Timer,
                        active = route.sleepTimer.active,
                        onClick = { sheet = PlayerSheet.TIMER },
                    )
                    if (route.hasMultipleAudio) {
                        val audioIndex = route.audioTracks.indexOfFirst { it.selected }
                        GlassChip(
                            text = if (audioIndex >= 0) "音轨 ${audioIndex + 1}" else "音轨",
                            icon = VideoIcons.Speaker,
                            active = false,
                            onClick = { sheet = PlayerSheet.AUDIO },
                        )
                    }
                    GlassChip(
                        text = when {
                            !route.hasAnySubtitle -> "字幕"
                            route.hasVisibleSubtitle -> "字幕 开"
                            else -> "字幕 关"
                        },
                        icon = VideoIcons.Caption,
                        active = route.hasVisibleSubtitle,
                        onClick = { sheet = PlayerSheet.SUBTITLE },
                    )
                    GlassChip(
                        text = "队列 ${route.queue.size}",
                        icon = VideoIcons.Queue,
                        active = false,
                        onClick = { sheet = PlayerSheet.QUEUE },
                    )
                }
            }
        }

        // 9. 续播提示：轻推滑入淡入，收起时回落淡出（退出动画期间保留最后时间）
        var lastResumeMs by remember { mutableStateOf(route.resumeFromMs) }
        LaunchedEffect(route.resumeFromMs) {
            if (route.resumeFromMs > 0L) lastResumeMs = route.resumeFromMs
        }
        AnimatedVisibility(
            visible = route.resumeFromMs > 0L && error == null && !inPip && !touchLocked,
            enter = fadeIn(tween(200)) +
                slideInVertically(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.EmphasizedEasing)) { -it / 2 },
            exit = fadeOut(tween(VideoMotion.FAST_MS)) +
                slideOutVertically(tween(VideoMotion.FAST_MS, easing = VideoMotion.StandardEasing)) { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 64.dp)
                    .clip(VideoShapes.Pill)
                    .background(Color(0xCC000000))
                    .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已从 ${VideoFormatter.formatDuration(if (route.resumeFromMs > 0L) route.resumeFromMs else lastResumeMs)} 继续播放",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                val restartInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "从头播放",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .clip(VideoShapes.Pill)
                        .clickable(
                            interactionSource = restartInteraction,
                            indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                            role = Role.Button,
                            onClick = {
                                haptics.tick()
                                viewModel.restartCurrent()
                                positionMs = 0L
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // 10. 手势 / 双击 / 横竖屏 HUD：淡入微放大，消失时保留最后内容缩退淡出
        var lastHud by remember { mutableStateOf<PlayerHud?>(null) }
        LaunchedEffect(hud) {
            if (hud != null) lastHud = hud
        }
        AnimatedVisibility(
            visible = hud != null && error == null && !inPip,
            enter = fadeIn(tween(120)) +
                scaleIn(tween(VideoMotion.FAST_MS, easing = VideoMotion.EmphasizedEasing), initialScale = 0.92f),
            exit = fadeOut(tween(140)) +
                scaleOut(tween(140, easing = VideoMotion.StandardEasing), targetScale = 0.94f),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            val currentHud = hud ?: lastHud
            if (currentHud != null) {
                Row(
                    modifier = Modifier
                        .padding(top = 96.dp)
                        .clip(VideoShapes.Inset)
                        .background(Color(0xB3000000))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentHud.icon != null) {
                        Icon(
                            imageVector = currentHud.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Color.White,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Column {
                        Text(
                            text = currentHud.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                        )
                        val fraction = currentHud.fraction
                        if (fraction != null) {
                            Spacer(Modifier.height(6.dp))
                            WatchProgressBar(
                                fraction = fraction,
                                modifier = Modifier.width(120.dp),
                                height = 3.dp,
                                trackColor = Color(0x4DFFFFFF),
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // 11. 倍速 / 睡眠定时 / 队列 / 字幕面板
        val currentSheet = sheet
        if (currentSheet != null && error == null && !inPip) {
            ModalBottomSheet(
                onDismissRequest = { sheet = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = VideoShapes.Sheet,
                containerColor = palette.surfaceHigh,
                contentColor = palette.text,
                dragHandle = { BottomSheetDefaults.DragHandle(color = palette.muted.copy(alpha = 0.45f)) },
            ) {
                when (currentSheet) {
                    PlayerSheet.SPEED -> SpeedSheet(
                        current = route.speed,
                        onSelect = { speed ->
                            viewModel.setSpeed(speed)
                            haptics.confirm()
                            sheet = null
                            hud = PlayerHud(null, "倍速 ${PlaybackSpeed.label(speed)}", null)
                        },
                    )
                    PlayerSheet.TIMER -> SleepTimerSheet(
                        current = route.sleepTimer.option,
                        onSelect = { option ->
                            viewModel.setSleepTimer(option)
                            haptics.confirm()
                            sheet = null
                            hud = PlayerHud(
                                icon = if (option == SleepTimerOption.OFF) null else VideoIcons.Timer,
                                label = if (option == SleepTimerOption.OFF) "已关闭睡眠定时" else "睡眠定时：${option.label}",
                                fraction = null,
                            )
                        },
                    )
                    PlayerSheet.QUEUE -> QueueSheet(
                        route = route,
                        onSelect = { index ->
                            viewModel.selectQueueItem(index)
                            sheet = null
                        },
                    )
                    PlayerSheet.SUBTITLE -> SubtitleSheet(
                        subtitle = subtitle,
                        fontScale = route.subtitleFontScale,
                        textColor = route.subtitleTextColor,
                        background = route.subtitleBackground,
                        outline = route.subtitleOutline,
                        embeddedTracks = route.embeddedTracks,
                        selectedEmbeddedTrackId = route.selectedEmbeddedTrackId,
                        onSelectFontScale = viewModel::setSubtitleScale,
                        onSelectTextColor = viewModel::setSubtitleTextColor,
                        onSelectBackground = viewModel::setSubtitleBackground,
                        onSelectOutline = viewModel::setSubtitleOutline,
                        onSelectTrack = viewModel::selectSubtitleTrack,
                        onSelectEmbeddedTrack = viewModel::selectEmbeddedTrack,
                        onToggle = viewModel::toggleSubtitle,
                        onClear = viewModel::clearSubtitle,
                        onPick = launchSubtitlePicker,
                        onOffsetShift = viewModel::shiftSubtitleOffset,
                        onOffsetReset = viewModel::resetSubtitleOffset,
                        allFilesAccess = allFilesAccess,
                        onRequestAllFilesAccess = requestAllFilesAccess,
                    )
                    PlayerSheet.AUDIO -> AudioSheet(
                        tracks = route.audioTracks,
                        onSelect = { track ->
                            viewModel.selectAudioTrack(track.id)
                            haptics.confirm()
                            sheet = null
                            hud = PlayerHud(icon = VideoIcons.Speaker, label = "音轨：${track.label}", fraction = null)
                        },
                    )
                }
            }
        }

        // 12. 首次进入播放器的手势引导层（盖在最上层，画中画与错误时隐藏）
        AnimatedVisibility(
            visible = showGestureGuide && error == null && !inPip,
            enter = fadeIn(tween(VideoMotion.FAST_MS)),
            exit = fadeOut(tween(VideoMotion.FAST_MS)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            GestureGuide(
                onDismiss = {
                    haptics.tick()
                    onDismissGestureGuide()
                },
            )
        }
    }
}

// ---------- 手势引导 ----------

/** 首次进入播放器时的手势说明卡片：点「知道了」、点遮罩或按返回键关闭，之后不再显示。 */
@Composable
private fun GestureGuide(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val buttonInteraction = remember { MutableInteractionSource() }
    val tips = listOf(
        "单击" to "显示或隐藏控制层",
        "双击左 / 右侧" to "快退 / 快进 10 秒",
        "双击中间" to "暂停 / 继续播放",
        "长按屏幕" to "临时 2 倍速，松开恢复",
        "横滑" to "调整播放进度",
        "竖滑" to "左半屏亮度，右半屏音量",
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
                .clip(VideoShapes.Sheet)
                .background(palette.surfaceHigh)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = "手势与操作",
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "这些操作可随时在播放器中使用；控制栏与面板区域不会触发手势",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tips.forEach { (title, desc) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.text,
                            modifier = Modifier.width(104.dp),
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(VideoShapes.Pill)
                    .background(palette.accent)
                    .clickable(
                        interactionSource = buttonInteraction,
                        indication = ripple(color = Color.White.copy(alpha = 0.2f)),
                        role = Role.Button,
                        onClick = onDismiss,
                    )
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "知道了",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}

// ---------- 画面 ----------

/**
 * 黑底全屏，按视频宽高比居中放置 SurfaceView，并把画面句柄交给播放内核。
 * - 原始：按视频宽高比适配的尺寸（ExoPlayer FIT）
 * - 裁剪：全屏尺寸 + ExoPlayer 居中裁剪缩放
 * - 铺满：适配尺寸 + 非等比拉满全屏（SurfaceView 自身缩放）
 */
@Composable
private fun VideoSurfaceStage(
    aspect: Float,
    scaleMode: VideoScaleMode,
    host: VideoSurfaceHost,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val safeAspect = if (aspect.isFinite() && aspect > 0.1f) aspect else VideoItem.DEFAULT_ASPECT
        val fitWidth: Dp
        val fitHeight: Dp
        if (maxWidth / maxHeight > safeAspect) {
            fitHeight = maxHeight
            fitWidth = maxHeight * safeAspect
        } else {
            fitWidth = maxWidth
            fitHeight = maxWidth / safeAspect
        }
        val width = if (scaleMode == VideoScaleMode.CROP) maxWidth else fitWidth
        val height = if (scaleMode == VideoScaleMode.CROP) maxHeight else fitHeight
        var stretchX = 1f
        var stretchY = 1f
        if (scaleMode == VideoScaleMode.STRETCH) {
            if (fitWidth.value > 0f) stretchX = maxWidth / fitWidth
            if (fitHeight.value > 0f) stretchY = maxHeight / fitHeight
        }
        AndroidView(
            factory = { ctx -> SurfaceView(ctx).also { host.setSurfaceView(it) } },
            onRelease = { host.setSurfaceView(null) },
            modifier = Modifier
                .size(width, height)
                .graphicsLayer {
                    scaleX = stretchX
                    scaleY = stretchY
                },
        )
    }
}

// ---------- 播放器内的小组件 ----------

/** 深色半透明圆形按钮（播放器顶栏用）。 */
@Composable
private fun RoundGlassButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    Box(
        modifier = modifier
            .size(42.dp)
            .pressBounce(interaction, pressedScale = 0.86f)
            .clip(CircleShape)
            .background(Color(0x59000000))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(21.dp),
            tint = Color.White,
        )
    }
}

/** 播放控制按钮：filled 用于中间主按钮（白底黑图标），其余为深色半透明底白图标。 */
@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    iconSize: Dp = 26.dp,
    filled: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressBounce(interaction, pressedScale = 0.88f, enabled = enabled)
            .clip(CircleShape)
            .background(if (filled) Color(0xE6FFFFFF) else Color(0x59000000))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (filled) Color.Black.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.22f)),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { alpha = if (enabled) 1f else 0.35f },
            tint = if (filled) Color(0xFF141414) else Color.White,
        )
    }
}

/** 底部功能胶囊：选中态白底黑字，未选中深色半透明底白字。 */
@Composable
private fun GlassChip(
    text: String,
    icon: ImageVector?,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberHaptics()
    val contentColor = if (active) Color(0xFF141414) else Color.White
    Row(
        modifier = modifier
            .pressBounce(interaction, pressedScale = 0.92f)
            .clip(VideoShapes.Pill)
            .background(if (active) Color(0xE6FFFFFF) else Color(0x59000000))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (active) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.2f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor,
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** 进度条拖动预览：缩略帧（取到后显示）+ 目标时间；取帧失败或尚未返回时只显示时间。 */
@Composable
private fun SeekPreviewBubble(
    targetMs: Long,
    frame: Bitmap?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE6141414))
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (frame != null) {
            Image(
                bitmap = frame.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 124.dp, height = 70.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
        }
        Text(
            text = VideoFormatter.formatDuration(targetMs),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        )
    }
}

/** 无法播放时的覆盖层：提示文案 + 重试（重新打开当前视频）/ 返回。 */
@Composable
private fun ErrorOverlay(
    message: String,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .clickable(interactionSource = interaction, indication = null, onClick = {}),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(Color(0x33FFFFFF)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = VideoIcons.Film,
                contentDescription = null,
                modifier = Modifier.size(34.dp),
                tint = Color.White,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "可能是文件已损坏或格式不受支持",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorButton(text = "重试", primary = true, onClick = onRetry)
            ErrorButton(text = "返回", primary = false, onClick = onClose)
        }
    }
}

@Composable
private fun ErrorButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressBounce(interaction, pressedScale = 0.94f)
            .clip(VideoShapes.Pill)
            .background(if (primary) Color.White else Color(0x33FFFFFF))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = if (primary) Color.Black.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 28.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (primary) Color(0xFF141414) else Color.White,
        )
    }
}

// ---------- 底部面板 ----------

@Composable
private fun SpeedSheet(
    current: Float,
    onSelect: (Float) -> Unit,
) {
    val palette = LocalVideoPalette.current
    val selectedSpeed = PlaybackSpeed.sanitize(current)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "播放倍速",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            if (!PlaybackSpeed.isDefault(selectedSpeed)) {
                val resetInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "恢复 1.0×",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .clip(VideoShapes.Pill)
                        .clickable(
                            interactionSource = resetInteraction,
                            indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                            role = Role.Button,
                            onClick = { onSelect(PlaybackSpeed.DEFAULT) },
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "设置后会应用到当前视频，下次打开视频也会沿用",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(12.dp))
        PlaybackSpeed.OPTIONS.forEach { option ->
            val selected = abs(option - selectedSpeed) < 0.001f
            val interaction = remember(option) { MutableInteractionSource() }
            val haptics = rememberHaptics()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressBounce(interaction, pressedScale = 0.97f)
                    .clip(VideoShapes.Inset)
                    .background(if (selected) palette.accentSoft else Color.Transparent)
                    .selectable(
                        selected = selected,
                        interactionSource = interaction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                        role = Role.RadioButton,
                        onClick = {
                            if (selected) haptics.tick()
                            onSelect(option)
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = PlaybackSpeed.label(option),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (selected) palette.onAccentSoft else palette.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = PlaybackSpeed.hint(option),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = VideoIcons.Check,
                        contentDescription = "当前倍速",
                        modifier = Modifier.size(18.dp),
                        tint = palette.accent,
                    )
                }
            }
        }
    }
}

/** 内嵌音轨列表：多语言 / 多声道影片可在此切换，当前项高亮且不可重复点击。 */
@Composable
private fun AudioSheet(
    tracks: List<EmbeddedAudioTrack>,
    onSelect: (EmbeddedAudioTrack) -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Text(
            text = "音轨",
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "视频文件自带 ${tracks.size} 条音轨，点按立即切换",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(12.dp))
        tracks.forEach { track ->
            val selected = track.selected
            val interaction = remember(track.id) { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressBounce(interaction, pressedScale = 0.97f)
                    .clip(VideoShapes.Inset)
                    .background(if (selected) palette.accentSoft else Color.Transparent)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                        enabled = !selected,
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onSelect(track)
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.label,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) palette.onAccentSoft else palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "内嵌音轨",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                    )
                }
                Text(
                    text = if (selected) "当前" else "切换",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.accent else palette.muted,
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SleepTimerSheet(
    current: SleepTimerOption,
    onSelect: (SleepTimerOption) -> Unit,
) {
    val palette = LocalVideoPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Text(
            text = "睡眠定时",
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "倒计时从此刻开始，到点自动暂停播放；退出播放器后定时失效",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(12.dp))
        (listOf(SleepTimerOption.OFF) + SleepTimerOption.CHOICES).forEach { option ->
            val selected = option == current
            val interaction = remember(option) { MutableInteractionSource() }
            val haptics = rememberHaptics()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressBounce(interaction, pressedScale = 0.97f)
                    .clip(VideoShapes.Inset)
                    .background(if (selected) palette.accentSoft else Color.Transparent)
                    .selectable(
                        selected = selected,
                        interactionSource = interaction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                        role = Role.RadioButton,
                        onClick = {
                            if (selected) haptics.tick()
                            onSelect(option)
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (option == SleepTimerOption.OFF) "关闭" else option.label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (selected) palette.onAccentSoft else palette.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = sleepTimerHint(option),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = VideoIcons.Check,
                        contentDescription = "当前定时",
                        modifier = Modifier.size(18.dp),
                        tint = palette.accent,
                    )
                }
            }
        }
    }
}

/** 睡眠定时某一项右侧的说明文案。 */
private fun sleepTimerHint(option: SleepTimerOption): String = when (option) {
    SleepTimerOption.OFF -> "不使用定时"
    SleepTimerOption.END_OF_VIDEO -> "播完当前视频即暂停"
    else -> "到点暂停播放"
}

@Composable
private fun QueueSheet(
    route: PlayerRoute,
    onSelect: (Int) -> Unit,
) {
    val palette = LocalVideoPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "播放队列",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "共 ${route.queue.size} 个 · 当前第 ${route.index + 1} 个",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "点击任意一项立即切换播放，点当前项从头重播",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            itemsIndexed(items = route.queue, key = { _, item -> item.id }) { index, item ->
                val current = index == route.index
                val interaction = remember(item.id) { MutableInteractionSource() }
                val haptics = rememberHaptics()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .pressBounce(interaction, pressedScale = 0.97f)
                        .clip(VideoShapes.Tile)
                        .background(if (current) palette.accentSoft else Color.Transparent)
                        .clickable(
                            interactionSource = interaction,
                            indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                            role = Role.Button,
                            onClick = {
                                haptics.tick()
                                onSelect(index)
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        if (current) {
                            Icon(
                                imageVector = VideoIcons.Play,
                                contentDescription = "正在播放",
                                modifier = Modifier.size(15.dp),
                                tint = palette.accent,
                            )
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.muted,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (current) palette.onAccentSoft else palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "${VideoFormatter.formatDuration(item.durationMs)} · ${item.folderLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleSheet(
    subtitle: SubtitleState,
    fontScale: SubtitleFontScale,
    textColor: SubtitleTextColor,
    background: SubtitleBackground,
    outline: SubtitleOutline,
    embeddedTracks: List<EmbeddedTextTrack>,
    selectedEmbeddedTrackId: String?,
    onSelectFontScale: (SubtitleFontScale) -> Unit,
    onSelectTextColor: (SubtitleTextColor) -> Unit,
    onSelectBackground: (SubtitleBackground) -> Unit,
    onSelectOutline: (SubtitleOutline) -> Unit,
    onSelectTrack: (String) -> Unit,
    onSelectEmbeddedTrack: (String?) -> Unit,
    onToggle: () -> Unit,
    onClear: () -> Unit,
    onPick: () -> Unit,
    onOffsetShift: (Int) -> Unit,
    onOffsetReset: () -> Unit,
    allFilesAccess: Boolean,
    onRequestAllFilesAccess: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
    ) {
        Text(text = "字幕", style = MaterialTheme.typography.titleLarge, color = palette.text)
        Spacer(Modifier.height(12.dp))
        when {
            subtitle.loading -> Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                LoadingBlock("正在加载字幕…")
            }
            subtitle.hasTrack -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(VideoShapes.Inset)
                        .background(palette.surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = subtitle.fileName ?: "外挂字幕",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${subtitle.cues.size} 条字幕" + if (subtitle.autoDetected) " · 自动匹配同名文件" else " · 手动选择",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                    Switch(
                        checked = subtitle.visible,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent,
                            uncheckedThumbColor = palette.muted,
                            uncheckedTrackColor = palette.surfaceAlt,
                            uncheckedBorderColor = palette.hairline,
                        ),
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (subtitle.canSwitch) {
                    SubtitleTrackList(
                        tracks = subtitle.tracks,
                        selectedId = subtitle.selectedTrack?.id,
                        onSelect = onSelectTrack,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                SubtitleOffsetControl(
                    offsetMs = subtitle.offsetMs,
                    onShift = onOffsetShift,
                    onReset = onOffsetReset,
                )
                Spacer(Modifier.height(8.dp))
                val clearInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "关闭字幕",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.danger,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressBounce(clearInteraction, pressedScale = 0.97f)
                        .clip(VideoShapes.Inset)
                        .clickable(
                            interactionSource = clearInteraction,
                            indication = ripple(color = palette.danger.copy(alpha = 0.15f)),
                            role = Role.Button,
                            onClick = {
                                haptics.tick()
                                onClear()
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
            else -> {
                Text(
                    text = "当前视频没有字幕。可以把同名的 .srt / .vtt / .ass 字幕文件放在视频所在目录，或手动选择字幕文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(VideoShapes.Inset)
                        .background(palette.surface)
                        .padding(14.dp),
                )
                // Android 11+ 上 .vtt / .ass 是非媒体文件，未授权「所有文件访问」时应用读取不到，给出可选引导
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !allFilesAccess) {
                    Spacer(Modifier.height(8.dp))
                    val accessInteraction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(VideoShapes.Inset)
                            .background(palette.surfaceAlt)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "系统限制：Android 11 及以上只能自动读取 .srt 字幕；.vtt / .ass 需要开启「所有文件访问权限」后才能自动匹配，否则请手动选择字幕文件。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "开启所有文件访问权限",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            modifier = Modifier
                                .pressBounce(accessInteraction, pressedScale = 0.96f)
                                .clip(VideoShapes.Pill)
                                .clickable(
                                    interactionSource = accessInteraction,
                                    indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                                    role = Role.Button,
                                    onClick = {
                                        haptics.tick()
                                        onRequestAllFilesAccess()
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        if (embeddedTracks.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            EmbeddedTrackSection(
                tracks = embeddedTracks,
                selectedId = selectedEmbeddedTrackId,
                onSelect = onSelectEmbeddedTrack,
            )
        }
        Spacer(Modifier.height(8.dp))
        SubtitleStyleControl(
            scale = fontScale,
            textColor = textColor,
            background = background,
            outline = outline,
            onSelectScale = onSelectFontScale,
            onSelectTextColor = onSelectTextColor,
            onSelectBackground = onSelectBackground,
            onSelectOutline = onSelectOutline,
        )
        Spacer(Modifier.height(14.dp))
        val pickInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = VideoShapes.Pill,
                    clip = false,
                    ambientColor = palette.accent.copy(alpha = 0.45f),
                    spotColor = palette.accent.copy(alpha = 0.5f),
                )
                .pressBounce(pickInteraction, pressedScale = 0.96f)
                .clip(VideoShapes.Pill)
                .background(palette.accent)
                .clickable(
                    interactionSource = pickInteraction,
                    indication = ripple(color = palette.onAccent.copy(alpha = 0.2f)),
                    role = Role.Button,
                    onClick = {
                        haptics.tick()
                        onPick()
                    },
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (subtitle.hasTrack) "添加字幕文件（SRT / VTT / ASS）" else "选择字幕文件（SRT / VTT / ASS）",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onAccent,
            )
        }
    }
}

/** 内嵌字幕轨列表：来自视频容器，选择后替代外挂字幕显示。 */
@Composable
private fun EmbeddedTrackSection(
    tracks: List<EmbeddedTextTrack>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(VideoShapes.Inset)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = "内嵌字幕轨（${tracks.size}）",
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
        )
        Spacer(Modifier.height(2.dp))
        val selectedLabel = tracks.firstOrNull { it.id == selectedId }?.label
        Text(
            text = if (selectedLabel != null) {
                "当前：$selectedLabel（由视频文件自带）"
            } else {
                "视频文件自带字幕，选择后替代外挂字幕显示"
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(6.dp))
        tracks.forEach { track ->
            val selected = track.id == selectedId
            val interaction = remember(track.id) { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressBounce(interaction, pressedScale = 0.98f)
                    .clip(VideoShapes.Inset)
                    .background(if (selected) palette.surfaceAlt else Color.Transparent)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                        enabled = !selected,
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onSelect(track.id)
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.accent else palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = if (track.language != null) "${track.language} · 内嵌" else "内嵌"
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                    )
                }
                Text(
                    text = if (selected) "当前" else "切换",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.accent else palette.muted,
                )
            }
            Spacer(Modifier.height(2.dp))
        }
        if (selectedId != null) {
            Spacer(Modifier.height(2.dp))
            val offInteraction = remember { MutableInteractionSource() }
            Text(
                text = "关闭内嵌字幕",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent,
                modifier = Modifier
                    .pressBounce(offInteraction, pressedScale = 0.96f)
                    .clip(VideoShapes.Pill)
                    .clickable(
                        interactionSource = offInteraction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onSelect(null)
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** 外挂字幕轨列表：展示当前视频已加载的多条字幕，点按切换当前显示轨。 */
@Composable
private fun SubtitleTrackList(
    tracks: List<SubtitleTrackInfo>,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(VideoShapes.Inset)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = "外挂字幕轨（${tracks.size}）",
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
        )
        Spacer(Modifier.height(6.dp))
        tracks.forEach { track ->
            val selected = track.id == selectedId
            val interaction = remember(track.id) { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressBounce(interaction, pressedScale = 0.98f)
                    .clip(VideoShapes.Inset)
                    .background(if (selected) palette.surfaceAlt else Color.Transparent)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                        enabled = !selected,
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onSelect(track.id)
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.fileName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.accent else palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.cues.size} 条字幕 · " + if (track.autoDetected) "自动匹配" else "手动选择",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                    )
                }
                Text(
                    text = if (selected) "当前" else "切换",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.accent else palette.muted,
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/** 字幕时间偏移控制：提前 / 复位 / 延后各 0.5 秒，范围 ±30 秒。 */
@Composable
private fun SubtitleOffsetControl(
    offsetMs: Long,
    onShift: (Int) -> Unit,
    onReset: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val canReset = offsetMs != SubtitleOffset.DEFAULT_MS
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(VideoShapes.Inset)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text = "字幕时间偏移", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(2.dp))
        Text(
            text = "字幕和声音对不上时微调，当前：${SubtitleOffset.label(offsetMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OffsetButton(
                text = "提前 0.5 秒",
                enabled = offsetMs > SubtitleOffset.MIN_MS,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptics.tick()
                    onShift(-1)
                },
            )
            OffsetButton(
                text = "复位",
                enabled = canReset,
                modifier = Modifier.weight(0.7f),
                onClick = {
                    haptics.tick()
                    onReset()
                },
            )
            OffsetButton(
                text = "延后 0.5 秒",
                enabled = offsetMs < SubtitleOffset.MAX_MS,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptics.tick()
                    onShift(1)
                },
            )
        }
    }
}

/** 字幕样式控制：字号 / 颜色 / 背景 / 描边，只影响字幕叠加层且跨视频保留。 */
@Composable
private fun SubtitleStyleControl(
    scale: SubtitleFontScale,
    textColor: SubtitleTextColor,
    background: SubtitleBackground,
    outline: SubtitleOutline,
    onSelectScale: (SubtitleFontScale) -> Unit,
    onSelectTextColor: (SubtitleTextColor) -> Unit,
    onSelectBackground: (SubtitleBackground) -> Unit,
    onSelectOutline: (SubtitleOutline) -> Unit,
) {
    val palette = LocalVideoPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(VideoShapes.Inset)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text = "字幕样式", style = MaterialTheme.typography.titleSmall, color = palette.text)
        Spacer(Modifier.height(2.dp))
        Text(
            text = "字号 / 颜色 / 背景 / 描边，只影响字幕叠加层，跨视频保留",
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
        )
        StyleOptionRow(
            label = "字号",
            options = SubtitleFontScale.entries.map { it.label },
            selectedIndex = scale.ordinal,
            onSelect = { onSelectScale(SubtitleFontScale.entries[it]) },
        )
        StyleOptionRow(
            label = "颜色",
            options = SubtitleTextColor.entries.map { it.label },
            selectedIndex = textColor.ordinal,
            onSelect = { onSelectTextColor(SubtitleTextColor.entries[it]) },
        )
        StyleOptionRow(
            label = "背景",
            options = SubtitleBackground.entries.map { it.label },
            selectedIndex = background.ordinal,
            onSelect = { onSelectBackground(SubtitleBackground.entries[it]) },
        )
        StyleOptionRow(
            label = "描边",
            options = SubtitleOutline.entries.map { it.label },
            selectedIndex = outline.ordinal,
            onSelect = { onSelectOutline(SubtitleOutline.entries[it]) },
        )
    }
}

/** 一行横向滚动的样式候选项，当前项高亮且不可重复点击。 */
@Composable
private fun StyleOptionRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.muted)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, option ->
                OffsetButton(
                    text = option,
                    enabled = index != selectedIndex,
                    selected = index == selectedIndex,
                    onClick = {
                        haptics.tick()
                        onSelect(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun OffsetButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val palette = LocalVideoPalette.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressBounce(interaction, pressedScale = 0.96f, enabled = enabled)
            .clip(VideoShapes.Pill)
            .background(if (enabled || selected) palette.surfaceAlt else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = palette.accent.copy(alpha = 0.15f)),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = when {
                selected -> palette.accent
                enabled -> palette.text
                else -> palette.muted.copy(alpha = 0.55f)
            },
            maxLines = 1,
        )
    }
}

// ---------- 系统工具 ----------

/** 是否已授予「所有文件访问权限」（Android 11+ 自动匹配 .vtt / .ass 等非媒体字幕文件用；更低版本恒为 true）。 */
private fun hasAllFilesAccess(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return true
    return runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
}

/** 从 Compose 的 Context 向上找宿主 Activity。 */
private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** 读取窗口当前亮度；窗口未单独设置时按系统亮度估算。 */
private fun currentBrightness(window: Window?): Float {
    val w = window ?: return 0.5f
    val own = w.attributes.screenBrightness
    if (own >= 0f) return own.coerceIn(GestureMath.BRIGHTNESS_MIN, 1f)
    val system = runCatching {
        Settings.System.getInt(w.context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrDefault(128)
    return (system / 255f).coerceIn(GestureMath.BRIGHTNESS_MIN, 1f)
}

/** 只改当前窗口亮度（不申请系统写设置权限），退出播放器时恢复。 */
private fun applyBrightness(window: Window?, brightness: Float) {
    val w = window ?: return
    runCatching {
        val attrs = w.attributes
        attrs.screenBrightness = brightness.coerceIn(GestureMath.BRIGHTNESS_MIN, 1f)
        w.attributes = attrs
    }
}

private fun resetBrightness(window: Window?) {
    val w = window ?: return
    runCatching {
        val attrs = w.attributes
        attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        w.attributes = attrs
    }
}

/** 查询系统文件选择器返回文件的显示名。 */
private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()
