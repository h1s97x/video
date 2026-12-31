# Changelog

All notable changes to Video will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

## [0.0.6] - 2027-01-01

### Added

- CI 流水线与覆盖率门禁：`.cnb.yml` 新增 `main.pull_request` 流水线 `pull-request-check`，PR 创建、重新打开或源分支推送时运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`，不引用密钥、不同步 GitHub；`main.push` 的 `build-and-test` 同步补齐 Kover 报告与门槛校验任务，`sync-to-github` 仍只在 `main.push` 执行。
- Kover 行覆盖率门槛：`app/build.gradle.kts` 为 debug 变体配置 Kover 验证规则 `minBound(24)`，行覆盖率不得低于 24%（当前基线 28.29%，2014 / 7118 行），低于门槛时 `koverVerifyDebug` 失败。

### Changed

- README 新增「CI 与覆盖率」章节，同步更新 `docs/ENGINEERING.md` 的 CI 命令、覆盖率门槛与基线数据（38 个测试类 / 414 项单测）与 TODO 的工程说明；不改变业务功能，不新增运行时依赖。

## [0.0.5] - 2026-12-31

### Added

- A-B 片段循环：新增纯 Kotlin `AbLoopPolicy` / `AbLoopState` / `AbLoopMark`（首次点按设 A 点、已有 A 点时再点设 B 点并要求 B 点距 A 点至少 1 秒（时长不足时按片长收紧），A、B 都设好后点按取消；位置夹到 `[0, 时长]`；播放位置到达 B 点（`>= B`）时返回应跳回的 A 点）；`PlayerRoute` 新增 `abLoop`；`VideoViewModel` 新增 `toggleAbLoop()` 与 `onPositionTick` 中的循环跳转（到达 B 点即 `seekTo(A)`，优先于历史进度写入），切换视频或退出播放器后清空；`PlayerScreen` 底部控制行新增 A-B 循环胶囊（显示「A-B」/「A-B 设 B 点」/「A-B 循环中」）并用 HUD 提示 B 点过近、已设 A 点与循环区间；新增 5 个 `AbLoopPolicyTest` 与 4 个 `VideoViewModel` 单测。
- 睡眠定时器：新增纯 Kotlin `SleepTimerOption`（关闭 / 15、30、60 分钟 / 播完本视频）与 `SleepTimerPolicy` / `SleepTimerState`（启动时计算到期时刻、剩余时间夹到不小于 0、到达或超过到期时刻即到期）；`VideoPlayer` 新增 `setPauseAtEndOfMediaItems` 默认实现，`ExoPlayerVideoPlayer` 在创建内核与重开队列时应用（`ExoPlayer.setPauseAtEndOfMediaItems`）；`PlayerRoute` 新增 `sleepTimer` / `sleepTimerFired`；`VideoViewModel` 新增 `setSleepTimer` / `consumeSleepTimerFired`，倒计时到期时暂停播放并发出一次提示，`onPositionTick` 优先检查到期，「播完本视频」在最后一项进入 ENDED 或内核在片尾暂停（READY、非播放中且位置到达片长）时触发并解除内核开关，退出播放器或内核清空时收回定时；`PlayerScreen` 底部控制行新增定时胶囊（限时选项显示剩余倒计时，由刷新循环驱动更新），新增睡眠定时面板与触发提示，`VideoIcons` 新增 `Timer`；新增 5 个 `SleepTimerPolicyTest` 与 4 个 `VideoViewModel` 单测。
- 多音轨切换：`VideoPlayer` 新增 `EmbeddedAudioTrack` 与 `selectAudioTrack(trackId)` 默认实现，`PlayerSnapshot` / `PlayerRoute` 新增 `audioTracks`（`PlayerRoute` 另有 `hasMultipleAudio` 派生属性）；`ExoPlayerVideoPlayer` 在 `onTracksChanged` 枚举音频轨（id 为 `audio-<group>-<track>`），记录绑定后用 `TrackSelectionOverride` 切换音轨、`clearOverridesOfType` 恢复自动选择，切换视频、重开队列、停止或释放时复位；新增纯 Kotlin `AudioTrackLabel`（按「标题 · 语言 · 声道」拼接，常用语言代码译为中文，声道 1 单声道 / 2 立体声 / 更多为「N 声道」，全缺省回退「音轨 N」）；`VideoViewModel` 新增 `selectAudioTrack`（未知 id 忽略）；`PlayerScreen` 在音轨多于 1 条时显示「音轨 N」胶囊与音轨面板（当前 / 切换），选择后显示 HUD 提示；新增 5 个 `AudioTrackLabelTest` 与 3 个 `VideoViewModel` 单测。

## [0.0.4] - 2026-12-31

### Added

- 目录单独加锁（PIN）：新增纯 Kotlin `FolderLockPolicy`（4 位半角数字校验、每个目录独立随机盐后做 SHA-256 摘要 `盐:摘要`、带版本头 `video-folder-locks-v1` 的按目录 key 升序纯文本编解码，损坏行跳过、版本不符返回空 map，不保存明文密码）；`VideoPreferences` / `SharedPrefsVideoPreferences` 新增 `loadFolderLocks` / `saveFolderLocks`（`folder_locks`）；`VideoUiState` 新增 `lockedFolderKeys` / `unlockedFolderKeys` / `hiddenFolderKeys` / `folderPinPrompt` 以及 `FolderPinMode`（UNLOCK / SET_LOCK）与 `FolderPinPrompt`；`VideoViewModel` 保留完整扫描列表，并通过 `rebuildLibrary` 统一重算界面可见状态：已加锁且本次会话未解锁的目录从全部 / 日期分组 / 搜索 / 最近 / 播放队列隐藏，目录列表仍保留全部目录，刷新、删除与重命名后隐藏关系保持一致；`openFolder` 对已加锁目录改为弹出访问密码对话框，新增 `requestSetFolderPin` / `submitFolderPin`（解锁校验失败提示「密码错误，请重试」，设锁校验 4 位数字与两次输入一致）/ `cancelFolderPin` / `removeFolderLock`（需处于已解锁打开的目录内才可解除并清除记录），解锁仅本次会话有效，`closeFolder` 与 `selectTab` 会重新上锁；`VideoLibraryScreen` 目录顶栏新增加锁 / 解除加锁按钮，目录卡片对已加锁目录改为挂锁占位并显示「已加锁 · N 个视频 / 点按输入 4 位密码查看」，新增数字键盘、圆点掩码、双输入确认的 `FolderPinDialog` 并在 `VideoApp` 接线；`VideoIcons` 新增 `Unlock` 图标并更新 `Lock` 说明；新增 `FolderLockPolicyTest`（8 个）与 6 个 `VideoViewModel` 单测。
- 逐帧步进按实际帧率：`PlayerSnapshot` 与 `PlayerRoute` 新增 `frameRate`（fps，0 表示内核尚未提供），`ExoPlayerVideoPlayer` 在 `onTracksChanged` 从视频轨格式读取帧率（优先已选中的轨道，否则取首轨），跳转、切换媒体项与位置不连续时复位为 0；`FrameStepPolicy` 新增 `stepMsFor(frameRate)`（按 `round(1000 / fps)` 计算单帧步长并夹在 8–100ms，缺失 / 非有限 / 超出 1–240fps 时回退 30fps 的 33ms）与 `stepByFrameRate(...)`，原 `stepMs` 保留 33ms 默认步长；`VideoViewModel.stepFrame` 改用 `stepByFrameRate` 并把快照帧率映射进播放状态；补充 3 个 `FrameStepPolicyTest` 与 1 个 `VideoViewModel` 单测。

## [0.0.3] - 2026-12-31

### Added

- ASS / SSA 字幕基础样式渲染：新增纯 Kotlin `SubtitleAlignment`（9 种对齐，支持 ASS 数字键盘 1–9 与旧版 SSA 对齐值映射）；`SubtitleCue` 增加 `alignment` / `bold` / `italic` 字段（默认底部居中、不加粗、不斜体）；`AssParser` 解析 `[V4+ Styles]` / `[V4 Styles]` 样式表并按 `Style` 列继承 `Alignment` / `Bold` / `Italic`，识别行内 `\an` / `\b` / `\i` / `\r` 覆盖标签（以最后一次出现的为准，其余标签只剥离）；`SrtParser` 识别 `{\anN}` 与 `<b>` / `<i>`，`VttParser` 识别 `<b>` / `<i>`；`PlayerScreen` 字幕叠加层按整条字幕的对齐 / 粗体 / 斜体调整位置、盒对齐、字重与斜体（内嵌字幕保持底部居中）；不解析行内逐段样式、颜色、位置、特效与绘图命令；新增 `SubtitleAlignmentTest`（3 个）并补充 `AssParserTest` / `SrtParserTest` / `VttParserTest`，共新增 9 个用例。
- 进度条拖动预览：新增纯 Kotlin `SeekPreviewPolicy`（拖动分数换算目标时间、按 1 秒量化取帧时间、帧缓存 key、预览气泡水平定位夹紧）与 `VideoFrameLoader`（`MediaMetadataRetriever` 取帧，API 27+ 用 `getScaledFrameAtTime` 按目标宽度缩放并考虑旋转，旧版本取帧后等比缩小，内存 `LruCache` 按字节计费、预算取堆上限 1/16 且不低于 2MB，不落盘）；`AppContainer` / `MainActivity` / `VideoApp` 注入 `frameLoader`；`PlayerScreen` 拖动进度条时在滑块上方显示预览气泡（缩略帧 + 目标时间），取帧防抖 120ms、缓存命中直接显示，取帧失败或尚未返回时只显示时间；新增 `SeekPreviewPolicyTest`（6 个）。
- 逐帧步进：新增纯 Kotlin `FrameStepPolicy`（默认步长 33ms，夹紧到 0–时长）；`VideoViewModel` 新增 `stepFrame(forward)`（播放中先暂停再步进并同步历史进度，播放结束阶段重置看完标记，无视频 / 队列为空 / 出错时忽略）；`PlayerScreen` 底部胶囊行新增「上一帧」「下一帧」胶囊并显示 HUD 提示；新增 `FrameStepPolicyTest`（3 个）与 2 个 `VideoViewModel` 单测。

## [0.0.2] - 2026-12-30

### Added

- 后台播放与通知栏媒体控制：新增 `PlaybackService`（`mediaPlayback` 前台服务），使用平台 `MediaSession` + `Notification.MediaStyle` 提供上一首 / 播放暂停 / 下一首 / 关闭四个操作，通知标题为视频名、副标题为“序号 / 总数 · 时长”，点击通知回到播放器，锁屏 / 耳机按键经 `MediaSession.Callback` 转发到播放内核；`VideoPlayer` 新增 `play()`（暂停后继续，播完从头重播）；`ExoPlayerVideoPlayer` 在队列非空时启动服务、清空队列或释放时停止服务；`AndroidManifest.xml` 声明 `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、`POST_NOTIFICATIONS` 与 `PlaybackService`；新增 6 个通知状态栏矢量图标（`ic_stat_video` / `play` / `pause` / `previous` / `next` / `close`）与通知渠道文案。
- 画中画（PiP）：新增纯 Kotlin `PipPolicy`（宽高比夹紧到 0.4184–2.39，非法回退 16:9，换算千分比 `Rational`）；`MainActivity` 声明 `supportsPictureInPicture`、`configChanges` 与 `singleTop`，播放器内点右上角画中画按钮进入小窗，Android 12+ 通过 `setAutoEnterEnabled` 在播放中按 Home 自动进入，Android 12 以下在 `onUserLeaveHint` 主动进入，并提供上一首 / 播放暂停 / 下一首 `RemoteAction`；进入小窗后 `PlayerScreen` 隐藏手势、控制层、面板、HUD、缓冲与错误覆盖层，只保留画面与字幕（缩小字号与底边距），退出小窗恢复控制层；`VideoIcons` 新增 `Pip` 图标。
- 外挂字幕格式扩展：新增 `SubtitleFormat` / `SubtitleParser` 统一入口，按扩展名与内容自动识别 SRT、WebVTT、ASS / SSA，并在扩展名与内容不符时回退尝试其余解析器；新增 `VttParser`（跳过 `WEBVTT` 头与 `NOTE` / `STYLE` / `REGION` 块，剥离 `<v>` / `<c>` / 时间戳等内联标签并还原常见实体）与 `AssParser`（只解析 `[Events]` 段的 `Dialogue:`，支持自定义 `Format` 列顺序、厘秒时间、`\N` / `\n` / `\h` 转义，去掉 `{...}` 覆盖标签，跳过 `Comment:`）；`SubtitleMatcher` 限定支持的扩展名并支持 `.vtt` / `.ass` / `.ssa` 语言后缀；`MediaStoreVideoSource.findSidecarSubtitles` 同时查询 srt / vtt / ass / ssa；播放器字幕面板文案与错误提示同步。
- 外挂字幕权限引导：Android 11+ 上 `.vtt` / `.ass` / `.ssa` 属于非媒体文件，仅持视频读取权限时 MediaStore 不返回（Android 16 实测 `.srt` 可见可读、`.vtt` / `.ass` 返回空行）；`AndroidManifest.xml` 声明可选权限 `MANAGE_EXTERNAL_STORAGE`，字幕面板在没有字幕且未授权时显示系统限制说明与「开启所有文件访问权限」入口（跳转本应用的专属授权页，失败时回退到所有文件访问列表）；从设置返回后调用 `VideoViewModel.retryAutoSubtitle()` 重新扫描并加载，已有字幕时不覆盖；新增 3 个 `VideoViewModel` 单测；不授予时仍可通过系统文件选择器手动选择字幕文件。
- 画面比例切换：新增纯 Kotlin `VideoScaleMode`（原始 / 裁剪 / 铺满）并持久化（`scale_mode`）；`VideoPlayer` 与 `VideoSurfaceHost` 新增 `setVideoScalingMode`，`ExoPlayerVideoPlayer` 把原始与铺满映射为等比适配、裁剪映射为 Media3 居中裁剪模式；铺满由 `VideoSurfaceStage` 对按比例适配的 `SurfaceView` 做非等比拉伸；播放器底部新增「画面 X」胶囊切换并显示 HUD 提示。
- 视频库排序：新增纯 Kotlin `VideoSort` / `VideoSorter`，支持最新 / 最旧 / 名称 / 最大 / 最长五种排序（并列时回退到添加时间与 id）；`VideoUiState` 增加 `sort`、`sortedVideos` 与非默认排序下扁平的 `libraryQueue`；视频库顶栏新增「排序 · X」下拉菜单，目录详情与播放队列同步排序并持久化（`sort`）。
- 字幕时间偏移：新增纯 Kotlin `SubtitleOffset`（0.5 秒步进、±30 秒夹紧、中文描述），`SubtitleTrack.cueAt(positionMs, offsetMs)` 按偏移换算取字幕；`SubtitleState` 增加 `offsetMs`，`VideoViewModel` 增加 `shiftSubtitleOffset` / `resetSubtitleOffset` 并在切换视频时重置；字幕面板新增「提前 0.5 秒 / 复位 / 延后 0.5 秒」控制。
- 长按临时 2× 倍速：`GestureMath.BOOST_SPEED = 2.0f`，`VideoViewModel` 增加 `startBoostSpeed` / `stopBoostSpeed`（只临时调整播放内核倍速，不写入偏好，松开后恢复用户倍速），播放器手势层接入长按与松开恢复并显示常驻 HUD。
- 缩略图磁盘缓存：新增纯 Kotlin `ThumbnailDiskCache`（64 MB / 500 条 LRU，按最后修改时间淘汰，先写临时文件再改名），`VideoThumbnailLoader` 在内存缓存未命中时先读磁盘、解码后以 JPEG 85 写盘，`AppContainer` 注入 `cacheDir/thumbnails`。
- Android 13+ 通知权限主动申请：`PermissionPolicy` 增加 `POST_NOTIFICATIONS` 与 `needsNotificationPermission`，`VideoApp` 在已获视频权限且首次进入播放器时申请一次通知权限。
- 硬解失败软解回退：`ExoPlayerVideoPlayer` 通过 `DefaultRenderersFactory.setEnableDecoderFallback(true)` 在硬件解码器不可用时自动回退软件解码。
- 视频库过滤隐藏目录：新增纯 Kotlin `VideoVisibility`，路径中任一段以 `.` 开头（不含 `.` / `..`）的视频在扫描时被过滤，`MediaStoreVideoSource` 扫描结束后调用；新增 `VideoVisibilityTest` 单测。
- 首次手势引导层：`VideoPreferences` 新增 `loadGestureGuideSeen` / `saveGestureGuideSeen`（`gesture_guide_seen`），`VideoUiState` 新增 `showGestureGuide`，`VideoViewModel` 新增 `dismissGestureGuide`；首次进入播放器显示「手势与操作」半透明引导层（单击、双击、长按、横滑、竖滑说明），点「知道了」、遮罩或按返回键关闭并持久化，之后不再显示；新增 2 个 `VideoViewModel` 单测。
- 触控锁定：播放器顶栏新增「锁定触控」按钮，锁定后收起控制层与面板、停止长按倍速，手势层只响应单击显隐「触控已锁定 / 解锁」提示，双击、长按与横竖滑全部忽略；点「解锁」、按返回键、切换视频或进入画中画时解除锁定；`VideoIcons` 新增 `Lock` 图标。
- 通知栏与媒体会话封面：`PlaybackService` 为通知增加大图标并为 `MediaMetadata` 写入 `METADATA_KEY_ALBUM_ART`，封面取自缩略图加载器（先读内存缓存，未命中异步加载 512px 并刷新通知），按当前视频 id 校验，`onDestroy` 取消在途加载。
- 循环模式记忆：`RepeatMode` 新增 `DEFAULT` 与 `fromStored`，`VideoPreferences` / `SharedPrefsVideoPreferences` 新增 `loadRepeatMode` / `saveRepeatMode`（`repeat_mode`），`VideoViewModel` 启动时恢复上次循环模式并在 `cycleRepeat()` 切换后持久化；默认顺序播放不额外调用内核。
- 字幕字号三档：新增纯 Kotlin `SubtitleFontScale`（小 0.85× / 标准 1.0× / 大 1.3×），`PlayerRoute` 增加 `subtitleFontScale`，`VideoPreferences` / `SharedPrefsVideoPreferences` 增加 `loadSubtitleScale` / `saveSubtitleScale`（`subtitle_scale`），字幕叠加层按档位缩放字号与行高（画中画小窗沿用同一档位），字幕面板新增高亮当前档的三档选择控件；新增 4 个 `SubtitleFontScale` 单测与 2 个 `VideoViewModel` 单测。
- 最近播放管理：`VideoViewModel` 新增 `clearHistory` / `removeHistory` 并统一经 `applyHistory` 更新界面状态与持久化；最近页签顶部新增「共 N 条播放记录」与「清空历史」入口，每张最近播放卡片右侧新增移除记录按钮（带独立语义标签与危险色反馈）；清空或移除后对应视频下次打开从头播放；新增 4 个 `VideoViewModel` 单测。
- 多字幕轨与内嵌字幕：`SubtitleState` 扩展为 `tracks`（多条 `SubtitleTrackInfo`）+ `selectedId`，保留 `selectedTrack` / `fileName` / `hasTrack` / `canSwitch` 等派生属性；自动匹配会把同名的多条外挂字幕全部解析为可选轨道，手动选择文件时追加新轨并选中；`VideoViewModel` 新增 `selectSubtitleTrack`，切换后自动显示字幕并关闭内嵌字幕，`toggleSubtitle` / `clearSubtitle` 联动内嵌状态；`VideoPlayer` / `PlayerSnapshot` 新增内嵌文本字幕轨（`EmbeddedTextTrack`、`embeddedTracks`、`embeddedCue`）与 `selectEmbeddedTrack` 默认实现，`ExoPlayerVideoPlayer` 默认禁用 `TRACK_TYPE_TEXT` 避免与外挂字幕叠加，`onTracksChanged` 枚举文本轨（`embedded-<group>-<track>`，标签取格式 label / 语言或默认「内嵌字幕 N」），选择后通过 `TrackSelectionOverride` 启用并在 `onCues` 聚合当前字幕文本，切歌 / 清空队列 / 释放时复位；播放器字幕面板新增内嵌字幕轨道区，可切换或关闭内嵌轨道；新增 8 个 `VideoViewModel` 单测。
- 字幕样式设置：新增纯 Kotlin `SubtitleTextColor`（白 / 黄 / 绿 / 青 / 粉）、`SubtitleBackground`（无 / 半透明 / 深色）与 `SubtitleOutline`（无 / 细 / 粗）枚举，均支持 `next()`、`DEFAULT` 与 `fromStored`；`VideoPreferences` / `SharedPrefsVideoPreferences` 新增 `subtitle_text_color` / `subtitle_background` / `subtitle_outline` 三项偏好，`PlayerRoute` 与 `VideoViewModel`（初始化恢复 + `setSubtitleTextColor` / `setSubtitleBackground` / `setSubtitleOutline` 持久化）接入；`PlayerScreen` 字幕叠加层按背景色绘制圆角底块、按描边宽度用 `TextStyle(drawStyle = Stroke)` 绘制文字轮廓，画中画小窗同样生效；字幕面板新增统一样式设置控件（文字颜色 / 背景底色 / 描边 / 字号四行横向选项），无字幕轨时也可预设；新增 3 个 `SubtitleStyleTest` 与 3 个 `VideoViewModel` 单测。
- 视频库删除 / 重命名 / 批量管理：新增纯 Kotlin `VideoEdit.kt`（`VideoEditOutcome` Completed / ConfirmationRequired / Failed，`VideoRename` 的扩展名拆分、基础名提取与校验：空、非法字符与控制字符、最长 120 字符、首尾点拒绝、输入带原扩展名时剥离、与原基础名相同返回 Unchanged）与 `VideoRenameTest`；`VideoRepository` 新增默认实现的 `requestDeleteVideos` / `requestRenameVideo` / `applyRename`，`MediaStoreVideoSource` 在 Android 11+ 返回 `MediaStore.createDeleteRequest` / `createWriteRequest` 的 `PendingIntent` 交由系统确认，低版本直接调用 `resolver.delete` / 更新 `DISPLAY_NAME` 与 `TITLE` 并捕获权限异常；`VideoUiState` 增加多选状态（`selectionMode` / `selectedVideoIds` / `selectionCandidates` / `selectedVideos` / `allSelectableSelected`）、`renameTarget` / `renameError`、`deleteConfirmIds` 与 `PendingVideoEdit.Delete/Rename`；`VideoViewModel` 实现进入 / 退出多选、点选、全选、删除二次确认、重命名校验（同目录重名校验与未改动直接关闭）、系统确认回调 `onEditConfirmationResult`、删除 / 重命名后同步更新视频列表、日期分组、目录、最近播放、播放历史与播放器队列，并在刷新 / 切页签 / 搜索 / 进出目录时自动退出多选；`VideoLibraryScreen` 顶栏与目录顶栏新增「批量管理」入口，卡片支持长按与点选并显示勾选标记 / 选中底色边框 / `selected` 语义，多选顶栏提供全选、重命名（仅单选可用）与删除，新增删除确认 `AlertDialog` 与重命名输入对话框（含错误提示与键盘完成提交）；`VideoIcons` 新增 `Edit` / `Delete` / `Manage` 图标；`VideoApp` 通过 `StartIntentSenderForResult` 驱动 Android 11+ 系统确认弹窗并把结果回传 ViewModel，返回键优先退出多选；新增 12 个 `VideoViewModel` 单测。
- 倍速快捷复位与切换反馈：`PlaybackSpeed` 新增 `isDefault` 与 `hint`（慢放 / 标准 / 快进，均按 `sanitize` 后的档位判断）；倍速面板标题栏在非默认档位时显示「恢复 1.0×」入口，选择档位后自动关闭面板并显示「倍速 X×」HUD，底部倍速胶囊仅在非 1.0× 或长按 2× 时高亮；恢复与设置越界 / NaN 倍速时统一吸附到合法档位并持久化；新增 `PlaybackRulesTest` 与 `VideoViewModelTest` 共 2 个单测。
- 手势控制栏避让与双击提示：`GestureMath` 新增 `isControlOverlay`，按当前是否显示控制层及实测顶部栏 / 底部控制栏高度判断触摸落点；`PlayerScreen` 通过 `onSizeChanged` 记录上下栏高度，落在可见控制栏区域内时忽略单击、双击与拖动，避免与按钮、进度条冲突（面板层优先消费触摸，同时避免手势穿透）；双击中间播放 / 暂停后显示「已暂停 / 继续播放 / 重新播放」HUD，首次手势引导层同步更新双击说明并提示控制栏与面板区域不触发手势；新增 `GestureMathTest.controlOverlayBlocksOnlyVisibleTopAndBottomRegions` 单测。
- 记住手动选择的字幕：新增纯 Kotlin `SubtitlePickCodec`（带版本头 `video-subtitle-pick-v1` 的三行纯文本编解码，URI 与显示名里的 `\`、换行转义，版本不匹配 / 行数不足 / URI 为空时返回 null）；`VideoPreferences` 新增默认实现的 `loadPickedSubtitle` / `savePickedSubtitle`，`SharedPrefsVideoPreferences` 按视频 id 存取（`picked_subtitle_<id>`）；`PlayerScreen` 在系统文件选择器返回后对该 URI 申请持久化读授权（`takePersistableUriPermission`，失败忽略）；`VideoViewModel.loadSubtitleFromUri` 读取成功才记忆，`startAutoSubtitle` 打开视频时恢复记忆的字幕并优先选中（自动匹配结果仍保留），记忆失效（读不到或解析不出字幕）时清除记忆并回退到自动匹配结果，`clearSubtitle` 关闭字幕时同时忘掉记忆；新增 5 个 `SubtitlePickCodec` 单测与 5 个 `VideoViewModel` 单测。
- 媒体按键显式映射：新增纯 Kotlin `MediaButtonPolicy`（`MediaButtonCommand` 播放 / 暂停 / 播放暂停切换 / 上一首 / 下一首 / 停止；只对按下且非长按重复的事件产生动作，抬起与重复事件仍算已处理但不触发，未识别的键码交回平台）；`PlaybackService` 的 `MediaSession.Callback` 新增 `onMediaButtonEvent`，按策略映射到播放内核，保证有线耳机线控 / 蓝牙 / 车载按键单击即为播放暂停切换且不会因抬起事件重复触发；新增 3 个 `MediaButtonPolicy` 单测。
- 画中画自动进入条件收敛：`PipPolicy` 新增纯函数 `canAutoEnter(hasVideo, isPlaying, hasError)`（只有有视频、正在播放且没有播放错误时才允许离开应用自动进入小窗），`MainActivity` 的 `onUserLeaveHint`（Android 12 以下）与 `setAutoEnterEnabled`（Android 12+）统一改用该判断；新增 1 个 `PipPolicyTest` 单测。

### Changed

- 视频库缩略图缓存由仅内存扩展为内存 + 磁盘两级缓存，重启应用后可直接复用上次生成的缩略图，并随缓存容量限制自动淘汰最旧条目。

- 播放器转场与控制反馈统一：全屏播放器浮层改为淡入并自下轻推进场、退出淡出回落；控制层顶部栏 / 底部栏上下滑入滑出、中部播放控制淡入并微放大；续播提示、手势 HUD、错误覆盖层改为带最后内容保留的 `AnimatedVisibility`（滑入 / 缩放淡出）；底部面板统一 28dp 顶部圆角 `VideoShapes.Sheet`；倍速行改用 `selectable(Role.RadioButton)` 选择语义，队列行支持条目位移动画，倍速 / 队列 / 字幕面板各行与「关闭字幕」「开启所有文件访问权限」「选择字幕文件」按钮统一 `pressBounce`、轻触感与圆角 token；字幕选择主按钮改用 `heightIn(min = 48.dp)` 并加强调色投影，顶栏圆形按钮与底部功能胶囊内置触感反馈。
- 视频库视觉与动效升级：四个列表（全部 / 目录 / 最近 / 搜索）与目录详情统一加入错峰入场（`staggeredAppear` + `animateItem`），首次加载由居中转圈改为与真实卡片同尺寸的闪光骨架屏（`LibrarySkeleton`），目录顶栏进出改为横向滑入滑出转场；各页签与目录详情的 `LazyListState` 提升到页面级并用 `rememberSaveable` 保存，刷新、切页签、开关搜索后保留滚动位置，搜索关键词变化时结果列表回到顶部。
- 动效与交互反馈基础：`VideoMotion` 新增列表错峰入场参数（相邻 28ms 步进、单项 320ms、仅前 10 项参与、上移 28dp），按压缩放弹簧由 `0.55 / StiffnessMediumLow` 收紧为 `0.58 / 700` 使回弹更跟手；`VideoShapes` 新增 `Tile`（面板行条目 14dp）、`Inset`（面板说明卡 16dp）圆角 token 并让 `Badge` 与 `Pill` 共用定义；新增 `Modifier.staggeredAppear` 错峰入场；`FilterPill` 补充 `selected` 无障碍语义；`RoundIconButton` 点击增加轻触感反馈。
- 深色模式冷启动适配：新增 `values/colors.xml`（`window_background=#FFE3E4E6`）与 `values-night/colors.xml`（`#FF1E1E20`），`values/themes.xml` 与新增的 `values-night/themes.xml`（深色父主题 `android:Theme.Material.NoActionBar`）把 `android:windowBackground` 指向 `@color/window_background`，与 `VideoTheme` 的浅 / 深背景色一致，消除启动白闪与首帧前白底（与首批 v2 应用的 gallery 做法一致）。
- 应用退到后台 / 画中画时不再暂停播放，改为只保存当前位置，由前台服务与通知栏继续控制播放（`VideoViewModel.onAppBackgrounded` 与 `MainActivity.onStop`）；文件选择器打开期间仍跳过。
- 应用图标由占位图标替换为 ZenKit v2 统一图标（`zenkit-app-icons-v2` 的 `video`，莓果紫 `#A94BD9`）：`mipmap-xxxhdpi/ic_launcher_foreground.png` 与 `ic_launcher_background.png`（432×432）直接取自资产包作为自适应前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用 `@mipmap` 图层；由 `video.png`（1024×1024）缩放生成 mdpi–xxxhdpi（48 / 72 / 96 / 144 / 192 px）的 `ic_launcher.png` 与 `ic_launcher_round.png` 传统兜底；README / TODO 同步。
- 权限引导页底部说明由“无网络权限”改为“不联网”：`media3-exoplayer` 合并清单会带入 `ACCESS_NETWORK_STATE` 与 `WAKE_LOCK`，应用未申请 `INTERNET` 权限、无法联网；README / TODO 同步说明，TODO 补充模拟器实测范围与未验证项。
- 画中画：`setPictureInPictureParams` 更新失败、`enterPictureInPictureMode` 请求结果与失败原因改为记录日志（`ZenKitVideo` 标签），便于排查小窗进入失败。

