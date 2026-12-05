参考`Terminal-UI.md`和`Terminal-Style.png`，使用Kotlin+Jetpack Compose复刻安卓原生界面。

创建名为`Termux-X`的GitHub私有仓库，使用`Test分支`通过GitHub Actions快速编译并下载安装包到工作目录下的`Debug`目录，如有迭代覆盖安装包。

最终将会作为Termux的现代化图形界面，因此使用模拟数据，暂不实现业务逻辑。仅适配竖向屏幕，不必适配横向。