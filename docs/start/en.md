# Driver Driver for Android

**English** · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Find GPU drivers for your emulator, follow creators on GitHub and keep track of what worked for each game. Use it on a phone, tablet, handheld or Android TV with a compatible emulator.

**[Download the latest APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> The APK installs Driver Driver. The ZIP or ADPKG is the file you select in your emulator.

## Should I change drivers?

If the game looks right and runs well, keep the system driver. If textures disappear or the game crashes, another driver might help. First check whether your emulator lets you import GPU drivers. Turnip targets supported Qualcomm Adreno GPUs. Avoid Adreno packages on Mali.

## Try one game

1. Install the **.apk** under **Assets** on GitHub. Driver Driver needs Android 8 or later. Some drivers require a newer version. You don’t need root or a GitHub account.
2. Tap the globe to choose a language. Pick <strong>Simple</strong> for help with your first driver, or <strong>Advanced</strong> to compare releases and follow creators. Change the language later in <strong>Settings → Appearance → Language</strong>.

<img src="images/en-mode.png" alt="Choosing a mode on a phone" width="210">

In the <strong>Advanced</strong> walkthrough, open <strong>Creators</strong>, choose who to follow and tap <strong>Done</strong>.

3. Pick a folder your emulator can open. On Android 10 or later, <strong>Downloads → Driver Driver</strong> groups files by creator. If Android offers a folder picker, you can also create a folder in Documents.
4. Check the GPU and the creator’s notes. If you’re unsure, keep the system driver. Otherwise, download one ZIP or ADPKG and leave it intact.

<img src="images/en-home.png" alt="Filtering releases by GPU on a handheld" width="710">

## Try one driver, then switch back if needed

After the download, tap <strong>Show install steps</strong>. In <strong>Advanced</strong>, open <strong>My drivers → Install guide</strong>. Note your current driver. In the game’s graphics settings in your emulator, look for **GPU driver** or **Driver manager**. Import and select the file. Restart the game and try the same scene.

If the game has no driver menu, check the emulator’s main graphics settings. A change there can affect other games.

<img src="images/en-install.png" alt="Find the filename and folder before you open your emulator" width="710">

If it runs worse, close the game, choose **System**, **Default** or your last working driver and relaunch. Android’s system driver stays unchanged.

<img src="images/en-recover.png" alt="Change back to the last driver that worked" width="710">

## Follow a creator

In <strong>Advanced</strong>, finish the walkthrough or tap <strong>Skip</strong>. In <strong>Drivers → Creators → Add own</strong>, tap <strong>Continue</strong> if prompted. Paste the creator’s public GitHub repository or `owner/repository`, then choose <strong>Add source</strong>. Look for driver files under **Releases**. Avoid the automatic source code archives.

## [Eden Autopilot (beta)](../eden-preview.md)

<strong>Advanced → Games → Eden Autopilot (beta)</strong>

This optional feature works with the standard Android build of Eden 0.2.1 on Android 11 or later. With your permission, Driver Driver checks and copies a driver ZIP. You choose the driver for each game in Eden. If anything goes wrong, tap the bug icon.

<img src="images/en-autopilot.png" alt="Eden Autopilot (beta) · Try Autopilot · Not now · Report a problem" width="710">

**[Report a problem](https://github.com/chosen-man/driver-driver/issues/new)** · Include the GPU, Android version, emulator, game and driver filename. Leave out codes, personal details and private files.
