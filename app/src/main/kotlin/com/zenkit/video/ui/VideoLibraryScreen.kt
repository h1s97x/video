package com.zenkit.video.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.video.domain.FolderLockPolicy
import com.zenkit.video.domain.VideoFolder
import com.zenkit.video.domain.VideoFormatter
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.VideoSort
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.ui.components.DayHeader
import com.zenkit.video.ui.components.EmptyState
import com.zenkit.video.ui.components.FilterPill
import com.zenkit.video.ui.components.RoundIconButton
import com.zenkit.video.ui.components.ShimmerBox
import com.zenkit.video.ui.components.VideoBadge
import com.zenkit.video.ui.components.VideoIcons
import com.zenkit.video.ui.components.VideoThumbnail
import com.zenkit.video.ui.components.WatchProgressBar
import com.zenkit.video.ui.components.pressBounce
import com.zenkit.video.ui.components.rememberHaptics
import com.zenkit.video.ui.components.staggeredAppear
import com.zenkit.video.ui.theme.LocalVideoPalette
import com.zenkit.video.ui.theme.VideoMotion
import com.zenkit.video.ui.theme.VideoShapes
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * 视频库主界面：
 * - 顶栏：标题 + 副标题（读取中 / 总数）+ 刷新、搜索入口；搜索激活时切换为搜索输入行
 * - 页签：全部（按日期分组）/ 目录（按文件夹聚合）/ 最近（最近播放）
 * - 目录详情：返回按钮 + 目录名 + 该目录下的视频列表
 */
