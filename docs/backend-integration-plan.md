# Termux-X 后端接入与上游跟随计划

实机验证阶段暂用 [Termux 共存方案](../Termux共存.md)。原版 GitHub Termux（`com.termux`）继续管理 Bootstrap、软件包和 Codex CLI。Termux-X（`com.termux.x`）参考 Termux:Float，通过相同签名和 `sharedUserId="com.termux"` 复用原版的 `$HOME`、`$PREFIX` 和已安装命令，在自己的前台服务中创建 PTY 和终端会话。原版 Termux 无需修改。共享 UID 已由开发者在澎湃 OS 3 验证。在同一台设备上完成终端和文件联调后，移除共享 UID、GitHub 测试签名和原版宿主依赖，再以独立运行环境验收正式构建。[Termux:Float 清单](https://github.com/termux/termux-float/blob/v0.17.0/app/src/main/AndroidManifest.xml) · [Termux:Float 会话服务](https://github.com/termux/termux-float/blob/v0.17.0/app/src/main/java/com/termux/window/TermuxFloatService.java)

## 基线与分支

- **项目基线。** 查阅时，远端 `frontend-ui` 与 `backend-core` 均指向 `117fd82`，前者是默认分支。根目录的 `app/` 是分支源码，与 [本地前端归档](../frontend-ui/README.md) 中的 `app/` 一致。后端接入、集成构建及上游升级在 `backend-core` 完成，Gemini 继续负责 `frontend-ui`。纳入后续前端改动时使用明确的 Git 提交，集中处理终端接口交叉改动。[Termux-X 仓库](https://github.com/Marcus1337X/Termux-X/tree/backend-core)
- **上游基线。** 以经典 Termux GitHub 稳定版 [v0.118.3](https://github.com/termux/termux-app/releases/tag/v0.118.3)（`5b657c6`）为第一版集成基线。[v0.119.0-beta.3](https://github.com/termux/termux-app/releases/tag/v0.119.0-beta.3)（`e634d8f`）用于预发布验证。原版 APK 与 Termux-X 编入的终端库各自有版本，以经过测试的宿主版本范围为准。
- **SDK 随上游。** 稳定版基线是 `minSdk 24`（Android 7）和 `targetSdk 28`。Android 对 target API 29 及以上应用限制从可写私有目录执行二进制，共存 APK 的实际 target 和执行行为都要验收。按 Compose 和 AndroidX 的构建要求选用 `compileSdk`，编译 SDK 可高于稳定标签。预发布标签的 `minSdk 21` 涉及 Android 5／6 专用变体，上游只提供有限支持。采用该变体时，按对应发行包单独验证。[稳定版 SDK](https://github.com/termux/termux-app/blob/v0.118.3/gradle.properties) · [预发布 SDK](https://github.com/termux/termux-app/blob/v0.119.0-beta.3/gradle.properties) · [Termux 发行变体](https://github.com/termux/termux-app#installation) · [Android 执行限制](https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission)

## 临时共存构建与应用身份

1. **复用原版运行环境。** 在可移除的开发构建配置中保留自身 application ID，同时将依赖中的 Termux 环境常量保持为 `com.termux`。启动时核对宿主已安装并启用、签名和 UID 匹配、原版应用数据目录以及可读写的 `$HOME`、可执行的登录 Shell 和可用的 `$PREFIX`。区分缺少宿主、宿主还未初始化、签名不匹配和执行失败。引导用户到原版完成初始化或修复环境，避免误将系统 Shell 当成已接入的 Termux。终端与文件页从同一个运行环境入口获取经验证的路径，切到正式构建时替换该入口。[原版路径与软件包前缀](https://github.com/termux/termux-app/blob/v0.118.3/termux-shared/src/main/java/com/termux/shared/termux/TermuxConstants.java#L223)
2. **复用终端库与 Shell 启动逻辑。** 将同一上游提交的 `terminal-view`、`terminal-emulator` 和 `termux-shared` 锁在一起。参考 Float 用同一提交锁定两个直接依赖的做法，优先验证上游发布库能否按固定版本构建，必要时在独立构建目录从官方源码构建同版本产物。稳定版使用 `com.termux.shared.shell.TermuxSession.execute` 及其 `ShellEnvironmentClient` 对接 `TermuxShellUtils`。较新源码迁移到 `com.termux.shared.termux.shell` 下的 runner 和 `TermuxShellEnvironment`。把版本差异收敛在 Termux-X 自己的会话适配层里。用上游方式生成环境、选取登录 Shell 并启动 JNI PTY，保留原版前缀和命令行为。[Termux 库发布方式](https://github.com/termux/termux-app/wiki/Termux-Libraries) · [Float 构建配置](https://github.com/termux/termux-float/blob/v0.17.0/app/build.gradle) · [稳定版 TermuxSession](https://github.com/termux/termux-app/blob/v0.118.3/termux-shared/src/main/java/com/termux/shared/shell/TermuxSession.java) · [稳定版 Shell 环境](https://github.com/termux/termux-app/blob/v0.118.3/termux-shared/src/main/java/com/termux/shared/shell/TermuxShellUtils.java) · [Beta Shell 环境](https://github.com/termux/termux-app/blob/v0.119.0-beta.3/termux-shared/src/main/java/com/termux/shared/termux/shell/command/environment/TermuxShellEnvironment.java)
3. **区分双方进程和数据所有权。** 参考 Float 的私有服务，在 Termux-X 内维护多会话。清单合并后核对组件、Provider authority、Intent action、通知、进程和应用自建 Socket 使用各自的名称。Termux-X 的组件和偏好设置从自己的应用身份取值，原版组件名与 Float 自己的偏好设置上下文仅用于各自的应用。只关闭 Termux-X 创建并追踪的会话。保持原版管理 Bootstrap、APT 和其已有会话。避免复制原版 Service 或安装器，也避免启动、退出或重试时清理共享 `$TMPDIR`、重置 Shell 配置或扫描并杀掉同 UID 的进程。键盘配置、便签 JSON 和 Termux-X 自己的缓存继续存放在自己的应用目录。共用 UID 时，原版文件与配置仍是双方可访问的共享资源。[Float 服务清单](https://github.com/termux/termux-float/blob/v0.17.0/app/src/main/AndroidManifest.xml) · [原版会话服务](https://github.com/termux/termux-app/blob/v0.118.3/app/src/main/java/com/termux/app/TermuxService.java)
4. **共存签名限开发构建。** 按已验证的 GitHub Termux 签名配对。官方 GitHub 使用公开测试密钥，F-Droid、Play 或其他签名来源不在该共存构建的兼容承诺内。已安装的旧 Termux-X Debug 若签名或共享 UID 不匹配，先验证升级条件，必要时备份它的文件、便签和设置，再处理旧 Termux-X 安装。安装迁移只针对旧 Termux-X。共享 UID 自 API 29 起弃用，且 Android 不支持把已安装应用直接迁出共享 UID。核对合并后的 `sharedUserMaxSdkVersion`，避免 Android 16 新安装时忽略共享 UID。共存验收完成后，将正式构建的安装身份与旧共存包分开验证，测试需要保留的数据通过导出／导入迁移。[Termux 签名说明](https://github.com/termux/termux-app#installation) · [Android 共享 UID 文档](https://developer.android.com/guide/topics/manifest/manifest-element#uid)

## UI 功能逐项接入

当前 [TerminalScreen.kt](../app/src/main/java/com/termux/x/ui/TerminalScreen.kt) 将会话、输出、工作目录和输入保存在 Compose 状态里，提交命令和文件工具的「终端」操作都使用 [TerminalMockData.kt](../app/src/main/java/com/termux/x/ui/model/TerminalMockData.kt)。[文件存储](../app/src/main/java/com/termux/x/ui/model/FileToolModel.kt)、[便签](../app/src/main/java/com/termux/x/ui/model/NotesModel.kt) 和 [代码编辑器](../app/src/main/java/com/termux/x/ui/editor/CodeEditorOverlay.kt) 已有实际本地能力，可以保留交互并更换文件根目录。

| 当前 UI | 对应能力与接入方式 |
| --- | --- |
| 终端输出、滚动、光标、文本选择 | 用 Compose `AndroidView` 嵌入上游 `TerminalView`，绑定真实 `TerminalSession`。上游处理颜色、光标、历史、备用屏和全屏程序。Compose 承载外围导航、面板和主题。 |
| 系统输入法、虚拟键、硬件键 | 复用 `TerminalView` 的输入链路和上游 `KeyHandler`。接通修饰键、方向键、功能键、Tab、回车、退格、粘贴和滚动等现有选项。验证应用光标模式、中文输入及宽字符。 |
| 会话新建、切换、命名、关闭 | 由 Termux-X 服务持有自己创建的会话句柄，面板订阅状态并绑定选中会话。Activity 重建可以重连仍存活的服务。共享 UID 和文件无法让两边自动共享会话列表、PTY 或滚动历史。原版 Codex 会话继续在原版运行。 |
| 文件工具「终端」 | 主要用于从项目列表进入项目根目录。选中单个项目或普通文件夹，且当前会话的 Shell 已回到空提示符时启用。点击后复用当前会话，将工作目录切换到所选目录，再返回终端页。前台程序运行中、等待程序输入、有未提交命令或状态未知时禁用。 |
| 当前目录与删除保护 | 尝试通过 `TerminalSession.getCwd()` 读取本应用 Shell 进程的目录，读取不到时显示未知。删除前重新核对已知活会话路径。原版会话、嵌套 Shell、其他进程和命令行删除超出该 UI 的保护范围。目录改名后从真实进程刷新。 |
| 目录、项目、搜索、属性、文件操作、压缩解压 | 文件工具属于 Termux-X 扩展。复用 `RealFileStorage`，将根设置为已确认的原版 `$HOME`，项目路径挂在它下面。首次初始化时避免在共享目录写入演示文件，使用真实路径显示和文件操作。将扫描与写操作放到 I/O 线程，在进入工具时或操作完成后刷新。避免递归跟随符号链接，处理 `~/storage`、链接越界、同名覆盖和归档解压边界。 |
| 编辑、预览、分组、批量导出 | 编辑器、WebView 预览和 JSON 便签属于 Termux-X 扩展。打开文件时记录版本信息，保存前识别另一端修改或删除，发生冲突时由用户选择。便签留在 Termux-X 私有路径，导出写入用户选定的目录。预览保留文件与内容访问限制，并验证共享 HOME 对预览不可直接访问。 |
| 系统杀进程后恢复与插件 | 能恢复界面配置和可重连的服务状态。被系统终止的 PTY 和前台程序无法恢复。原版支持的插件照常与原版配对。要求某插件直接打开或控制 Termux-X 会话时，需要逐个核对接口。 |

[TerminalView](https://github.com/termux/termux-app/blob/v0.118.3/terminal-view/src/main/java/com/termux/view/TerminalView.java) · [PTY 和工作目录](https://github.com/termux/termux-app/blob/v0.118.3/terminal-emulator/src/main/java/com/termux/terminal/TerminalSession.java) · [Termux:Float 启动独立会话](https://github.com/termux/termux-float/blob/v0.17.0/app/src/main/java/com/termux/window/TermuxFloatService.java) · [原版会话服务](https://github.com/termux/termux-app/blob/v0.118.3/app/src/main/java/com/termux/app/TermuxService.java)

### 从项目打开终端

「项目」视图把 `$HOME/project-storage` 下的每个一级文件夹视为一个项目。选择 `demo` 项目并点「终端」时，当前会话进入 `$HOME/project-storage/demo`。从「目录」视图选中的普通文件夹也沿用同一操作，始终以选中项的实际路径为准。[现有项目路径与按钮规则](../app/src/main/java/com/termux/x/ui/model/FileToolModel.kt)

`TerminalSession.isRunning()` 只能判断会话进程是否仍在运行。会话适配层需要从已支持的 Shell 接收提示符状态，并跟踪当前输入是否仍为空。首版验证默认 Shell 的提示符集成。每次开始编辑命令或向 PTY 提交输入时撤销就绪状态，收到有效的空提示符事件后恢复。切换会话、断开连接或进入无法识别状态的 Shell 时重新核对。[Termux 会话进程状态](https://github.com/termux/termux-app/blob/v0.118.3/terminal-emulator/src/main/java/com/termux/terminal/TerminalSession.java#L262) · [Bash 提示符变量](https://www.gnu.org/software/bash/manual/html_node/Bash-Variables.html)

点击时再次核对当前会话、空提示符状态和目标目录。将状态检查和目录切换请求纳入同一个输入队列，防止连点或按键抢占。对路径按 Shell 规则作为单个参数传递，并以实际工作目录确认切换结果。

## 实施顺序与验收

1. **最小共存构建。** 在 `backend-core` 增加独立的开发构建入口，接入固定提交的上游库与共享 UID 签名配置。在模拟器上验证两包安装、UID、签名、原版 Bootstrap 检测和清单无冲突。验证原版缺失、未初始化、渠道不匹配时的提示。再在现有澎湃 OS 3 手机上增量装 Termux-X，检查原版 Codex 会话仍可操作。实机验证用独立测试目录，覆盖退出、重启及卸载 Termux-X 时原版 HOME 和运行环境仍可用。
2. **打通一条真实 PTY。** 把 Compose 的模拟终端替换为 `TerminalView` 和有明确生命周期的会话服务。核对 `$HOME`、`$PREFIX`、`PATH`、`TMPDIR`、登录脚本及工作目录，执行原版已安装的程序。验收彩色输出、`Ctrl+C`、Tab 补全、全屏应用、IME 与硬件键、键盘切换时的窗口尺寸更新、光标闪烁及正常退出。关注应用切后台、Activity 重建、屏幕锁定及会话退出提示，确认服务关闭只影响 Termux-X。
3. **接通多会话并覆盖旧系统。** 测试同时运行原版会话和两条 Termux-X 会话，验证焦点、按键、重命名和关闭互不串线。用 AndroidX 兼容入口迁移现有的 API 30 键盘调用，为窗口缺口、对比度和圆角 API 加版本保护。处理 API 26 才有的 `java.nio.file`，覆盖 API 24／25 的符号链接、权限读取和文件移动。构建时核对依赖的最低 SDK 和原生库 ABI。至少用最低支持系统、API 25、Android 16 模拟器和 arm64 实机覆盖。16 KB 页环境单独验证 JNI 加载和原版软件包执行。[入口 Activity](../app/src/main/java/com/termux/x/MainActivity.kt) · [文件 I/O](../app/src/main/java/com/termux/x/ui/model/FileToolModel.kt) · [Android 16 KB 页支持](https://developer.android.com/guide/practices/page-sizes)
4. **接通共享文件并迁移旧前端数据。** 在专用测试目录中验证原版 Shell 写入后 Termux-X 可见，编辑后原版可读。在「项目」中选中项目并点击「终端」，验收原会话中的 `pwd` 指向该项目根目录。普通目录入口也验证 `pwd` 与所选项一致。覆盖前台程序运行、等待密码、未提交输入、切换会话、程序退出后按钮恢复以及含引号、中文和空格的路径。文件操作另覆盖越界符号链接、共享目录改名删除、并发编辑、解压失败和重复导入。旧前端保存在 `com.termux.x/files/home` 的文件和项目作为显式导入源，遇到同名文件先提示。备份旧便签与设置，再处理签名或 UID 改动导致的旧包升级问题。
5. **验证共存阶段的兼容性。** 模拟宿主 Termux 先升级、Termux-X 先升级、两者依次升级和候选失败四种情形。关键断言包括安装身份与 UID 一致、应用能重连支持范围内的宿主、既有软件包与配置可用、原版会话未被 Termux-X 结束。若上游宿主升级本身会重启其进程，先用模拟器验证，避开实际运行 Codex 的会话。
6. **切换到独立运行并移除共存机制。** 共存阶段通过终端、多会话和文件互通验证后，移除共享 UID、GitHub 测试签名配置、原版宿主检测及共享目录适配。将原版 Bootstrap、安装器与软件包接到正式构建拥有的运行环境。包名与编译进软件包的前缀必须一致。若采用 `com.termux` 可沿用官方软件包与仓库，仍需验证签名差异下的备份／导入。若正式包仍使用 `com.termux.x`，需构建对应前缀的 Bootstrap 和提供所支持的软件包仓库。最终用未安装原版 Termux 的设备验收冷装、包安装、终端、文件互通及同签名升级，再发布正式构建。[上游包名与前缀说明](https://github.com/termux/termux-app/blob/v0.118.3/termux-shared/src/main/java/com/termux/shared/termux/TermuxConstants.java#L223) · [上游 Bootstrap 安装器](https://github.com/termux/termux-app/blob/v0.118.3/app/src/main/java/com/termux/app/TermuxInstaller.java)

## 自动跟随上游

- **按发行版锁定输入。** 在 `backend-core` 记录 `termux/termux-app` 的正式标签、提交与三项库的构建来源。优先直接消费同一提交的库。需要源码构建时在干净目录编译，并把兼容层保存在 Termux-X。上游正式版、预发布和 `master` 分开检测。共存阶段同步 Termux-X 用到的终端库和宿主兼容范围。正式构建同步同一上游发行版的终端库、运行环境与配套 Bootstrap。用户已安装的软件包继续通过匹配其前缀的 APT 仓库更新。
- **从发现到候选自动化。** 发现新稳定版，自动更新候选依赖，跑编译、合并清单、PTY 和 I/O 测试。共存阶段验证宿主兼容和双向升级，退出共存后改为验证独立冷装、Bootstrap 与原位升级。成功时更新一个指向 `backend-core` 的升级 PR 与候选 APK。Beta 和 `master` 做预检，提前发现 SDK、签名、共享 UID、库 API 或 ABI 变化。若上游在共存验证期间移除共享 UID 支持，当前测试包继续使用已验证的宿主版本。发现不兼容时保留上一可用构建，由 PR 或 CI 明确失败的环节。升级门槛稳定并验证后，再决定自动合并及分发权限。
- **按分支启用调度。** 现有调试构建只监听 `frontend-ui` 推送。GitHub Actions 的定时任务只在默认分支上触发，单在 `backend-core` 提交 cron 不会运行。先完成本分支的推送、PR 校验和 CLI 可调用的检查入口。启用定时更新时采用独立调度器，或与 Gemini 协调合入默认分支的最小触发文件。[现有调试工作流](../.github/workflows/build-debug.yml) · [GitHub Actions 定时触发规则](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule)

## 正式构建待定项

- **发行包名、签名与迁移。** 在独立构建阶段确认正式包名、对应软件包来源和签名。原版和临时共存包的数据需要保留时，先验证备份能够导入正式构建。[Android 共享 UID 文档](https://developer.android.com/guide/topics/manifest/manifest-element#uid) · [Termux 签名说明](https://github.com/termux/termux-app#installation)

## 共存开发构建

`backend-core` 的 `coexist` 构建使用 `gradle.properties` 固定的上游提交。用 JDK 17、Gradle 8.11.1、Android SDK 36 构建，并让环境变量 `TERMUX_X_COEXIST_KEYSTORE` 指向该提交的 `app/dev_keystore.jks`。运行 `gradle :app:assembleCoexist`，产物为 `app/build/outputs/apk/coexist/app-coexist.apk`。普通 Debug 构建仍可用于本地 UI 预览。[共存构建工作流](../.github/workflows/build-coexist.yml)

文件页先显示当前目录的直接子项，返回已访问的目录时从缓存显示并刷新。子项数量在列表显示后补齐，搜索在后台处理。读取期间保留已加载的列表，读取失败时显示错误。递归索引在搜索或需要目录树的文件操作时加载。TermuxManager 采用同样的逐层加载方式，经 Android SAF 取得原版 Termux 的 HOME 目录授权并持久化 Tree URI。共存构建通过共享 UID 直接读取 HOME。日后若需要授权访问另一安装中的 Termux HOME，可以参考 TermuxManager 的授权校验和目录查询实现。[TermuxHomeAccess.kt](https://github.com/Marcus1337X/TermuxManager/blob/9937ff41bcfe160bc9d9dcfdf971f8d82fb5ccc4/android/app/src/main/java/com/termuxmanager/app/storage/TermuxHomeAccess.kt) · [SafFileStore.kt](https://github.com/Marcus1337X/TermuxManager/blob/9937ff41bcfe160bc9d9dcfdf971f8d82fb5ccc4/android/app/src/main/java/com/termuxmanager/app/storage/SafFileStore.kt)

联调包的「终端」按钮目前以支持提示符标记的 Bash 会话为目标。终端本身沿用原版登录 Shell。自定义 Shell 或启动脚本覆盖该标记时，目录跳转保持禁用。上游自动跟随与正式独立构建按后续阶段实施。
