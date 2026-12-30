package com.zenkit.video.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.video.data.VideoFrameLoader
import com.zenkit.video.data.VideoThumbnailLoader
import com.zenkit.video.domain.PermissionPolicy
import com.zenkit.video.playback.VideoSurfaceHost
import com.zenkit.video.ui.components.LocalThumbnailLoader
import com.zenkit.video.ui.theme.LocalVideoPalette
import com.zenkit.video.ui.theme.VideoMotion
import com.zenkit.video.ui.theme.VideoShapes
import com.zenkit.video.ui.theme.VideoTheme

/**
 * 应用根界面：主题 + 缩略图加载器注入 + 权限闸门 + 视频库 + 全屏播放器浮层 + 提示条。
 */
@Composable
fun VideoApp(
    viewModel: VideoViewModel,
    thumbnailLoader: VideoThumbnailLoader,
    frameLoader: VideoFrameLoader,
    surfaceHost: VideoSurfaceHost,
    inPip: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
) {
    VideoTheme {
        CompositionLocalProvider(LocalThumbnailLoader provides thumbnailLoader) {
            VideoContent(
                viewModel = viewModel,
                frameLoader = frameLoader,
                surfaceHost = surfaceHost,
                inPip = inPip,
                onEnterPip = onEnterPip,
            )
        }
    }
}

