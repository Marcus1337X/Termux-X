# Termux-X

`Main` 将 Termux-X 的 Compose 界面挂载在原版 Termux Activity 的抽屉内容区。原版 Activity 创建终端视图、初始化 bootstrap 并绑定 TermuxService。Android 应用 ID 是 `com.termux`。上游原有的 shared UID 是插件兼容协议的一部分。

此分支的上游基线是 termux/termux-app 的 v0.119.0-beta.3（e634d8f981f48b6b89202cf0e04533f0889e03b3），代码位于 `upstream/termux-app`。根目录的 `app/src/main/java` 和 `app/src/main/res` 提供自定义界面。依赖和 bootstrap 按上游配置构建。

从仓库根目录使用 JDK 17、Gradle 8.11.1、Android SDK 36 和 NDK 22.1.7171670，运行 `gradle :app:assembleDebug`。APK 位于 `upstream/termux-app/app/build/outputs/apk/debug/`。开发构建使用上游测试签名。公开仓库会在构建完成后对 APK 重新签名，使用 Termux-X 专用密钥，并用仓库中的证书指纹验证。

公开版本在 [Termux-X Releases](https://github.com/Marcus1337X/Termux-X/releases) 发布。公开仓库的工作流每天检查原版 Termux 的发布版本。能合并的更新先构建各架构 APK，再通过模拟器的首次启动和 Shell 测试。验证通过后才会推送更新并发布。遇到源码冲突或测试失败时，可在 Actions 查看原因。Termux-X 界面开发使用 [Termux-X-Dev](https://github.com/Marcus1337X/Termux-X-Dev)。

公开测试签名版的用户需要卸载旧版后首次安装独立签名版。依赖共享 UID 的插件需要与 Termux-X 使用同一签名。

应用启动后在后台检查公开 Releases，也可从「终端设置 → 检查应用更新」手动查询。下载完成后校验 APK，最终由 Android 安装器确认。

原版 Termux 代码和许可证位于 [upstream/termux-app](upstream/termux-app/LICENSE.md)。
