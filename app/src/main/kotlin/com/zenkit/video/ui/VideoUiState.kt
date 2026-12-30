package com.zenkit.video.ui

import com.zenkit.video.domain.DateSection
import com.zenkit.video.domain.VideoFolder
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.VideoSearch
import com.zenkit.video.domain.VideoSort
import com.zenkit.video.domain.VideoSorter
import com.zenkit.video.domain.playback.AbLoopState
import com.zenkit.video.domain.playback.HistoryEntry
import com.zenkit.video.domain.playback.PlaybackHistory
import com.zenkit.video.domain.playback.PlaybackSpeed
import com.zenkit.video.domain.playback.RepeatMode
import com.zenkit.video.domain.playback.SleepTimerOption
import com.zenkit.video.domain.playback.SleepTimerState
import com.zenkit.video.domain.playback.VideoScaleMode
import com.zenkit.video.domain.subtitle.SubtitleBackground
import com.zenkit.video.domain.subtitle.SubtitleCue
import com.zenkit.video.domain.subtitle.SubtitleFontScale
import com.zenkit.video.domain.subtitle.SubtitleOutline
import com.zenkit.video.domain.subtitle.SubtitleTextColor
import com.zenkit.video.playback.EmbeddedAudioTrack
import com.zenkit.video.playback.EmbeddedTextTrack
import com.zenkit.video.playback.PlaybackPhase

/** 视频库页签。 */
enum class VideoTab(val label: String) {
    ALL("全部"),
    FOLDERS("目录"),
    RECENT("最近"),
}

/** 已打开的目录详情。 */
data class FolderRoute(val folderKey: Long, val name: String)

/** 目录访问密码对话框模式：解锁已加锁的目录，或为当前打开的目录设置新密码。 */
enum class FolderPinMode { UNLOCK, SET_LOCK }

/** 目录访问密码对话框状态：目标目录、模式与校验失败提示。 */
data class FolderPinPrompt(
    val folderKey: Long,
    val folderName: String,
    val mode: FolderPinMode,
    val error: String? = null,
)

/** 最近播放列表的一项：视频 + 对应的播放记录。 */
data class RecentItem(val video: VideoItem, val entry: HistoryEntry)

/** 一条可切换的外挂字幕轨（自动匹配或手动选择）。 */
data class SubtitleTrackInfo(
    val id: String,
    val fileName: String,
    val cues: List<SubtitleCue>,
    val autoDetected: Boolean,
)

/** 当前视频的字幕状态（外挂 SRT / WebVTT / ASS，可同时持有多条轨道并切换）。 */
data class SubtitleState(
    val tracks: List<SubtitleTrackInfo> = emptyList(),
    val selectedId: String? = null,
    val visible: Boolean = true,
    val loading: Boolean = false,
    /** 字幕时间偏移（毫秒）：正值延后、负值提前，由 [com.zenkit.video.domain.subtitle.SubtitleOffset] 约束。 */
    val offsetMs: Long = 0L,
) {
    val selectedTrack: SubtitleTrackInfo?
        get() = tracks.firstOrNull { it.id == selectedId } ?: tracks.firstOrNull()
    val cues: List<SubtitleCue> get() = selectedTrack?.cues.orEmpty()
    val fileName: String? get() = selectedTrack?.fileName
    val autoDetected: Boolean get() = selectedTrack?.autoDetected ?: false
    val hasTrack: Boolean get() = tracks.isNotEmpty()
    val canSwitch: Boolean get() = tracks.size > 1
}

