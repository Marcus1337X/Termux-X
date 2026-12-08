由于原版 Termux 与修改版无法直接共存，而修改包名又会导致原有软件包路径不兼容。开发者只有一部安卓手机，需要保留原版 Termux 运行 Codex CLI，同时安装修改版进行实机测试，因此应用暂时采用以下共享运行环境方案：

1. 应用共存：修改 applicationId，保留 sharedUserId="com.termux" 和官方 GitHub 签名。

2. 环境共享：参考 Termux:Float，直接复用原版 HOME、PREFIX、Bootstrap 和软件包，禁止重复初始化。

3. 身份隔离：分离应用身份与运行环境身份，解决 Provider、Intent、Socket 和服务冲突，保持原有终端功能不变。

参考：https://github.com/termux/termux-float

共享 UID 机制已在澎湃 OS 3 实机验证通过。