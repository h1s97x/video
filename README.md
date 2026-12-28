# ZenKit 视频（ZenKit Video）

面向国内使用习惯的 Android 原生本地视频播放器，全简体中文界面，纯本地运行：不申请联网权限（无 `INTERNET` 权限，无法访问网络）、无账号、无云同步、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP 已完成**（1.0.0）。单元测试（166 个）与 debug 构建通过；已在模拟器（Android 16）上验证视频库、播放与自动连播、错误覆盖层、SRT 自动字幕、后台播放与通知栏媒体控制、画中画，其余界面交互与手势尚未逐项验证，未验证项与降级项见 `TODO.md`。

## 功能

- 视频库：MediaStore 扫描本地视频（缩略图 + 时长角标），按日期分组（全部）、按目录聚合（目录，常见目录显示中文名）、目录详情、搜索（空格分隔多关键词）、最近播放（带观看进度）
- 播放器：Media3 ExoPlayer 播放，进度条拖动、倍速 0.5× / 0.75× / 1.0× / 1.25× / 1.5× / 2.0×、循环模式（顺序播放 / 列表循环 / 单曲循环）、横竖屏切换、播放队列面板
- 手势：单击显隐控制层；双击左 / 右 / 中 = 快退 10 秒 / 快进 10 秒 / 播放暂停；横滑调进度（满宽为时长一半，限 15–300 秒）；左半屏竖滑调亮度、右半屏竖滑调音量
- 字幕：支持外挂 SRT、WebVTT（`.vtt`）、ASS / SSA（文本与时间，忽略样式与位置）；自动匹配视频同名的 `.srt` / `.vtt` / `.ass` / `.ssa`（含 `movie.zh.srt`、`movie.chs.ass` 等语言后缀），也可在播放器内通过系统文件选择器手动选择（按扩展名与内容自动识别格式）；支持 UTF-8 / UTF-16 BOM / GBK 解码，可开关与更换。Android 11+ 上 `.vtt` / `.ass` / `.ssa` 属于非媒体文件，需在字幕面板开启「所有文件访问权限」后才能自动匹配（`AndroidManifest.xml` 声明了可选的 `MANAGE_EXTERNAL_STORAGE`，仅在用户主动点击时跳转授权），否则请手动选择文件
- 续播与历史：播放位置每秒节流落盘，退出或切后台时保存；再次打开从上次位置继续（不足 3 秒从头播，距结尾 5 秒内视为已看完），提供“从头播放”按钮
- 后台播放与通知栏：退出应用或切到其他应用后继续播放（`mediaPlayback` 前台服务），通知栏与系统媒体控件提供上一首 / 播放暂停 / 下一首 / 关闭，点击通知回到播放器；支持锁屏 / 耳机媒体按键（平台 `MediaSession`）
- 画中画：播放中按 Home 自动进入小窗（Android 12+，Android 12 以下按 Home 主动进入），或点播放器右上角画中画按钮；小窗隐藏控制层与手势、保留字幕，提供上一首 / 播放暂停 / 下一首操作按钮，宽高比随画面比例并夹在系统允许范围内
- 播放队列：从当前列表（全部 / 目录 / 搜索 / 最近）生成队列，自动连播，队列面板可点击任意一项切换
- 权限：按系统版本申请（Android 13+ 视频权限、Android 14+ 兼容“仅选择的视频”部分授权、旧版存储权限），被拒后可跳转系统设置；另提供可选的「所有文件访问权限」入口用于自动匹配 `.vtt` / `.ass` / `.ssa` 外挂字幕，不授予不影响其它功能
- 隐私：不申请联网权限（无 `INTERNET` 权限）、无账号、无广告、无统计，所有数据仅在本机读取与保存（注：`media3-exoplayer` 合并清单会带入 `ACCESS_NETWORK_STATE` 与 `WAKE_LOCK`，仅用于播放器内部判断网络类型与播放期间持锁，本应用不使用网络）

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，Java 17 兼容，JDK 22 构建
- minSdk 26 / targetSdk 36 / compileSdk 36
- 播放内核：Media3 1.11.2（`media3-exoplayer`）；后台播放使用平台 `android.media.session.MediaSession` + `Notification.MediaStyle` + 前台服务 `PlaybackService`（未引入 `media3-session`）
- 共享设计系统：`com.zenkit:common`（不修改共享库，通过 `-PzenkitCommonPath` 以组合构建引用本地源码）
- 图标：ZenKit v2 统一应用图标（`zenkit-app-icons-v2` 的 `video`，莓果紫主色 `#A94BD9`，白色播放卡片 + 播放键 + 双段进度条）——自适应层为 `mipmap-xxxhdpi/ic_launcher_foreground.png` + `ic_launcher_background.png`（432×432，取自资产包），由 `mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用；另含 mdpi–xxxhdpi 的 `ic_launcher.png` / `ic_launcher_round.png` 传统兜底，`AndroidManifest.xml` 指向 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/video/
  domain/                 纯 Kotlin 业务逻辑（无 Android 依赖，可 JVM 单测）：
                          VideoItem / VideoTitles（视频模型与标题）、VideoFormatter（时长 / 大小 / 清晰度 / 进度 / 日期）、
                          VideoFolderLabels（目录中文名）、VideoTimeline（按日期分组）、VideoFolderGrouper（按目录分组）、
                          VideoSearch（多关键词搜索）、PermissionPolicy（读取权限策略）、PipPolicy（画中画宽高比夹紧与千分比换算）
  domain/playback/        播放规则（纯 Kotlin）：
                          HistoryEntry / ResumePolicy / PlaybackHistory（播放历史与断点续播）、
                          HistoryCodec（历史文本快照编解码）、PlaybackSpeed / RepeatMode / PlaybackQueue（倍速、循环模式、队列上一首 / 下一首）
  domain/subtitle/        字幕（纯 Kotlin）：
                          SubtitleCue / SubtitleFile（字幕模型）、SubtitleParser / SubtitleFormat（按扩展名与内容识别 SRT / WebVTT / ASS，带格式回退）、
                          SrtParser / VttParser / AssParser（SRT、WebVTT、ASS / SSA 文本与时间解析）、SubtitleTrack（按时间查找当前字幕）、
                          SubtitleDecoder（UTF-8 / UTF-16 BOM / GBK 解码）、SubtitleMatcher（同名外挂字幕匹配，限定支持的字幕扩展名）、
                          SidecarQuery（MediaStore.Files 外挂字幕查询条件：`_display_name` 前缀匹配 + media_type 5 / 0）
  domain/gesture/         GestureMath（播放器单击分区、双击快进快退、横滑进度、竖滑亮度 / 音量换算）
  domain/VideoPreferences.kt  持久化偏好接口（历史与倍速）
  domain/VideoRepository.kt   本地视频数据来源接口（扫描、同名字幕、字幕文本）
  data/                   Android 实现：
                          MediaStoreVideoSource（MediaStore.Video 扫描、外挂字幕查询 srt / vtt / ass / ssa、字幕读取）、
                          VideoThumbnailLoader（视频缩略图 LruCache）、
                          SharedPrefsVideoPreferences（播放历史与倍速持久化）、AppContainer（手动依赖注入）
  playback/               播放内核：
                          VideoPlayer / PlayerSnapshot / VideoSurfaceHost（内核接口与快照）、
                          ExoPlayerVideoPlayer（Media3 ExoPlayer 封装：队列自动连播、循环模式、倍速、音频焦点、驱动播放前台服务）、
                          PlaybackService（`mediaPlayback` 前台服务：平台 MediaSession + MediaStyle 通知，上一首 / 播放暂停 / 下一首 / 关闭）
  ui/                     界面：
                          VideoUiState / VideoViewModel（页签、目录详情、最近播放、播放器路由与字幕状态；
                          扫描 / 搜索 / 队列 / 续播 / 字幕 / 历史落盘的状态管理，构造参数可注入以便 JVM 单测）、
                          VideoApp（主题 + 缩略图加载器注入 + 权限闸门 + 视频库 + 全屏播放器浮层 + 返回键与提示条）、
                          PermissionScreen（无权限引导）、VideoLibraryScreen（全部 / 目录 / 最近 / 搜索 / 目录详情）、
                          PlayerScreen（自绘控制层的全屏播放器：SurfaceView 自适应、手势与 HUD、字幕叠加、
                          进度条、倍速 / 队列 / 字幕底部面板、续播提示、错误重试、横竖屏切换、画中画按钮与小窗精简界面）、
                          ui/theme/（VideoTheme 调色板与排版，VideoMotion 动效令牌）、
                          ui/components/（自绘图标 VideoIcons、按压回弹与触感 Interactions、缩略图 VideoThumbnail、
                          VideoBadge / WatchProgressBar / EmptyState / FilterPill / RoundIconButton / DayHeader 等通用组件）
  MainActivity.kt         单 Activity 入口（edge-to-edge，画中画参数 / 自动进入与按钮、退后台保存进度并继续播放）
  VideoApplication.kt     持有 AppContainer
```

## 构建与测试

```bash
# 单元测试
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

- C 盘紧张时可指定 `GRADLE_USER_HOME=F:/gradle` 复用已有依赖缓存。

## 相关文档

- 变更记录：`CHANGELOG.md`
- 待办与降级项：`TODO.md`
