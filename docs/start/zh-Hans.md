# Android 版 Driver Driver

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · **简体中文** · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

查找模拟器可用的 GPU 驱动，关注 GitHub 上的开发者，记下每款游戏适合的驱动版本。只要模拟器支持导入驱动，就可以在手机、平板、安卓掌机或 Android TV 上使用。

**[下载最新版 APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> APK 用来安装 Driver Driver，ZIP 或 ADPKG 才是要在模拟器里选择的驱动文件。

## 需要换驱动吗？

如果游戏画面正常、运行流畅，保留系统驱动就好。如果出现贴图丢失或闪退，可以试试其他驱动。先确认模拟器能否导入 GPU 驱动。Turnip 适用于部分高通 Adreno GPU。Mali 设备请勿使用 Adreno 驱动包。

## 先用一款游戏测试

1. 在 GitHub 的 **Assets** 下下载并安装 **.apk** 文件。应用需要 Android 8 或更高版本，部分驱动对系统版本的要求更高。无需 root 权限或 GitHub 账号。
2. 点按地球图标选择语言。初次使用可选<strong>简易</strong>，想比较版本或关注开发者可选<strong>高级</strong>。之后可以在 <strong>设置 → 外观 → 语言</strong> 中切换语言。

<img src="images/zh-Hans-mode.png" alt="手机上的模式选择界面" width="210">

在<strong>高级</strong>模式的引导中，打开<strong>开发者</strong>，选择要关注的开发者，然后点<strong>完成</strong>。

3. 选择模拟器可以访问的文件夹。在 Android 10 及以上系统中，选择 <strong>下载 → Driver Driver</strong> 选项，按开发者分别存放文件。如果系统支持选择文件夹，也可以在“文档”中新建文件夹。
4. 核对 GPU 型号并阅读开发者说明。如果无法确认兼容性，请继续用系统驱动。确认支持后，下载一个 ZIP 或 ADPKG 文件，保留原文件，不要解压。

<img src="images/zh-Hans-home.png" alt="安卓掌机上按 GPU 筛选的驱动列表" width="710">

## 试用驱动，必要时切回原来的版本

下载完成后点 <strong>查看安装步骤</strong>。在高级模式下，打开 <strong>我的驱动 → 安装指南</strong>。记下当前驱动。在模拟器中打开游戏的图形设置，找到 **GPU 驱动** 或 **Driver manager**，导入并选中下载的文件。重启游戏，在同一场景下对比。

如果游戏没有单独的驱动选项，请查看模拟器的全局图形设置。在那里更改驱动可能会影响其他游戏。

<img src="images/zh-Hans-install.png" alt="打开模拟器前确认文件夹和文件名" width="710">

如果效果变差，退出游戏，选回**系统驱动**、**默认驱动**或上次能正常使用的驱动，再启动游戏。Android 的系统驱动不会被替换。

<img src="images/zh-Hans-recover.png" alt="切回上次能正常运行的驱动" width="710">

## 关注驱动开发者

在 <strong>高级</strong> 模式中完成引导或点 <strong>跳过</strong>。打开 <strong>驱动 → 开发者 → 自行添加</strong>，如果出现说明，点 <strong>继续</strong>。粘贴 GitHub 公开仓库的链接，或输入 `用户名/仓库名`，然后点 <strong>添加来源</strong>。请在 **Releases** 中查找驱动文件，避开 GitHub 自动生成的源代码压缩包。

## [Eden Autopilot（测试版）](../eden-preview.md)

<strong>高级 → 游戏 → Eden Autopilot（测试版）</strong>

这是一项可选功能，需要 Android 11 或更高版本和安卓版 Eden 0.2.1 标准版。经你允许，Driver Driver 会校验并复制驱动 ZIP 文件。请在 Eden 中为每款游戏选择驱动。遇到问题时，点按小虫图标即可反馈。

<img src="images/zh-Hans-autopilot.png" alt="Eden Autopilot（测试版） · 试用 Autopilot · 暂不使用 · 反馈问题" width="710">

**[反馈问题](https://github.com/chosen-man/driver-driver/issues/new)** · 请提供 GPU 型号、Android 版本、模拟器、游戏名称和驱动文件名。请勿附上验证码、个人信息或私人文件。
