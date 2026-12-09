# Termux-X

Termux-X 是基于 Termux 的 Android 终端应用，沿用原版终端和软件包环境，并提供独立界面、文件管理、项目目录和便签。

## 下载安装

按设备架构从发布页下载 APK。安装后可在「终端设置 → 检查应用更新」查看新版。[GitHub Releases](https://github.com/Marcus1337X/Termux-X/releases)

Termux-X 沿用 `com.termux` 包名，使用项目自己的签名。如果设备上已有签名不同的 Termux，请先备份数据，再卸载旧应用并安装。依赖共享 UID 的插件需使用相同签名。

## 从源码构建

构建需要 JDK 17、Gradle 8.11.1、Android SDK 36 和 NDK 22.1.7171670。请在仓库根目录运行以下命令。

```sh
gradle :app:assembleDebug
```

APK 位于 `upstream/termux-app/app/build/outputs/apk/debug/`。

## 上游

项目定期检查 Termux 的新版本，构建和测试通过后自动发布。[Termux 上游仓库](https://github.com/termux/termux-app) · [上游许可证](upstream/termux-app/LICENSE.md)