@Composable
fun VideoLibraryScreen(
    state: VideoUiState,
    onRefresh: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQuery: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onSelectTab: (VideoTab) -> Unit,
    onOpenFolder: (VideoFolder) -> Unit,
    onCloseFolder: () -> Unit,
    onSelectSort: (VideoSort) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveHistory: (Long) -> Unit,
    onEnterSelection: () -> Unit,
    onExitSelection: () -> Unit,
    onToggleSelection: (Long) -> Unit,
    onToggleSelectAll: () -> Unit,
    onRequestDeleteSelected: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onRenameSelected: () -> Unit,
    onSubmitRename: (String) -> Unit,
    onCancelRename: () -> Unit,
    onRequestSetFolderPin: () -> Unit,
    onRemoveFolderLock: () -> Unit,
    onSubmitFolderPin: (String, String) -> Unit,
    onCancelFolderPin: () -> Unit,
    onPlay: (queue: List<VideoItem>, startVideoId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val folderRoute = state.folderOpen
    val inFolder = folderRoute != null && !state.searchActive
    val selectionUi = SelectionUi(
        active = state.selectionMode,
        selectedIds = state.selectedVideoIds,
        onLongPress = { id -> if (!state.selectionMode) onToggleSelection(id) },
        onToggle = onToggleSelection,
    )

    // 进度查表：videoId → 历史记录（决定卡片上的进度条与最近播放状态）
    val historyById = remember(state.history) { state.history.associateBy { it.videoId } }

    // 各列表的滚动位置提升到页面级：刷新、切页签、开关搜索、进出目录后都保留原来的位置
    val allListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val folderListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val recentListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val searchListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val folderDetailListState = rememberSaveable(folderRoute?.folderKey, saver = LazyListState.Saver) {
        LazyListState()
    }
    // 搜索关键词变化时结果列表回到顶部
    LaunchedEffect(state.query) {
        if (state.searchActive && state.query.isNotBlank() && searchListState.firstVisibleItemIndex > 0) {
            searchListState.scrollToItem(0)
        }
    }

    // 内容切换（页签 / 搜索态 / 目录详情 / 首次加载完成）时轻微淡入上浮
    val contentAlpha = remember { Animatable(1f) }
    val contentShift = remember { Animatable(0f) }
    LaunchedEffect(state.tab, state.searchActive, folderRoute, state.scanned) {
        contentAlpha.snapTo(0f)
        contentShift.snapTo(1f)
        launch { contentAlpha.animateTo(1f, VideoMotion.mediumTween()) }
        contentShift.animateTo(0f, VideoMotion.enterTween())
    }

    // 顶栏四态：多选管理（优先）/ 目录详情 / 搜索 / 视频库；目录详情进入退出时横向滑入滑出
    val headerMode = when {
        state.selectionMode -> HeaderMode.SELECTION
        inFolder -> HeaderMode.FOLDER
        state.searchActive -> HeaderMode.SEARCH
        else -> HeaderMode.LIBRARY
    }
    val folderData = if (folderRoute != null) {
        FolderHeaderData(
            route = folderRoute,
            count = state.folderVideos.size,
            totalSizeBytes = state.folderVideos.sumOf { it.sizeBytes },
            locked = folderRoute.folderKey in state.lockedFolderKeys,
        )
    } else {
        null
    }
    // 目录关闭后顶栏还要滑出：保留最后一次的目录信息用于退场动画
    var lastFolderData by remember { mutableStateOf<FolderHeaderData?>(null) }
    SideEffect { if (folderData != null) lastFolderData = folderData }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
            AnimatedContent(
                targetState = headerMode,
                transitionSpec = {
                    val enteringFolder = targetState == HeaderMode.FOLDER && initialState != HeaderMode.FOLDER
                    val leavingFolder = initialState == HeaderMode.FOLDER && targetState != HeaderMode.FOLDER
                    when {
                        enteringFolder -> (
                            slideInHorizontally(VideoMotion.mediumTween()) { width -> width / 4 } +
                                fadeIn(VideoMotion.fastTween())
                            ) togetherWith (
                            slideOutHorizontally(VideoMotion.fastTween()) { width -> -width / 5 } +
                                fadeOut(VideoMotion.fastTween())
                            )
                        leavingFolder -> (
                            slideInHorizontally(VideoMotion.mediumTween()) { width -> -width / 4 } +
                                fadeIn(VideoMotion.fastTween())
                            ) togetherWith (
                            slideOutHorizontally(VideoMotion.fastTween()) { width -> width / 5 } +
                                fadeOut(VideoMotion.fastTween())
                            )
                        else -> fadeIn(VideoMotion.mediumTween()) togetherWith fadeOut(VideoMotion.fastTween())
                    }
                },
                label = "libraryHeader",
            ) { mode ->
                when (mode) {
                    HeaderMode.SELECTION -> SelectionHeader(
                        state = state,
                        onExit = onExitSelection,
                        onToggleSelectAll = onToggleSelectAll,
                        onRename = onRenameSelected,
                        onDelete = onRequestDeleteSelected,
                    )
                    HeaderMode.FOLDER -> {
                        val data = folderData ?: lastFolderData
                        if (data != null) {
                            FolderDetailHeader(
                                route = data.route,
                                count = data.count,
                                totalSizeBytes = data.totalSizeBytes,
                                locked = data.locked,
                                onBack = onCloseFolder,
                                onRequestSetFolderPin = onRequestSetFolderPin,
                                onRemoveFolderLock = onRemoveFolderLock,
                                onManage = onEnterSelection,
                            )
                        }
                    }
                    HeaderMode.SEARCH -> SearchBarRow(
                        query = state.query,
                        onQuery = onSearchQuery,
                        onClose = onCloseSearch,
                    )
                    HeaderMode.LIBRARY -> LibraryHeader(
                        state = state,
                        onRefresh = onRefresh,
                        onSearch = onToggleSearch,
                        onManage = onEnterSelection,
                        onSelectTab = onSelectTab,
                        onSelectSort = onSelectSort,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .graphicsLayer {
                        alpha = contentAlpha.value
                        translationY = contentShift.value * 16.dp.toPx()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (state.loading && !state.scanned) {
                    LibrarySkeleton()
                } else if (inFolder) {
                    FolderDetailList(
                        videos = state.folderVideos,
                        historyById = historyById,
                        listState = folderDetailListState,
                        selection = selectionUi,
                        onPlay = { video -> onPlay(state.folderVideos, video.id) },
                    )
                } else if (state.searchActive) {
                    SearchContent(
                        state = state,
                        historyById = historyById,
                        listState = searchListState,
                        selection = selectionUi,
                        onPlay = { video -> onPlay(state.searchResults, video.id) },
                    )
                } else {
                    when (state.tab) {
                        VideoTab.ALL -> AllTabContent(
                            state = state,
                            historyById = historyById,
                            listState = allListState,
                            selection = selectionUi,
                            onPlay = { video -> onPlay(state.libraryQueue, video.id) },
                        )
                        VideoTab.FOLDERS -> FoldersTabContent(
                            state = state,
                            listState = folderListState,
                            onOpenFolder = onOpenFolder,
                        )
                        VideoTab.RECENT -> RecentTabContent(
                            state = state,
                            listState = recentListState,
                            selection = selectionUi,
                            onClearHistory = onClearHistory,
                            onRemoveHistory = onRemoveHistory,
                            onPlay = { video -> onPlay(state.recent.map { it.video }, video.id) },
                        )
                    }
                }
            }
        }

        state.deleteConfirmIds?.let { ids ->
            DeleteVideosDialog(
                count = ids.size,
                onDismiss = onCancelDelete,
                onConfirm = onConfirmDelete,
            )
        }
        state.renameTarget?.let { target ->
            RenameVideoDialog(
                target = target,
                error = state.renameError,
                onDismiss = onCancelRename,
                onSubmit = onSubmitRename,
            )
        }
        state.folderPinPrompt?.let { prompt ->
            FolderPinDialog(
                prompt = prompt,
                onSubmit = onSubmitFolderPin,
                onDismiss = onCancelFolderPin,
            )
        }
    }
}

/** 多选交互：当前是否处于多选态、选中集合与长按 / 点按回调。 */
private data class SelectionUi(
    val active: Boolean,
    val selectedIds: Set<Long>,
    val onLongPress: (Long) -> Unit,
    val onToggle: (Long) -> Unit,
) {
    fun isSelected(videoId: Long): Boolean = videoId in selectedIds
}

/** 顶栏当前形态。 */
private enum class HeaderMode { SELECTION, FOLDER, SEARCH, LIBRARY }

/** 目录顶栏数据（退出动画期间用于保留最后内容）。 */
private data class FolderHeaderData(
    val route: FolderRoute,
    val count: Int,
    val totalSizeBytes: Long,
    val locked: Boolean,
)

/** 首次加载时的骨架占位：与真实视频卡片相同的尺寸与圆角，避免转圈时的版面跳动。 */
@Composable
private fun LibrarySkeleton() {
    val palette = LocalVideoPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 28.dp)
            .semantics { contentDescription = "正在读取视频" },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(VideoShapes.Card)
                    .background(palette.surface)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerBox(
                    modifier = Modifier.width(132.dp).height(74.dp),
                    shape = VideoShapes.Thumb,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth(0.72f).height(14.dp),
                        shape = VideoShapes.Pill,
                    )
                    Spacer(Modifier.height(10.dp))
                    ShimmerBox(
                        modifier = Modifier.fillMaxWidth(0.5f).height(11.dp),
                        shape = VideoShapes.Pill,
                    )
                }
            }
        }
    }
}

