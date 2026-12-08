# Termux-X

`Main` 将 Termux-X 的 Compose 界面挂载在原版 Termux Activity 的抽屉内容区。原版 Activity 创建终端视图、初始化 bootstrap 并绑定 TermuxService。Android 应用 ID 是 `com.termux`。上游原有的 shared UID 是插件兼容协议的一部分。

此分支的上游基线是 termux/termux-app 的 v0.119.0-beta.3（e634d8f981f48b6b89202cf0e04533f0889e03b3），代码位于 `upstream/termux-app`。根目录的 `app/src/main/java` 和 `app/src/main/res` 提供自定义界面。依赖和 bootstrap 按上游配置构建。历史共存版本保存在 `backend-core`。

从仓库根目录使用 JDK 17、Gradle 8.11.1、Android SDK 36 和 NDK 22.1.7171670，运行 `gradle :app:assembleDebug`。APK 位于 `upstream/termux-app/app/build/outputs/apk/debug/`。GitHub Actions 使用上游公开测试签名生成 ARM64 测试包。插件必须匹配签名来源。
