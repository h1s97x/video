package com.zenkit.video.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.video.domain.VideoFolder
import com.zenkit.video.domain.VideoFormatter
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.ui.components.DayHeader
import com.zenkit.video.ui.components.EmptyState
import com.zenkit.video.ui.components.FilterPill
import com.zenkit.video.ui.components.LoadingBlock
import com.zenkit.video.ui.components.RoundIconButton
import com.zenkit.video.ui.components.VideoBadge
import com.zenkit.video.ui.components.VideoIcons
import com.zenkit.video.ui.components.VideoThumbnail
import com.zenkit.video.ui.components.WatchProgressBar
import com.zenkit.video.ui.components.pressBounce
import com.zenkit.video.ui.components.rememberHaptics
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
    onPlay: (queue: List<VideoItem>, startVideoId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVideoPalette.current
    val folderRoute = state.folderOpen

    // 进度查表：videoId → 历史记录（决定卡片上的进度条与最近播放状态）
    val historyById = remember(state.history) { state.history.associateBy { it.videoId } }

    // 内容切换（页签 / 搜索态 / 目录详情 / 首次加载完成）时轻微淡入上浮
    val contentAlpha = remember { Animatable(1f) }
    val contentShift = remember { Animatable(0f) }
    LaunchedEffect(state.tab, state.searchActive, folderRoute, state.scanned) {
        contentAlpha.snapTo(0f)
        contentShift.snapTo(1f)
        launch { contentAlpha.animateTo(1f, VideoMotion.mediumTween()) }
        contentShift.animateTo(0f, VideoMotion.enterTween())
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        if (folderRoute != null && !state.searchActive) {
            FolderDetailHeader(
                route = folderRoute,
                count = state.folderVideos.size,
                totalSizeBytes = state.folderVideos.sumOf { it.sizeBytes },
                onBack = onCloseFolder,
            )
        } else {
            AnimatedContent(
                targetState = state.searchActive,
                transitionSpec = {
                    fadeIn(VideoMotion.mediumTween()) togetherWith fadeOut(VideoMotion.fastTween())
                },
                label = "libraryHeader",
            ) { searching ->
                if (searching) {
                    SearchBarRow(
                        query = state.query,
                        onQuery = onSearchQuery,
                        onClose = onCloseSearch,
                    )
                } else {
                    LibraryHeader(
                        state = state,
                        onRefresh = onRefresh,
                        onSearch = onToggleSearch,
                        onSelectTab = onSelectTab,
                    )
                }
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
            if (folderRoute != null && !state.searchActive) {
                FolderDetailList(
                    videos = state.folderVideos,
                    historyById = historyById,
                    onPlay = { video -> onPlay(state.folderVideos, video.id) },
                )
            } else if (state.searchActive) {
                SearchContent(
                    state = state,
                    historyById = historyById,
                    onPlay = { video -> onPlay(state.searchResults, video.id) },
                )
            } else {
                when (state.tab) {
                    VideoTab.ALL -> AllTabContent(
                        state = state,
                        historyById = historyById,
                        onPlay = { video -> onPlay(state.timelineQueue, video.id) },
                    )
                    VideoTab.FOLDERS -> FoldersTabContent(state = state, onOpenFolder = onOpenFolder)
                    VideoTab.RECENT -> RecentTabContent(
                        state = state,
                        onPlay = { video -> onPlay(state.recent.map { it.video }, video.id) },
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
    onSelectTab: (VideoTab) -> Unit,
) {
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
    onBack: () -> Unit,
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
    }
}

// ---------- 各页签内容 ----------

@Composable
private fun AllTabContent(
    state: VideoUiState,
    historyById: Map<Long, HistoryEntry>,
    onPlay: (VideoItem) -> Unit,
) {
    when {
        state.loading && !state.scanned -> LoadingBlock("正在读取视频…")
        state.videos.isEmpty() -> EmptyState(
            icon = VideoIcons.Film,
            title = "暂无视频",
            description = "把视频放进手机存储后，点击右上角刷新即可看到。",
        )
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.sections.forEach { section ->
                item(key = "day-${section.epochDay}") {
                    DayHeader(title = section.title, count = section.items.size)
                }
                items(items = section.items, key = { it.id }) { video ->
                    VideoCard(
                        video = video,
                        progress = historyById[video.id],
                        onClick = { onPlay(video) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldersTabContent(
    state: VideoUiState,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = state.folders, key = { it.key }) { folder ->
            FolderCard(folder = folder, onClick = { onOpenFolder(folder) })
        }
    }
}

@Composable
private fun RecentTabContent(
    state: VideoUiState,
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = state.recent, key = { it.video.id }) { item ->
            RecentCard(item = item, onClick = { onPlay(item.video) })
        }
    }
}

@Composable
private fun SearchContent(
    state: VideoUiState,
    historyById: Map<Long, HistoryEntry>,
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
            items(items = results, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    progress = historyById[video.id],
                    onClick = { onPlay(video) },
                )
            }
        }
    }
}

@Composable
private fun FolderDetailList(
    videos: List<VideoItem>,
    historyById: Map<Long, HistoryEntry>,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = videos, key = { it.id }) { video ->
            VideoCard(
                video = video,
                progress = historyById[video.id],
                onClick = { onPlay(video) },
            )
        }
    }
}

// ---------- 卡片 ----------

/** 视频卡片：左侧缩略图（时长角标 + 观看进度），右侧标题与「清晰度 · 大小 · 目录」。 */
@Composable
private fun VideoCard(
    video: VideoItem,
    progress: HistoryEntry?,
    onClick: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val shownProgress = progress?.takeIf { it.positionMs > 0L }
    Row(
        modifier = Modifier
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

/** 目录卡片：封面缩略图 + 中文目录名 + 数量 / 大小 / 总时长 + 路径。 */
@Composable
private fun FolderCard(
    folder: VideoFolder,
    onClick: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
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
                .clip(VideoShapes.Cover),
        ) {
            VideoThumbnail(
                videoId = folder.cover.id,
                modifier = Modifier.fillMaxSize(),
                shape = VideoShapes.Cover,
            )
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
                text = VideoFormatter.formatFolderSummary(folder.count, folder.totalSizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 1,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = "总时长 ${VideoFormatter.formatDuration(folder.totalDurationMs)} · ${VideoFormatter.displayPath(folder.path)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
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

/** 最近播放卡片：缩略图底部进度条 + 标题 + 观看状态 + 进度与时间。 */
@Composable
private fun RecentCard(
    item: RecentItem,
    onClick: () -> Unit,
) {
    val palette = LocalVideoPalette.current
    val haptics = rememberHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val video = item.video
    val entry = item.entry
    val status = when {
        entry.finished -> "已看完"
        entry.hasResumeProgress -> "已看 ${entry.percent}%"
        else -> "已观看"
    }
    val zone = remember { ZoneId.systemDefault() }
    Row(
        modifier = Modifier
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
        Icon(
            imageVector = VideoIcons.Play,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = palette.accent,
        )
    }
}