// ---------- 顶栏 ----------

@Composable
private fun LibraryHeader(
    state: VideoUiState,
    onRefresh: () -> Unit,
    onSearch: () -> Unit,
    onManage: () -> Unit,
    onSelectTab: (VideoTab) -> Unit,
    onSelectSort: (VideoSort) -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    val palette = LocalVideoPalette.current
    val subtitle = when {
        state.loading && !state.scanned -> "正在读取…"
        state.scanned -> "共 ${VideoFormatter.formatCount(state.videos.size)}"
        else -> "本地视频"
    }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "视频",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                AnimatedContent(
                    targetState = subtitle,
                    transitionSpec = {
                        fadeIn(VideoMotion.mediumTween()) togetherWith fadeOut(VideoMotion.fastTween())
                    },
                    label = "librarySubtitle",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            }
            RoundIconButton(
                icon = VideoIcons.Refresh,
                contentDescription = "刷新",
                onClick = onRefresh,
                spinning = state.loading,
            )
            Spacer(Modifier.width(8.dp))
            if (state.videos.isNotEmpty()) {
                RoundIconButton(
                    icon = VideoIcons.Manage,
                    contentDescription = "批量管理",
                    onClick = onManage,
                )
                Spacer(Modifier.width(8.dp))
            }
            RoundIconButton(
                icon = VideoIcons.Search,
                contentDescription = "搜索",
                onClick = onSearch,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VideoTab.entries.forEach { tab ->
                FilterPill(
                    text = tab.label,
                    selected = state.tab == tab,
                    onClick = { onSelectTab(tab) },
                )
            }
            Box {
                FilterPill(
                    text = "排序 · ${state.sort.label}",
                    selected = state.sort != VideoSort.DEFAULT,
                    onClick = { sortMenuOpen = true },
                )
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    containerColor = palette.surfaceHigh,
                ) {
                    VideoSort.entries.forEach { sort ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = sort.label,
                                    color = if (sort == state.sort) palette.accent else palette.text,
                                )
                            },
                            onClick = {
                                sortMenuOpen = false
                                onSelectSort(sort)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SearchBarRow(
    query: String,
    onQuery: (String) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(VideoShapes.Pill)
                .background(palette.surface)
                .border(1.dp, palette.hairline, VideoShapes.Pill)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = VideoIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.muted,
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "搜索视频名称或目录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(VideoShapes.Pill)
                        .background(palette.surfaceAlt)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onQuery("") },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = VideoIcons.Close,
                        contentDescription = "清空",
                        modifier = Modifier.size(13.dp),
                        tint = palette.muted,
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        val cancelInteraction = remember { MutableInteractionSource() }
        Text(
            text = "取消",
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
            modifier = Modifier
                .pressBounce(cancelInteraction, pressedScale = 0.92f)
                .clip(VideoShapes.Pill)
                .clickable(
                    interactionSource = cancelInteraction,
                    indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                    role = Role.Button,
                    onClick = {
                        keyboard?.hide()
                        onClose()
                    },
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun FolderDetailHeader(
    route: FolderRoute,
    count: Int,
    totalSizeBytes: Long,
    locked: Boolean,
    onBack: () -> Unit,
    onRequestSetFolderPin: () -> Unit,
    onRemoveFolderLock: () -> Unit,
    onManage: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(
            icon = VideoIcons.Back,
            contentDescription = "返回",
            onClick = onBack,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = route.name,
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = VideoFormatter.formatFolderSummary(count, totalSizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
        RoundIconButton(
            icon = if (locked) VideoIcons.Unlock else VideoIcons.Lock,
            contentDescription = if (locked) "解除目录加锁" else "为目录加锁",
            onClick = if (locked) onRemoveFolderLock else onRequestSetFolderPin,
        )
        Spacer(Modifier.width(4.dp))
        if (count > 0) {
            RoundIconButton(
                icon = VideoIcons.Manage,
                contentDescription = "批量管理",
                onClick = onManage,
            )
        }
    }
}

/** 多选管理顶栏：退出、已选数量、全选切换，以及重命名 / 删除两个主操作。 */
@Composable
private fun SelectionHeader(
    state: VideoUiState,
    onExit: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val count = state.selectedVideoIds.size
    val hasCandidates = state.selectionCandidates.isNotEmpty()
    val selectAllInteraction = remember { MutableInteractionSource() }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = VideoIcons.Close,
                contentDescription = "退出多选",
                onClick = onExit,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "已选 $count 项",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.text,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        hasCandidates -> "点按卡片选择，长按也可进入多选"
                        else -> "当前页面没有可批量管理的视频"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (state.allSelectableSelected) "取消全选" else "全选",
                style = MaterialTheme.typography.labelLarge,
                color = if (hasCandidates) palette.accent else palette.muted.copy(alpha = 0.6f),
                modifier = Modifier
                    .pressBounce(selectAllInteraction, pressedScale = 0.94f, enabled = hasCandidates)
                    .clip(VideoShapes.Pill)
                    .clickable(
                        interactionSource = selectAllInteraction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.16f)),
                        enabled = hasCandidates,
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onToggleSelectAll()
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SelectionActionButton(
                icon = VideoIcons.Edit,
                text = "重命名",
                enabled = count == 1,
                onClick = {
                    haptics.tick()
                    onRename()
                },
                modifier = Modifier.weight(1f),
            )
            SelectionActionButton(
                icon = VideoIcons.Delete,
                text = if (count > 0) "删除（$count）" else "删除",
                enabled = count > 0,
                danger = true,
                onClick = {
                    haptics.tick()
                    onDelete()
                },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun SelectionActionButton(
    icon: ImageVector,
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val palette = LocalVideoPalette.current
    val interaction = remember { MutableInteractionSource() }
    val background = when {
        !enabled -> palette.surfaceAlt
        danger -> palette.dangerSoft
        else -> palette.accentSoft
    }
    val contentColor = when {
        !enabled -> palette.muted.copy(alpha = 0.55f)
        danger -> palette.danger
        else -> palette.onAccentSoft
    }
    Row(
        modifier = modifier
            .height(42.dp)
            .pressBounce(interaction, pressedScale = 0.96f, enabled = enabled)
            .clip(VideoShapes.Tile)
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = palette.accent.copy(alpha = 0.14f)),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = contentColor,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** 删除确认对话框：确认后进入 ViewModel 的删除流程（Android 11+ 会再弹系统确认）。 */
@Composable
private fun DeleteVideosDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        titleContentColor = palette.text,
        textContentColor = palette.muted,
        title = {
            Text(
                text = if (count == 1) "删除这个视频？" else "删除 $count 个视频？",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
        },
        text = {
            Text(
                text = "将从设备存储中永久删除选中的视频文件，相关播放记录也会一并清除。此操作无法撤销；" +
                    "Android 11 及以上会再弹出系统确认。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "删除", style = MaterialTheme.typography.labelLarge, color = palette.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消", style = MaterialTheme.typography.labelLarge, color = palette.muted)
            }
        },
    )
}

/** 重命名输入对话框：只改基础名并保留原扩展名；校验失败时显示 [error]。 */
@Composable
private fun RenameVideoDialog(
    target: RenameTarget,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val palette = LocalVideoPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    var input by remember(target.videoId, target.currentName) { mutableStateOf(target.currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        titleContentColor = palette.text,
        textContentColor = palette.muted,
        title = {
            Text(
                text = "重命名",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
        },
        text = {
            Column {
                Text(
                    text = if (target.extension.isNotEmpty()) {
                        "只修改显示名称，扩展名 ${target.extension} 会保留。"
                    } else {
                        "只修改视频的显示名称，文件扩展名不变。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(VideoShapes.Tile)
                        .background(palette.surfaceAlt)
                        .border(
                            width = 1.dp,
                            color = if (error != null) palette.danger else palette.hairline,
                            shape = VideoShapes.Tile,
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                keyboard?.hide()
                                onSubmit(input)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (input.isEmpty()) {
                                    Text(
                                        text = target.currentName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted.copy(alpha = 0.7f),
                                        maxLines = 1,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    keyboard?.hide()
                    onSubmit(input)
                },
            ) {
                Text(text = "保存", style = MaterialTheme.typography.labelLarge, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    keyboard?.hide()
                    onDismiss()
                },
            ) {
                Text(text = "取消", style = MaterialTheme.typography.labelLarge, color = palette.muted)
            }
        },
    )
}

/** 只保留数字并截断为 4 位（与 FolderLockPolicy.PIN_LENGTH 一致）。 */
private fun filterPin(raw: String): String = raw.filter { it in '0'..'9' }.take(FolderLockPolicy.PIN_LENGTH)

/** 目录访问密码对话框：输入 4 位数字解锁已加锁目录，或为当前目录设置新密码（需输入两次确认）。 */
@Composable
private fun FolderPinDialog(
    prompt: FolderPinPrompt,
    onSubmit: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    var pin by remember(prompt.folderKey, prompt.mode) { mutableStateOf("") }
    var confirmPin by remember(prompt.folderKey, prompt.mode) { mutableStateOf("") }
    val settingLock = prompt.mode == FolderPinMode.SET_LOCK
    val submit: () -> Unit = {
        keyboard?.hide()
        onSubmit(pin, if (settingLock) confirmPin else pin)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        titleContentColor = palette.text,
        textContentColor = palette.muted,
        title = {
            Text(
                text = if (settingLock) "设置访问密码" else "解锁目录",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
        },
        text = {
            Column {
                Text(
                    text = if (settingLock) {
                        "为「${prompt.folderName}」设置 4 位数字访问密码。加锁后，该目录的视频会从全部、最近和搜索中隐藏，" +
                            "只在本次会话解锁后可见。"
                    } else {
                        "输入「${prompt.folderName}」的 4 位访问密码。解锁只在本次会话有效，离开目录后重新上锁。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(12.dp))
                PinInputField(
                    value = pin,
                    placeholder = "4 位数字密码",
                    error = prompt.error != null,
                    imeAction = if (settingLock) ImeAction.Next else ImeAction.Done,
                    onValueChange = { pin = filterPin(it) },
                    onDone = submit,
                )
                if (settingLock) {
                    Spacer(Modifier.height(8.dp))
                    PinInputField(
                        value = confirmPin,
                        placeholder = "再次输入密码",
                        error = prompt.error != null,
                        imeAction = ImeAction.Done,
                        onValueChange = { confirmPin = filterPin(it) },
                        onDone = submit,
                    )
                }
                if (prompt.error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = prompt.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = submit) {
                Text(
                    text = if (settingLock) "加锁" else "解锁",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    keyboard?.hide()
                    onDismiss()
                },
            ) {
                Text(text = "取消", style = MaterialTheme.typography.labelLarge, color = palette.muted)
            }
        },
    )
}

/** 密码输入框：只显示圆点掩码，错误态描红边框。 */
@Composable
private fun PinInputField(
    value: String,
    placeholder: String,
    error: Boolean,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(VideoShapes.Tile)
            .background(palette.surfaceAlt)
            .border(
                width = 1.dp,
                color = if (error) palette.danger else palette.hairline,
                shape = VideoShapes.Tile,
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.text),
            cursorBrush = SolidColor(palette.accent),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

// ---------- 各页签内容 ----------

@Composable
private fun AllTabContent(
    state: VideoUiState,
    historyById: Map<Long, HistoryEntry>,
    listState: LazyListState,
    selection: SelectionUi,
    onPlay: (VideoItem) -> Unit,
) {
    // 跨日期分组的全局序号，用于卡片错峰入场
    val indexById = remember(state.sections) {
        val map = HashMap<Long, Int>()
        var index = 0
        state.sections.forEach { section ->
            section.items.forEach { video -> map[video.id] = index++ }
        }
        map
    }
    if (state.videos.isEmpty()) {
        EmptyState(
            icon = VideoIcons.Film,
            title = "暂无视频",
            description = "把视频放进手机存储后，点击右上角刷新即可看到。",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.sort.isTimeline) {
            state.sections.forEach { section ->
                item(key = "day-${section.epochDay}") {
                    DayHeader(title = section.title, count = section.items.size)
                }
                items(items = section.items, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        progress = historyById[video.id],
                        selection = selection,
                        onClick = { onPlay(video) },
                        modifier = Modifier
                            .animateItem()
                            .staggeredAppear(index = indexById[video.id] ?: 0, key = video.id),
                    )
                }
            }
        } else {
            // 非默认排序：按所选排序方式扁平展示（不再按日期分组）
            itemsIndexed(items = state.sortedVideos, key = { _, video -> video.id }) { index, video ->
                VideoCard(
                    video = video,
                    progress = historyById[video.id],
                    selection = selection,
                    onClick = { onPlay(video) },
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(index = index, key = video.id),
                )
            }
        }
    }
}

@Composable
private fun FoldersTabContent(
    state: VideoUiState,
    listState: LazyListState,
    onOpenFolder: (VideoFolder) -> Unit,
) {
    if (state.folders.isEmpty()) {
        EmptyState(
            icon = VideoIcons.Folder,
            title = "暂无目录",
            description = "按目录浏览本地视频，常见目录已显示为中文名。",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items = state.folders, key = { _, folder -> folder.key }) { index, folder ->
            FolderCard(
                folder = folder,
                locked = folder.key in state.hiddenFolderKeys,
                onClick = { onOpenFolder(folder) },
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(index = index, key = folder.key),
            )
        }
    }
}

@Composable
private fun RecentTabContent(
    state: VideoUiState,
    listState: LazyListState,
    selection: SelectionUi,
    onClearHistory: () -> Unit,
    onRemoveHistory: (Long) -> Unit,
    onPlay: (VideoItem) -> Unit,
) {
    if (state.recent.isEmpty()) {
        EmptyState(
            icon = VideoIcons.Clock,
            title = "暂无播放记录",
            description = "播放过的视频会显示在这里，方便继续观看。",
        )
        return
    }
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val clearInteraction = remember { MutableInteractionSource() }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 14.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "共 ${state.recent.size} 条播放记录",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier.weight(1f),
            )
            if (!selection.active) {
                Text(
                    text = "清空历史",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.danger,
                    modifier = Modifier
                        .pressBounce(clearInteraction, pressedScale = 0.96f)
                        .clip(VideoShapes.Pill)
                        .clickable(
                            interactionSource = clearInteraction,
                            indication = ripple(color = palette.danger.copy(alpha = 0.15f)),
                            role = Role.Button,
                            onClick = {
                                haptics.tick()
                                onClearHistory()
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .semantics { contentDescription = "清空播放历史" },
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(items = state.recent, key = { _, item -> item.video.id }) { index, item ->
                RecentCard(
                    item = item,
                    selection = selection,
                    onClick = { onPlay(item.video) },
                    onRemove = { onRemoveHistory(item.video.id) },
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(index = index, key = item.video.id),
                )
            }
        }
    }
}

@Composable
private fun SearchContent(
    state: VideoUiState,
    historyById: Map<Long, HistoryEntry>,
    listState: LazyListState,
    selection: SelectionUi,
    onPlay: (VideoItem) -> Unit,
) {
    val query = state.query
    val results = state.searchResults
    when {
        query.isBlank() -> EmptyState(
            icon = VideoIcons.Search,
            title = "搜索视频",
            description = "输入视频名称、目录或路径关键词。",
        )
        results.isEmpty() -> EmptyState(
            icon = VideoIcons.Search,
            title = "没有找到相关视频",
            description = "换个关键词试试，支持用空格分隔多个关键词。",
        )
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "search-count") {
                Text(
                    text = "找到 ${VideoFormatter.formatCount(results.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalVideoPalette.current.muted,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }
            itemsIndexed(items = results, key = { _, video -> video.id }) { index, video ->
                VideoCard(
                    video = video,
                    progress = historyById[video.id],
                    selection = selection,
                    onClick = { onPlay(video) },
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(index = index, key = video.id),
                )
            }
        }
    }
}

@Composable
private fun FolderDetailList(
    videos: List<VideoItem>,
    historyById: Map<Long, HistoryEntry>,
    listState: LazyListState,
    selection: SelectionUi,
    onPlay: (VideoItem) -> Unit,
) {
    if (videos.isEmpty()) {
        EmptyState(
            icon = VideoIcons.Film,
            title = "目录里没有视频了",
            description = "视频可能已被移动或删除，返回后刷新即可更新。",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items = videos, key = { _, video -> video.id }) { index, video ->
            VideoCard(
                video = video,
                progress = historyById[video.id],
                selection = selection,
                onClick = { onPlay(video) },
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(index = index, key = video.id),
            )
        }
    }
}

// ---------- 卡片 ----------

/** 视频卡片：左侧缩略图（时长角标 + 观看进度），右侧标题与「清晰度 · 大小 · 目录」；多选态下可点按勾选。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoCard(
    video: VideoItem,
    progress: HistoryEntry?,
    selection: SelectionUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val shownProgress = progress?.takeIf { it.positionMs > 0L }
    val selected = selection.isSelected(video.id)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.97f)
            .clip(VideoShapes.Card)
            .background(if (selected) palette.accentSoft else palette.surface)
            .then(if (selected) Modifier.border(1.5.dp, palette.accent, VideoShapes.Card) else Modifier)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.14f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    if (selection.active) selection.onToggle(video.id) else onClick()
                },
                onLongClick = {
                    if (!selection.active) {
                        haptics.longPress()
                        selection.onLongPress(video.id)
                    }
                },
            )
            .semantics { if (selection.active) this.selected = selected }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(132.dp)
                .height(74.dp)
                .clip(VideoShapes.Thumb),
        ) {
            VideoThumbnail(
                videoId = video.id,
                modifier = Modifier.matchParentSize(),
                shape = VideoShapes.Thumb,
            )
            VideoBadge(
                durationMs = video.durationMs,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
            )
            if (shownProgress != null) {
                WatchProgressBar(
                    fraction = if (shownProgress.finished) 1f else shownProgress.fraction,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                )
            }
            if (selection.active) {
                SelectionMark(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
                text = video.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${VideoFormatter.formatMeta(video)} · ${video.folderLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (shownProgress != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (shownProgress.finished) "已看完" else "已看 ${shownProgress.percent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (shownProgress.finished) palette.muted else palette.onAccentSoft,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 目录卡片：封面缩略图 + 中文目录名 + 数量 / 大小 / 总时长 + 路径；已加锁目录用挂锁占位并隐藏内容摘要。 */
@Composable
private fun FolderCard(
    folder: VideoFolder,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.97f)
            .clip(VideoShapes.Card)
            .background(palette.surface)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.14f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(VideoShapes.Cover)
                .background(if (locked) palette.surfaceAlt else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            if (locked) {
                Icon(
                    imageVector = VideoIcons.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = palette.muted,
                )
            } else {
                VideoThumbnail(
                    videoId = folder.cover.id,
                    modifier = Modifier.fillMaxSize(),
                    shape = VideoShapes.Cover,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (locked) {
                    "已加锁 · ${folder.count} 个视频"
                } else {
                    VideoFormatter.formatFolderSummary(folder.count, folder.totalSizeBytes)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = if (locked) {
                    "点按输入 4 位密码查看"
                } else {
                    "总时长 ${VideoFormatter.formatDuration(folder.totalDurationMs)} · ${VideoFormatter.displayPath(folder.path)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (locked) palette.onAccentSoft else palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = VideoIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.muted.copy(alpha = 0.7f),
        )
    }
}

/** 多选勾选标记：未选中为半透明深色圆底 + 白边，选中为强调色圆底 + 白勾。 */
@Composable
private fun SelectionMark(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) palette.accent else Color(0x99000000))
            .border(1.5.dp, if (selected) Color.Transparent else Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = VideoIcons.Check,
                contentDescription = "已选中",
                modifier = Modifier.size(14.dp),
                tint = palette.onAccent,
            )
        }
    }
}

/** 最近播放卡片：缩略图底部进度条 + 标题 + 观看状态 + 进度与时间，右侧可单独移除记录；多选态下支持点按勾选。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentCard(
    item: RecentItem,
    selection: SelectionUi,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val removeInteraction = remember { MutableInteractionSource() }
    val video = item.video
    val entry = item.entry
    val selected = selection.isSelected(video.id)
    val status = when {
        entry.finished -> "已看完"
        entry.hasResumeProgress -> "已看 ${entry.percent}%"
        else -> "已观看"
    }
    val zone = remember { ZoneId.systemDefault() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressBounce(interactionSource, pressedScale = 0.97f)
            .clip(VideoShapes.Card)
            .background(if (selected) palette.accentSoft else palette.surface)
            .then(if (selected) Modifier.border(1.5.dp, palette.accent, VideoShapes.Card) else Modifier)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.14f)),
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    if (selection.active) selection.onToggle(video.id) else onClick()
                },
                onLongClick = {
                    if (!selection.active) {
                        haptics.longPress()
                        selection.onLongPress(video.id)
                    }
                },
            )
            .semantics { if (selection.active) this.selected = selected }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(132.dp)
                .height(74.dp)
                .clip(VideoShapes.Thumb),
        ) {
            VideoThumbnail(
                videoId = video.id,
                modifier = Modifier.fillMaxSize(),
            )
            VideoBadge(
                durationMs = video.durationMs,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
            )
            WatchProgressBar(
                fraction = if (entry.finished) 1f else entry.fraction,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
            )
            if (selection.active) {
                SelectionMark(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
                text = video.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$status · ${VideoFormatter.formatProgress(entry.positionMs, entry.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.finished) palette.muted else palette.onAccentSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = VideoFormatter.formatDateTime(entry.playedAtMs / 1000L, zone),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
            )
        }
        if (!selection.active) {
            Icon(
                imageVector = VideoIcons.Play,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.accent,
            )
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .pressBounce(removeInteraction, pressedScale = 0.9f)
                    .clip(VideoShapes.Pill)
                    .clickable(
                        interactionSource = removeInteraction,
                        indication = ripple(color = palette.danger.copy(alpha = 0.15f)),
                        role = Role.Button,
                        onClick = {
                            haptics.tick()
                            onRemove()
                        },
                    )
                    .semantics { contentDescription = "移除播放记录" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = VideoIcons.Close,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = palette.muted,
                )
            }
        }
    }
}
