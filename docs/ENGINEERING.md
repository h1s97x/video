# 工程化基线（ZenKit Video）

更新于 2027-01-01。记录本仓 CI、测试、覆盖率与静态检查的现状。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`、compileSdk / targetSdk `36`、minSdk `26`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下包含 `build-and-test` 与 `sync-to-github`，在 `main.pull_request` 下包含 `pull-request-check`：

- `main.push`：`build-and-test` 运行单测、构建 debug APK、ktlint 检查、Kover XML 报告与覆盖率门槛验证；全部通过后由 `sync-to-github` 同步到 GitHub 同名仓库（`https://github.com/h1s97x/video.git`，`sync_mode: rebase`，凭据来自密钥仓库 `secret-env` 的 `env.yml`）。
- `main.pull_request`：PR 创建、重新打开或源分支推送时触发 `pull-request-check`，运行同样的单测、构建、ktlint 与覆盖率检查；不引用密钥仓库、不同步 GitHub。
- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（首次需要联网），`settings.gradle.kts` 中 JitPack 仓库仅匹配 `com.github.h1s97x` 坐标且排在镜像源之前，避免其他镜像源抢先解析；本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令（`build-and-test` 与 `pull-request-check` 相同）：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。

## 本地基线（2027-01-01）

- `:app:testDebugUnitTest`：38 个测试类、414 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- `:app:koverVerifyDebug`：通过（行覆盖率 28.29% ≥ 24% 门槛）。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck :app:koverXmlReportDebug :app:koverVerifyDebug`（本地源码联调追加 `-PzenkitCommonPath=<zenkit-common 目录>`；未运行 `gradlew --stop`，未启动模拟器）。
- 未运行：Android 仪器化测试、Robolectric、真机 / 模拟器人工验收（清单与进度见 `TODO.md`）。`ui` / `ui/components` / `ui/theme`（Compose 界面）、`playback`（ExoPlayer 内核封装与播放服务）、`data` 中依赖 `Context` / `MediaStore` / `SharedPreferences` 的实现与根包 `Application` / `MainActivity` 未做运行时测试。

## 覆盖率（Kover）

- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`，Apache-2.0）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未新增运行时依赖；已验证与当前 Gradle `9.8.2` / Kotlin `2.4.21` / AGP `9.4.1` 兼容。
- 最低门槛：`app/build.gradle.kts` 中为 `debug` 变体配置 Kover `verify` 规则 `minBound(24)`（默认 `CoverageUnit.LINE`、`AggregationType.COVERED_PERCENTAGE`），即 `:app` debug 变体行覆盖率不得低于 24%；低于门槛时 `:app:koverVerifyDebug` 失败。该任务已纳入 CNB 的 `main.push` 与 `main.pull_request` 流水线。
- 生成报告：

  ```bash
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  报告位置：`app/build/reports/kover/htmlDebug/index.html`、`app/build/reports/kover/reportDebug.xml`（JaCoCo 兼容格式）。报告与验证任务会自动触发该构建变体的单元测试。
- 基线（2027-01-01，`:app` debug 变体，38 个测试类 414 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
  | 行（LINE） | 2014 / 7118 | 28.29% |
  | 指令（INSTRUCTION） | 17869 / 68183 | 26.21% |
  | 分支（BRANCH） | 1455 / 4216 | 34.51% |
  | 方法（METHOD） | 412 / 1028 | 40.08% |
  | 类（CLASS） | 110 / 193 | 56.99% |

- 分包（行覆盖）：`domain` 合计 1143 / 1196（95.57%，其中 `playback` 263 / 263、`subtitle` 533 / 537、`gesture` 38 / 38，其余 `domain` 309 / 358）；`ui` 803 / 4167（19.27%，含状态与 ViewModel 逻辑）；`data` 44 / 358（12.29%）；`playback` 24 / 547（4.39%）；`ui/components` 0 / 655；`ui/theme` 0 / 119；根包（`Application` / `MainActivity` 等）0 / 76。
- 说明：只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），范围包含 Compose UI、依赖 `Context` / `MediaStore` / ExoPlayer 的实现与 `BuildConfig` 等；纯逻辑核心 `domain` 行覆盖约 95.6%，Android / Compose 依赖层（界面组件、主题、ExoPlayer 内核封装）在纯 JVM 单测中无法触达，是剩余未覆盖行的主要来源。行覆盖率门槛 24% 按当前 28.29% 基线设置，留出约 4.3 个百分点波动余量，用于防止覆盖率回退；如需继续提升需引入 Robolectric 或仪器化测试。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭当前代码未遵循的规则：`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`、`statement-wrapping`、`trailing-comma-on-declaration-site`。其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：主源码：`PlayerScreen.kt` 重排缩进（142 行）与 `PlaybackService.kt` 注释前补空行，`MainActivity.kt`、`VideoApp.kt`、`PlayerScreen.kt` 调整 import 排序；单测：`ResumePolicyTest.kt` 补逗号后空格。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；已纳入 CNB 的 `build-and-test` 与 `pull-request-check` 流水线。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。
