# Changelog

All notable changes to ZenKit Video will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- Android 原生工程骨架：单 `:app` 模块 + `com.zenkit.video` 包名，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统与 `media3-exoplayer` 1.11.2。
- 中文文档骨架：`README.md`、`CHANGELOG.md`、`TODO.md`。
- 纯 Kotlin 领域层基础（`domain/`，无 Android 依赖）：`VideoItem` / `VideoTitles`（标题去扩展名与占位）、`VideoFormatter`（时长、大小、清晰度档位、进度、日期、路径）、`VideoFolderLabels`（相机 / 截图 / 录屏 / 微信等中文目录名）、`VideoTimeline`（按本地日期分组，今天 / 昨天 / 日期标题与星期）、`VideoFolderGrouper`（按 bucket 聚合目录，统计数量 / 大小 / 总时长，封面取最新）、`VideoSearch`（空格分隔多关键词 AND，匹配标题 / 文件名 / 目录 / 路径）、`PermissionPolicy`（Android 13+、Android 14+ 部分访问、旧版存储权限）。
- 单元测试 31 个（6 个 domain 测试类 + 夹具）。