### Fixed

- 播放器底部面板（倍速 / 队列 / 字幕）打开时，系统返回键先关闭面板而不是直接退出播放器。
- 手势 HUD 在拖动过程中不再提前消失（仅在松手后开始计时自动隐藏）。
- 外挂字幕自动匹配在 Android 16 上始终为空：`MediaStore.Files` 查询的条件列名由裸 `display_name` 改为 `_display_name`（MediaProvider 的严格 SQL 校验会以 `Invalid token display_name` 拒绝整个查询，异常被吞掉后表现为查不到字幕）；同时查询条件放宽为 `media_type = 5（字幕）或 0（无类型）`，覆盖系统未映射 MIME 的 `.vtt` / `.ass` / `.ssa`；条件与参数抽到纯 Kotlin `SidecarQuery`（新增 6 个单测），查询 / 读取失败时改为记录警告日志。
- 重叠字幕提前消失：`SubtitleTrack` 新增前缀最大结束时间数组，较晚开始的字幕结束后回退查找仍在覆盖当前时间的更早字幕，时间偏移换算同样遵守回退；补充 3 个重叠字幕单测。
- 无 BOM 的 UTF-16 字幕乱码：`SubtitleDecoder` 按奇偶位 NUL 字节分布识别无 BOM 的 UTF-16LE / UTF-16BE，严格解码且排除含 NUL 字符的误判，奇数长度文件与 UTF-8 / GBK 中文不受影响；补充无 BOM 与奇数长度单测。
- 文件大小进位后单位错误：`VideoFormatter.formatSize` 在四舍五入结果达到 1024 时进位到下一单位，`1048575` 字节显示为 `1 MB` 而不是 `1024 KB`；新增进位单测。
- 倍速无穷值回退错误：`PlaybackSpeed.sanitize` 先夹紧到 0.5×–2.0× 再取最近档位，`+Infinity` / `-Infinity` / `Float.MAX_VALUE` 等输入不再误落到 0.5×，而是落到对应边界档位 2.0× / 0.5×；新增 3 个单测。
- WebVTT 头部前有空行时首条字幕丢失：`VttParser` 跳过文件开头的空行后再识别 `WEBVTT` 头，头部与紧随其后的字幕之间没有空行时也能正确解析；新增 3 个单测。
- 倍速持久化失败时当前播放被中断：`VideoViewModel.setSpeed` 与其他偏好写入一致改为容错处理，存储异常只忽略持久化、仍把新倍速应用到播放内核；字幕解码失败提示补充 UTF-16 编码说明，与 `SubtitleDecoder` 实际支持的 UTF-8 / UTF-16 / GBK 一致。
- 纯逻辑层单测补齐：为 domain / data 层的解析器、编解码、手势换算、排序分组、时间轴、权限与缩略图缓存补齐边界 / 异常 / 空态用例（单测总数 221 → 297）。
- 同名视频跨目录串用字幕：`SubtitleMatcher` 新增 `isSameFolder`（忽略大小写、首尾斜杠与反斜杠），`MediaStoreVideoSource.findSidecarSubtitles` 在多个同名候选里优先只取与视频同目录的字幕，同目录没有候选或系统未提供目录信息时退回仅按文件名匹配；新增 2 个单测。
- SRT 漏写块间空行时下一条字幕丢失并混入上一条正文：`SrtParser` 在收集字幕正文时识别下一条的「时间行」或「纯数字序号 + 时间行」并结束当前块，漏写空行分隔的 SRT 也能逐条解析，普通纯数字正文（后面不跟时间行）仍保留为字幕文本；新增 2 个单测。
- 时间戳小时数不可解析或溢出时返回错误时间：`SrtParser.parseTimestamp` 与 VTT / ASS 共用的 `SubtitleTime.parse` 不再把不可解析的超长小时数当作 0，并对超出 `Long` 毫秒范围的小时数返回 `null`（对应字幕块被跳过，不再产生负数或垃圾时间）；补充 4 个单测（单测总数 299 → 302）。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