/** 播放器界面路由：镜像播放内核快照，外加续播提示与字幕等界面态。 */
data class PlayerRoute(
    val queue: List<VideoItem> = emptyList(),
    val index: Int = -1,
    val isPlaying: Boolean = false,
    val phase: PlaybackPhase = PlaybackPhase.IDLE,
    val durationMs: Long = 0L,
    val speed: Float = PlaybackSpeed.DEFAULT,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val videoAspect: Float = VideoItem.DEFAULT_ASPECT,
    /** 当前视频轨帧率（fps）；0 表示内核未提供，逐帧步进按 30fps 估算。 */
    val frameRate: Float = 0f,
    val error: String? = null,
    val resumeFromMs: Long = 0L,
    val subtitle: SubtitleState = SubtitleState(),
    val scaleMode: VideoScaleMode = VideoScaleMode.DEFAULT,
    /** 字幕叠加层字号档位（小 / 标准 / 大），跨视频保留。 */
    val subtitleFontScale: SubtitleFontScale = SubtitleFontScale.DEFAULT,
    /** 字幕文字颜色，跨视频保留。 */
    val subtitleTextColor: SubtitleTextColor = SubtitleTextColor.DEFAULT,
    /** 字幕背景底色，跨视频保留。 */
    val subtitleBackground: SubtitleBackground = SubtitleBackground.DEFAULT,
    /** 字幕描边，跨视频保留。 */
    val subtitleOutline: SubtitleOutline = SubtitleOutline.DEFAULT,
    /** 当前视频的内嵌字幕轨列表（来自播放内核快照）。 */
    val embeddedTracks: List<EmbeddedTextTrack> = emptyList(),
    /** 当前选中的内嵌字幕轨 id；null 表示未选择内嵌字幕（显示外挂字幕或关闭）。 */
    val selectedEmbeddedTrackId: String? = null,
    /** 当前时刻内嵌字幕文本；仅在选中内嵌轨时有值。 */
    val embeddedCue: String? = null,
    /** 当前视频的内嵌音轨列表（来自播放内核快照）。 */
    val audioTracks: List<EmbeddedAudioTrack> = emptyList(),
    /** A-B 片段循环状态（当前视频有效；切换视频或退出播放器后清空）。 */
    val abLoop: AbLoopState = AbLoopState.NONE,
    /** 睡眠定时状态：限时倒计时或「播完本视频」，跨视频保留直到触发、关闭或退出播放器。 */
    val sleepTimer: SleepTimerState = SleepTimerState.NONE,
    /** 睡眠定时刚触发时的选项（供界面提示一次）；提示消费后清空。 */
    val sleepTimerFired: SleepTimerOption? = null,
) {
    val currentVideo: VideoItem? get() = queue.getOrNull(index)
    val hasQueue: Boolean get() = currentVideo != null
    val hasMultiple: Boolean get() = queue.size > 1
    val selectedEmbeddedTrack: EmbeddedTextTrack?
        get() = embeddedTracks.firstOrNull { it.id == selectedEmbeddedTrackId }
    val embeddedActive: Boolean get() = selectedEmbeddedTrackId != null
    val externalSubtitleActive: Boolean get() = !embeddedActive && subtitle.hasTrack && subtitle.visible
    val hasVisibleSubtitle: Boolean get() = embeddedActive || externalSubtitleActive
    val hasAnySubtitle: Boolean get() = embeddedActive || subtitle.hasTrack
    val hasMultipleAudio: Boolean get() = audioTracks.size > 1
}

/** 重命名对话框目标：当前基础名与需要保留的原扩展名。 */
data class RenameTarget(val videoId: Long, val currentName: String, val extension: String)

/** 等待系统弹窗确认的删除 / 重命名请求；token 为平台令牌（Android 11+ 为 PendingIntent）。 */
sealed interface PendingVideoEdit {
    data class Delete(val ids: List<Long>, val token: Any) : PendingVideoEdit
    data class Rename(val videoId: Long, val newDisplayName: String, val token: Any) : PendingVideoEdit
}

