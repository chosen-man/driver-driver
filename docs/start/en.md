# Driver Driver for Android

**English** · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Find GPU drivers for your emulator, follow creators on GitHub and keep track of what worked for each game.

**[Download the latest APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> Version 0.9.3 uses English menus. The APK installs Driver Driver. The ZIP or ADPKG is the file you select in your emulator.

## Should I change drivers?

If the game looks right and runs well, keep the system driver. If textures disappear or the game crashes, another driver might help. First check whether your emulator lets you import GPU drivers. Turnip targets supported Qualcomm Adreno GPUs. Avoid Adreno packages on Mali.

## Try one game

1. Install the **.apk** under **Assets** on GitHub. Driver Driver needs Android 8 or later. Some drivers require a newer version. You don’t need root or a GitHub account.
2. Choose **Simple** for your first driver or **Advanced** to compare releases. The walkthrough uses real controls. Tap **Skip** to leave it at any time.

<img src="../screenshots/guide/modes.png" alt="Choose Simple or Advanced" width="640">

3. Tap **Choose a folder**. In Android’s file picker, create a folder called **Drivers** inside Documents. Open it and confirm with **Use this folder** and **Allow**.
4. Check the GPU and the creator’s notes. If you’re unsure, keep the system driver. Otherwise, download one ZIP or ADPKG and leave it intact.

<img src="../screenshots/guide/simple-start.png" alt="Choose a folder for your driver files" width="640">

## Try one driver, then switch back if needed

After the download, tap **Show install steps**. In Advanced, open **My drivers → Install guide**. Note your current driver. In the game’s graphics settings in your emulator, look for **GPU driver** or **Driver manager**. Import and select the file. Restart the game and try the same scene.

<img src="../screenshots/guide/install.png" alt="Find the filename and folder before you open your emulator" width="640">

If it runs worse, close the game, choose **System**, **Default** or your last working driver and relaunch. Android’s system driver stays unchanged.

<img src="../screenshots/guide/switch-back.png" alt="Change back to the last driver that worked" width="640">

## Follow a creator

In **Advanced**, finish the walkthrough or tap **Skip**. In **Drivers → Creators → Add own**, tap **Continue** if prompted. Paste the creator’s public GitHub repository or `owner/repository`, then choose **Add source**. Look for driver files under **Releases**. Avoid the automatic source code archives.

**[Report a problem](https://github.com/chosen-man/driver-driver/issues/new)** · Include the GPU, Android version, emulator, game and driver filename. Leave out codes, personal details and private files.
