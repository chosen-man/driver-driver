# Android 版 Driver Driver

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · **简体中文** · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

查找模拟器可用的 GPU 驱动，关注 GitHub 上的开发者，记下每款游戏适合的驱动版本。

**[下载最新版 APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> 0.9.3 版的菜单为英文。APK 用来安装 Driver Driver，ZIP 或 ADPKG 才是要在模拟器里选择的驱动文件。

## 需要换驱动吗？

如果游戏画面正常、运行流畅，保留系统驱动就好。如果出现贴图丢失或闪退，可以试试其他驱动。先确认模拟器能否导入 GPU 驱动。Turnip 适用于部分高通 Adreno GPU。Mali 设备请勿使用 Adreno 驱动包。

## 先用一款游戏测试

1. 在 GitHub 的 **Assets** 下下载并安装 **.apk** 文件。应用需要 Android 8 或更高版本，部分驱动对系统版本的要求更高。无需 root 权限或 GitHub 账号。
2. 第一次使用驱动，建议选 **Simple**。想比较多个版本，可以选 **Advanced**。跟着引导实际操作，随时可以点 **Skip** 跳过。

<img src="../screenshots/guide/modes.png" alt="选择 Simple 或 Advanced 模式" width="640">

3. 点 **Choose a folder**。在 Android 文件选择器的“文档”中创建 **Drivers** 文件夹。打开文件夹，依次点“使用此文件夹”和“允许”。
4. 核对 GPU 型号并阅读开发者说明。如果无法确认兼容性，请继续用系统驱动。确认支持后，下载一个 ZIP 或 ADPKG 文件，保留原文件，不要解压。

<img src="../screenshots/guide/simple-start.png" alt="选择驱动保存位置" width="640">

## 试用驱动，必要时切回原来的版本

下载完成后点 **Show install steps**。在高级模式下，打开 **My drivers → Install guide**。 记下当前驱动。在模拟器中打开游戏的图形设置，找到 **GPU 驱动** 或 **Driver manager**，导入并选中下载的文件。重启游戏，在同一场景下对比。

<img src="../screenshots/guide/install.png" alt="打开模拟器前确认文件夹和文件名" width="640">

如果效果变差，退出游戏，选回**系统驱动**、**默认驱动**或上次能正常使用的驱动，再启动游戏。Android 的系统驱动不会被替换。

<img src="../screenshots/guide/switch-back.png" alt="切回上次能正常运行的驱动" width="640">

## 关注驱动开发者

在 **Advanced** 模式中完成引导或点 **Skip**。打开 **Drivers → Creators → Add own**，如果出现说明，点 **Continue**。粘贴 GitHub 公开仓库的链接，或输入 `用户名/仓库名`，然后点 **Add source**。请在 **Releases** 中查找驱动文件，避开 GitHub 自动生成的源代码压缩包。

**[反馈问题](https://github.com/chosen-man/driver-driver/issues/new)** · 请提供 GPU 型号、Android 版本、模拟器、游戏名称和驱动文件名。请勿附上验证码、个人信息或私人文件。
