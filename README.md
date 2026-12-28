# ZenKit 视频（ZenKit Video）

面向国内使用习惯的 Android 原生本地视频播放器，全简体中文界面，纯本地运行：不申请网络权限、无账号、无云同步、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**工程初始化中**，功能与验证结果随各功能提交持续补充。

## 功能（规划，对标 ColorOS 17 系统视频播放器）

- MediaStore 扫描本地视频（缩略图、按日期 / 目录分组）、列表与搜索、最近播放
- Media3 ExoPlayer 播放：进度拖动、倍速 0.5×–2×、横竖屏、手势调节亮度 / 音量 / 进度、SRT 字幕
- 播放队列与自动连播、记住播放位置

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，Java 17 兼容，JDK 22 构建
- minSdk 26 / targetSdk 36 / compileSdk 36
- 播放内核：Media3 1.11.2（`media3-exoplayer`）
- 共享设计系统：`com.zenkit:common`（不修改共享库，通过 `-PzenkitCommonPath` 以组合构建引用本地源码）

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/video/
  domain/                 纯 Kotlin 业务逻辑（无 Android 依赖，可 JVM 单测）：
                          VideoItem / VideoTitles（视频模型与标题）、VideoFormatter（时长 / 大小 / 清晰度 / 进度 / 日期）、
                          VideoFolderLabels（目录中文名）、VideoTimeline（按日期分组）、VideoFolderGrouper（按目录分组）、
                          VideoSearch（多关键词搜索）、PermissionPolicy（读取权限策略）
  domain/playback/        播放规则（纯 Kotlin）：
                          HistoryEntry / ResumePolicy / PlaybackHistory（播放历史与断点续播）、
                          HistoryCodec（历史文本快照编解码）、PlaybackSpeed / RepeatMode / PlaybackQueue（倍速、循环模式、队列上一首 / 下一首）
  domain/subtitle/        字幕（纯 Kotlin）：
                          SubtitleCue / SubtitleFile（字幕模型）、SrtParser（SRT 解析）、SubtitleTrack（按时间查找当前字幕）、
                          SubtitleDecoder（UTF-8 / UTF-16 BOM / GBK 解码）、SubtitleMatcher（同名外挂字幕匹配）
  domain/gesture/         GestureMath（播放器单击分区、双击快进快退、横滑进度、竖滑亮度 / 音量换算）
  domain/VideoPreferences.kt  持久化偏好接口（历史与倍速）
  domain/VideoRepository.kt   本地视频数据来源接口（扫描、同名字幕、字幕文本）
  data/                   Android 实现：
                          MediaStoreVideoSource（MediaStore.Video 扫描、外挂 .srt 查询、字幕读取）、
                          VideoThumbnailLoader（视频缩略图 LruCache）、
                          SharedPrefsVideoPreferences（播放历史与倍速持久化）、AppContainer（手动依赖注入）
  playback/               播放内核：
                          VideoPlayer / PlayerSnapshot / VideoSurfaceHost（内核接口与快照）、
                          ExoPlayerVideoPlayer（Media3 ExoPlayer 封装：队列自动连播、循环模式、倍速、音频焦点）
  ui/                     界面状态与基础组件：
                          VideoUiState（页签、目录详情、最近播放、播放器路由与字幕状态）、
                          VideoViewModel（扫描 / 搜索 / 队列 / 续播 / 字幕 / 历史落盘的状态管理，构造参数可注入以便 JVM 单测）、
                          ui/theme/（VideoTheme 调色板与排版，VideoMotion 动效令牌）、
                          ui/components/（自绘图标 VideoIcons、按压回弹与触感 Interactions、缩略图 VideoThumbnail、
                          VideoBadge / WatchProgressBar / EmptyState / FilterPill / RoundIconButton / DayHeader 等通用组件）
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