## [1.0.0] - 2026-12-28

### Added

- Android 原生工程骨架：单 `:app` 模块 + `com.zenkit.video` 包名，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统与 `media3-exoplayer` 1.11.2。
- 中文文档骨架：`README.md`、`CHANGELOG.md`、`TODO.md`。
- 纯 Kotlin 领域层基础（`domain/`，无 Android 依赖）：`VideoItem` / `VideoTitles`（标题去扩展名与占位）、`VideoFormatter`（时长、大小、清晰度档位、进度、日期、路径）、`VideoFolderLabels`（相机 / 截图 / 录屏 / 微信等中文目录名）、`VideoTimeline`（按本地日期分组，今天 / 昨天 / 日期标题与星期）、`VideoFolderGrouper`（按 bucket 聚合目录，统计数量 / 大小 / 总时长，封面取最新）、`VideoSearch`（空格分隔多关键词 AND，匹配标题 / 文件名 / 目录 / 路径）、`PermissionPolicy`（Android 13+、Android 14+ 部分访问、旧版存储权限）。
- 播放领域规则（`domain/playback/`）：`HistoryEntry` / `ResumePolicy`（断点续播：不足 3 秒不续播、距结尾 5 秒内视为已看完、进度百分比夹紧）、`PlaybackHistory`（最近播放置顶去重、最多 30 条）、`HistoryCodec`（带版本号 `video-history-v1` 的纯文本快照编解码，标题转义、坏行跳过、重复 id 去重）、`PlaybackSpeed`（0.5× / 0.75× / 1.0× / 1.25× / 1.5× / 2.0× 循环档位，非法值吸附最近档）、`RepeatMode`（顺序播放 / 列表循环 / 单曲循环）、`PlaybackQueue`（上一首 / 下一首 / 自动连播目标下标）；以及偏好存储接口 `VideoPreferences`。
- 字幕与手势领域规则（`domain/subtitle/`、`domain/gesture/`）：`SrtParser`（兼容 `,` / `.` 毫秒、`MM:SS` 短时间、BOM、CRLF，去掉 `<i>`、`{\an8}` 等标记，跳过时间倒挂或空文本块）、`SubtitleTrack`（二分查找当前字幕，左闭右开）、`SubtitleDecoder`（BOM 优先，其次 UTF-8 严格解码，失败回退 GBK，2 MB 上限）、`SubtitleMatcher`（同名 `.srt` 与 `movie.zh.srt` / `movie_chs.srt` 等语言后缀匹配）、`GestureMath`（单击分区、双击 ±10 秒、横滑进度刻度 = 时长一半且 15–300 秒、竖滑亮度 / 音量换算、HUD 文案）。
- 数据层（`data/`）：`MediaStoreVideoSource`（MediaStore.Video 扫描并按添加时间倒序，兼容 API 29+ `RELATIVE_PATH` 与旧版 `_data`，缺少 bucket 列时降级查询，权限异常返回空列表；MediaStore.Files 查询同名 `.srt` 并交给 `SubtitleMatcher` 过滤，精确同名优先；字幕读取限 2 MB 后交由 `SubtitleDecoder` 解码）、`VideoThumbnailLoader`（API 29+ `loadThumbnail` / 旧版 `MediaStore.Video.Thumbnails`，按字节数计费的 LruCache）、`SharedPrefsVideoPreferences`（`video_prefs`：历史快照与倍速）、`AppContainer` 与 `VideoApplication.container`；以及 `VideoRepository` 接口。
- 播放内核（`playback/`）：`VideoPlayer` / `PlaybackPhase` / `PlayerSnapshot`（播放内核抽象与不可变快照：队列、下标、播放状态、阶段、时长、倍速、循环模式、画面宽高比、错误）、`VideoSurfaceHost`、`ExoPlayerVideoPlayer`（Media3 ExoPlayer 懒创建，媒体 / 影片音频属性与自动音频焦点、耳机拔出暂停，队列自动连播，循环模式映射，播放中“上一首”先回开头，错误统一为“无法播放该视频”，手动切歌区分单曲循环与自动连播）；`PlaybackQueue` 增加手动上一首 / 下一首规则。
- 界面状态与基础组件（`ui/`）：`VideoUiState` / `VideoTab` / `FolderRoute` / `RecentItem` / `SubtitleState` / `PlayerRoute`（视频库页签、目录详情、最近播放、播放器路由与字幕状态）、`recentOf`（历史与视频列表对齐并倒序）、`VideoViewModel`（扫描与分组、搜索、目录进入 / 退出、播放队列与首帧快照合并、续播与看完记录、1 秒节流写入历史、退后台暂停并落盘、外部文件选择期间不误暂停、倍速持久化、循环模式切换、同名字幕自动加载与手动字幕加载及失败提示）；主题与动效 `VideoTheme` / `VideoPalette` / `LocalVideoPalette` / `VideoShapes`、`VideoMotion`；通用组件 `VideoIcons`（全部自绘 ImageVector，无图标库依赖）、`VideoHaptics` / `pressBounce`、`VideoThumbnail` / `LocalThumbnailLoader`、`VideoBadge`、`WatchProgressBar`、`EmptyState`、`FilterPill`、`RoundIconButton`、`LoadingBlock`、`DayHeader`、`ShimmerBox`。
- 界面层（`ui/`、`MainActivity`）：`VideoApp`（主题 + 缩略图加载器注入 + 权限闸门 + 系统返回键逐级处理 + 统一 Snackbar 提示）、`PermissionScreen`（暖色光晕引导页，被拒后引导去系统设置）、`VideoLibraryScreen`（全部按日期分组 / 目录 / 最近播放 / 多关键词搜索 / 目录详情，缩略图卡片带观看进度与时长角标）、`PlayerScreen`（自绘控制层的全屏播放器：按宽高比自适应的 SurfaceView、单击显隐控制、双击左 / 右 / 中快退快进与暂停、横滑进度、左半屏竖滑亮度、右半屏竖滑音量及 HUD、SRT 字幕叠加、进度条拖动、上一首 / 播放暂停 / 下一首、倍速 / 队列 / 字幕底部面板、系统文件选择器手动选字幕、续播提示与“从头播放”、缓冲转圈、错误重试覆盖层、横竖屏切换、沉浸式隐藏系统栏与常亮、退出恢复亮度与方向）、`MainActivity`（单 Activity 入口，退后台暂停并保存进度）、`VideoViewModel` 增加 `consumeError` 与 `currentPositionMs`。
- 单元测试 135 个（16 个测试类 + 夹具），其中 `VideoViewModelTest` 用假仓库 / 假偏好 / 假播放内核覆盖扫描、搜索、续播、历史节流、自动连播、字幕加载与播放器命令。
