# 视频

Android 原生本地视频播放器，简体中文界面，纯本地运行：不声明 `INTERNET` 权限，无账号、无云同步、无广告、无统计。

## 主要功能

- **视频库**：扫描本机视频并按日期或目录分组，常见目录显示中文名；支持空格分隔的多关键词搜索与「最近播放」（带观看进度）。
- **播放**：基于 Media3 ExoPlayer，支持进度条拖动、0.5× / 0.75× / 1.0× / 1.25× / 1.5× / 2.0× 倍速、顺序播放 / 列表循环 / 单曲循环、横竖屏切换与播放队列自动连播。
- **手势**：单击显示或隐藏控制层；双击左 / 右侧快退或快进 10 秒，双击中间播放暂停；横滑调进度；左半屏竖滑调亮度，右半屏竖滑调音量。
- **字幕**：支持外挂 SRT、WebVTT、ASS / SSA，自动匹配与视频同名的字幕文件，也可在播放器内手动选择；支持 UTF-8、UTF-16 与 GBK 解码，可随时开关或更换。
- **续播与历史**：播放位置自动保存，再次打开从上次位置继续，也可选择「从头播放」。
- **后台播放与画中画**：切到后台后继续播放，通知栏与系统媒体控件提供上一首 / 播放暂停 / 下一首 / 关闭，支持锁屏与耳机媒体按键；播放中可进入画中画小窗（Android 12+ 按 Home 自动进入，低版本点击画中画按钮）。
- **界面与动效**：浅色 / 深色主题随系统切换，冷启动底色跟随主题；列表错峰入场、首次加载骨架屏、切页签与刷新保留滚动位置，播放器浮层与控制层带进出场动画和按压回弹。

## 系统要求

- Android 8.0（API 26）及以上
- 目标 SDK 36，编译 SDK 36

## 安装与构建

需要 JDK 17 与 Android SDK 36。依赖本地共享库 zenkit-common，构建前需先将其发布到本地 Maven 仓库或按项目配置传入其路径。

```bash
./gradlew :app:assembleDebug -PzenkitCommonPath=<zenkit-common 路径>
```

构建产物位于 `app/build/outputs/apk/debug/app-debug.apk`，可通过 `adb install` 安装。单元测试使用 `./gradlew :app:testDebugUnitTest`。

## 权限与隐私

| 权限 | 用途 |
| --- | --- |
| `READ_MEDIA_VIDEO` | Android 13+ 读取本机视频 |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ 兼容「仅选择的视频」部分授权 |
| `READ_EXTERNAL_STORAGE`（仅 Android 12 及以下） | 旧系统读取本机视频 |
| `MANAGE_EXTERNAL_STORAGE`（可选） | 仅在用户主动开启后用于自动匹配 `.vtt` / `.ass` / `.ssa` 字幕，不开启也可手动选择字幕文件 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | 退到后台或画中画时继续播放 |
| `POST_NOTIFICATIONS` | Android 13+ 显示播放控制通知；不授予时仍会出现在系统媒体控件中 |

- 未声明 `INTERNET`，无法访问网络。播放组件的传递依赖会带入 `ACCESS_NETWORK_STATE` 与 `WAKE_LOCK`，仅用于播放器内部判断网络类型与播放期间持锁，应用自身不使用网络。
- 无账号、无云同步、无广告、无统计；播放历史、倍速等数据仅保存在本机。

## 已知限制

- 仅播放本机视频，不支持在线播放与网络串流。
- Android 11+ 上 `.vtt` / `.ass` / `.ssa` 属于非媒体文件，未开启「所有文件访问权限」时无法自动匹配，需手动选择字幕文件。
- 画中画需 Android 8.0 及以上；小窗中隐藏控制层与手势，仅保留字幕以及上一首 / 播放暂停 / 下一首操作。
- 目前仅提供 debug 构建，尚未上架应用商店。

## 许可证

本项目采用 [Apache License 2.0](LICENSE)。

Copyright 2026 H1S97X