/** 视频库的完整界面状态。 */
data class VideoUiState(
    val tab: VideoTab = VideoTab.ALL,
    val loading: Boolean = false,
    val scanned: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    val sections: List<DateSection> = emptyList(),
    val folders: List<VideoFolder> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val recent: List<RecentItem> = emptyList(),
    val searchActive: Boolean = false,
    val query: String = "",
    val folderOpen: FolderRoute? = null,
    val folderVideos: List<VideoItem> = emptyList(),
    val sort: VideoSort = VideoSort.DEFAULT,
    /** 是否处于视频库多选管理状态。 */
    val selectionMode: Boolean = false,
    /** 多选模式下选中的视频 id 集合。 */
    val selectedVideoIds: Set<Long> = emptySet(),
    /** 非 null 时显示重命名输入对话框。 */
    val renameTarget: RenameTarget? = null,
    /** 重命名输入校验 / 执行失败提示；显示在重命名对话框内。 */
    val renameError: String? = null,
    /** 非 null 时显示删除确认对话框（值为待删除视频 id）。 */
    val deleteConfirmIds: List<Long>? = null,
    /** 非 null 时等待界面启动系统确认弹窗，并在结果返回后回调 ViewModel。 */
    val pendingEdit: PendingVideoEdit? = null,
    /** 已设置访问密码的目录 key 集合（重启应用后仍保持）。 */
    val lockedFolderKeys: Set<Long> = emptySet(),
    /** 本次会话内已解锁的目录 key 集合；退出目录、切换页签或重启应用后重新上锁。 */
    val unlockedFolderKeys: Set<Long> = emptySet(),
    /** 非 null 时显示目录访问密码对话框。 */
    val folderPinPrompt: FolderPinPrompt? = null,
    /** 首次进入播放器时显示手势引导层，点按「知道了」或返回键后不再显示。 */
    val showGestureGuide: Boolean = false,
    val player: PlayerRoute? = null,
    val error: String? = null,
) {
    /** 当前仍处于上锁状态（内容需要隐藏、点按需输入密码）的目录 key：已加锁且本次会话未解锁。 */
    val hiddenFolderKeys: Set<Long>
        get() = lockedFolderKeys - unlockedFolderKeys

    /** 搜索框有内容时的结果（按标题 / 文件名 / 目录 / 路径多关键词匹配）；空关键词返回空列表。 */
    val searchResults: List<VideoItem>
        get() = if (query.isBlank()) emptyList() else VideoSearch.filter(videos, query)

    /** 全部页签的显示队列：与时间线展示顺序一致。 */
    val timelineQueue: List<VideoItem>
        get() = sections.flatMap { it.items }

    /** 按当前排序方式排好的扁平列表（「最新」以外排序用于全部页签的扁平展示）。 */
    val sortedVideos: List<VideoItem>
        get() = VideoSorter.sort(videos, sort)

    /** 全部页签的播放队列：默认按时间线，切换排序后与展示顺序一致。 */
    val libraryQueue: List<VideoItem>
        get() = if (sort.isTimeline) timelineQueue else sortedVideos

    /** 当前页面可参与多选 / 全选的视频（目录详情、搜索结果、全部、最近；目录页签为空）。 */
    val selectionCandidates: List<VideoItem>
        get() = when {
            folderOpen != null && !searchActive -> folderVideos
            searchActive -> searchResults
            tab == VideoTab.ALL -> libraryQueue
            tab == VideoTab.RECENT -> recent.map { it.video }
            else -> emptyList()
        }

    /** 已选中的视频（按视频库列表顺序）。 */
    val selectedVideos: List<VideoItem>
        get() = videos.filter { it.id in selectedVideoIds }

    /** 当前页面的候选视频是否已全部选中。 */
    val allSelectableSelected: Boolean
        get() = selectionCandidates.isNotEmpty() && selectionCandidates.all { it.id in selectedVideoIds }
}

/** 把播放历史与当前视频列表对齐成「最近播放」：没有对应视频的记录跳过，按最近播放倒序。 */
fun recentOf(videos: List<VideoItem>, history: List<HistoryEntry>): List<RecentItem> {
    if (videos.isEmpty() || history.isEmpty()) return emptyList()
    val byId = videos.associateBy { it.id }
    return PlaybackHistory.sortRecent(history).mapNotNull { entry ->
        byId[entry.videoId]?.let { RecentItem(it, entry) }
    }
}