@Composable
private fun VideoContent(
    viewModel: VideoViewModel,
    frameLoader: VideoFrameLoader,
    surfaceHost: VideoSurfaceHost,
    inPip: Boolean,
    onEnterPip: (() -> Unit)?,
) {
    val palette = LocalVideoPalette.current
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var granted by remember { mutableStateOf(hasVideoAccess(context)) }
    var denied by remember { mutableStateOf(false) }

    val permissions = remember {
        PermissionPolicy.requested(Build.VERSION.SDK_INT).toTypedArray()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val now = hasVideoAccess(context)
        granted = now
        denied = !now
    }

    // 从系统设置返回时重新检查权限
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = hasVideoAccess(context)
                if (now != granted) {
                    granted = now
                    if (now) denied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 获得权限后（首次进入 / 授权成功 / 从设置返回）加载视频
    LaunchedEffect(granted) {
        if (granted) viewModel.refresh()
    }

    // Android 13+ 首次进入播放器时主动申请通知权限（后台播放的媒体控制通知需要）
    var askedNotification by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    val playerActive = state.player != null
    LaunchedEffect(granted, playerActive) {
        if (granted && playerActive && !askedNotification &&
            PermissionPolicy.needsNotificationPermission(Build.VERSION.SDK_INT, grantedPermissions(context))
        ) {
            askedNotification = true
            runCatching { notificationLauncher.launch(PermissionPolicy.POST_NOTIFICATIONS) }
        }
    }

    // 删除 / 重命名在 Android 11+ 需要系统确认弹窗：PendingIntent 交给系统界面，结果回传 ViewModel
    val editConfirmLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onEditConfirmationResult(result.resultCode == Activity.RESULT_OK)
    }
    val pendingEdit = state.pendingEdit
    LaunchedEffect(pendingEdit) {
        if (pendingEdit != null) {
            val token = when (pendingEdit) {
                is PendingVideoEdit.Delete -> pendingEdit.token
                is PendingVideoEdit.Rename -> pendingEdit.token
            }
            val sender = token as? IntentSender
            if (sender == null) {
                viewModel.onEditConfirmationResult(false)
            } else {
                val launched = runCatching {
                    editConfirmLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }.isSuccess
                if (!launched) viewModel.onEditConfirmationResult(false)
            }
        }
    }

    // 操作失败等提示统一走 Snackbar
    LaunchedEffect(state.error) {
        val message = state.error
        if (message != null) {
            viewModel.consumeError()
            snackbarHostState.showSnackbar(message)
        }
    }

    // 系统返回键：先关播放器，再退多选，再退目录，再退搜索
    BackHandler(
        enabled = state.player != null || state.selectionMode || state.folderOpen != null || state.searchActive,
    ) {
        when {
            state.player != null -> viewModel.closePlayer()
            state.selectionMode -> viewModel.exitSelectionMode()
            state.folderOpen != null -> viewModel.closeFolder()
            state.query.isNotEmpty() -> viewModel.setQuery("")
            else -> viewModel.closeSearch()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        // 权限页与主界面之间淡入淡出
        Crossfade(
            targetState = granted,
            animationSpec = VideoMotion.mediumTween(),
            label = "grantGate",
        ) { allowed ->
            if (!allowed) {
                PermissionScreen(
                    denied = denied,
                    onRequest = { permissionLauncher.launch(permissions) },
                    onOpenSettings = { openAppSettings(context) },
                )
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = palette.background,
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        VideoLibraryScreen(
                            state = state,
                            onRefresh = viewModel::refresh,
                            onToggleSearch = viewModel::toggleSearch,
                            onSearchQuery = viewModel::setQuery,
                            onCloseSearch = viewModel::closeSearch,
                            onSelectTab = viewModel::selectTab,
                            onOpenFolder = viewModel::openFolder,
                            onCloseFolder = viewModel::closeFolder,
                            onSelectSort = viewModel::setSort,
                            onClearHistory = viewModel::clearHistory,
                            onRemoveHistory = viewModel::removeHistory,
                            onEnterSelection = viewModel::enterSelectionMode,
                            onExitSelection = viewModel::exitSelectionMode,
                            onToggleSelection = viewModel::toggleVideoSelection,
                            onToggleSelectAll = viewModel::toggleSelectAll,
                            onRequestDeleteSelected = viewModel::requestDeleteSelected,
                            onCancelDelete = viewModel::cancelDelete,
                            onConfirmDelete = viewModel::confirmDelete,
                            onRenameSelected = viewModel::renameSelectedVideo,
                            onSubmitRename = viewModel::submitRename,
                            onCancelRename = viewModel::cancelRename,
                            onRequestSetFolderPin = viewModel::requestSetFolderPin,
                            onRemoveFolderLock = viewModel::removeFolderLock,
                            onSubmitFolderPin = viewModel::submitFolderPin,
                            onCancelFolderPin = viewModel::cancelFolderPin,
                            onPlay = viewModel::openPlayer,
                        )
                    }
                }
            }
        }

        // 全屏播放器浮层：淡入并从下方轻推上来进场，退出时保留最后内容淡出回落
        val player = state.player
        var lastPlayer by remember { mutableStateOf<PlayerRoute?>(null) }
        LaunchedEffect(player) {
            if (player != null) lastPlayer = player
        }
        AnimatedVisibility(
            visible = player != null,
            enter = fadeIn(tween(220)) +
                slideInVertically(tween(VideoMotion.MEDIUM_MS, easing = VideoMotion.EmphasizedEasing)) { height -> height / 20 },
            exit = fadeOut(tween(180)) +
                slideOutVertically(tween(VideoMotion.FAST_MS, easing = VideoMotion.StandardEasing)) { height -> height / 28 },
            modifier = Modifier.fillMaxSize(),
        ) {
            val shown = player ?: lastPlayer
            if (shown != null) {
                PlayerScreen(
                    route = shown,
                    viewModel = viewModel,
                    surfaceHost = surfaceHost,
                    onClose = viewModel::closePlayer,
                    frameLoader = frameLoader,
                    inPip = inPip,
                    onEnterPip = onEnterPip,
                    showGestureGuide = state.showGestureGuide,
                    onDismissGestureGuide = viewModel::dismissGestureGuide,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.text,
                contentColor = palette.background,
                shape = VideoShapes.Pill,
            )
        }
    }
}

/** 综合判断当前是否至少拥有「部分可读」权限（Android 14+ 允许仅选择部分视频）。 */
private fun hasVideoAccess(context: Context): Boolean {
    val sdkInt = Build.VERSION.SDK_INT
    val candidates = PermissionPolicy.requested(sdkInt).toSet() + setOf(
        PermissionPolicy.READ_MEDIA_VIDEO,
        PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED,
        PermissionPolicy.READ_EXTERNAL_STORAGE,
    )
    val grantedNow = candidates.filter { permission ->
        runCatching {
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }.toSet()
    return PermissionPolicy.hasAccess(sdkInt, grantedNow)
}

private fun grantedPermissions(context: Context): Set<String> = listOf(
    PermissionPolicy.READ_MEDIA_VIDEO,
    PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED,
    PermissionPolicy.READ_EXTERNAL_STORAGE,
    PermissionPolicy.POST_NOTIFICATIONS,
).filter { permission ->
    runCatching { context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
}.toSet()

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
