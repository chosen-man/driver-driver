# Driver Driver

Find GPU drivers for Android emulators and keep track of which ones work for each game. Follow creators on GitHub or DroidDeck on GitLab. Driver Driver runs on phones, tablets, handhelds, consoles and Android TV. To use a custom driver, you need an emulator that can import it and a file that matches your GPU.

**[Download the latest APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [First download](#first-download) · [Use it in an emulator](#use-it) · [Change the theme](#appearance) · [Fix a problem](#trouble) · [All releases](https://github.com/chosen-man/driver-driver/releases)

**Quick start** · [English](docs/start/en.md) · [Español](docs/start/es.md) · [Português (Brasil)](docs/start/pt-BR.md) · [Français](docs/start/fr.md) · [Deutsch](docs/start/de.md) · [Italiano](docs/start/it.md) · [日本語](docs/start/ja.md) · [简体中文](docs/start/zh-Hans.md) · [한국어](docs/start/ko.md) · [Bahasa Indonesia](docs/start/id.md) · [Русский](docs/start/ru.md)

> **[Driver Driver 0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)** is a full release. [Eden Autopilot (beta)](#autopilot) is optional. You can also compare game and Eden versions, follow DroidDeck and report problems from the app.

| Browse releases by creator | Find a driver by game |
| --- | --- |
| ![DroidDeck releases with one file saved and another available for review.](docs/screenshots/guide/droiddeck.png) | ![Games with the optional Eden Autopilot beta above the search box.](docs/screenshots/guide/games.png) |

<details>
<summary>What changed in 0.9.5?</summary>

- **Games** now has an **Eden only** option for Switch titles. Compare the emulator and game versions in the reports you’ve loaded. Use your detected GPU or a [recognized chip and GPU pair](docs/eden-chip-matching.md) to narrow the list further.
- **Eden Autopilot (beta)** remembers your tests on this device. With your permission it can copy a checked ZIP and compare the saved driver choice for one game. You still make the selection in Eden.
- **Creators** skips the retired WinNative and Droid-Deck GitHub feeds. You can follow DroidDeck on GitLab. Existing files and notes stay in your library.
- **My drivers** keeps new downloads from separate releases independent, even when the filenames match. After reconnecting a folder, you can recheck the file.
- **Report a problem** lets you review a draft, decide whether to include device details and choose how to share it.

[Read the release notes](docs/release-0.9.5.md)

</details>

## Do I need a driver?

**If your game already looks right and runs well, keep using the default.** You can use Driver Driver later if you run into a problem.

An **emulator** is the app that runs your game. The **GPU** is the part of your device that draws the picture. A **graphics driver** translates drawing instructions into work the GPU understands. Android already has one, usually called **System** or **Default** in your emulator.

Some emulators let you try another driver for a game. That can help with missing textures, flickering, crashes or slowdowns. It can also make things worse. **Turnip** is a Vulkan graphics driver (Vulkan is a way for games and emulators to communicate with graphics hardware) for supported Qualcomm Adreno GPUs. If you see **Mali** on your device, skip the Adreno Turnip packages in this guide.

Driver Driver finds and downloads files. **You choose which driver to use inside your emulator.** This leaves Android’s system driver alone. You don't need root or a GitHub account.

**Already set up?** [Find a game](#games) · [Add a creator](#add) · [App updates](#app-updates) · [Automatic driver downloads](#updates) · [GitHub sign-in](#login) · [Files and backups](#files)

## Your first game

<a id="first-download"></a>
### 1. Install Driver Driver

1. On your Android device, open the [latest release](https://github.com/chosen-man/driver-driver/releases/latest). You'll need Android 8.0 or newer.
2. Under **Assets**, tap the file ending in **.apk**. For 0.9.5 that’s [Driver-Driver-v0.9.5.apk](https://github.com/chosen-man/driver-driver/releases/download/v0.9.5/Driver-Driver-v0.9.5.apk). The `.sha256` file is for checking the download. The source code ZIP is for developers.
3. Open the APK from your downloads. If Android asks for permission to install from your browser or file manager, allow it for this install. You can turn that permission off again afterwards.
4. Tap **Install** or **Update**, then **Open**. If you're updating, install over the previous GitHub version to keep your notes.

**Already use Obtainium?** [Add Driver Driver to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.ubercharged.driverdriver%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fchosen-man%2Fdriver-driver%22%2C%22author%22%3A%22chosen-man%22%2C%22name%22%3A%22Driver%20Driver%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%7D%22%2C%22overrideSource%22%3A%22GitHub%22%7D) on your Android device to track new app releases. If the link stays in your browser, open **Add app** in Obtainium and paste `https://github.com/chosen-man/driver-driver`. Driver Driver handles the individual driver downloads.

**The APK installs Driver Driver.** The ZIP or ADPKG you download next is the driver file your emulator will open.

### First launch and walkthrough

![First launch on Android with Simple and Advanced to choose from.](docs/screenshots/guide/modes.png)

- **Simple** is for anyone new to downloading or using drivers. You get one suggestion at a time and help with each step.
- **Advanced** is marked **Recommended** if you’ve downloaded and used drivers before. You can choose creators, compare releases and check game reports.

Updating from 0.9.3 or 0.9.4 keeps your selected mode. If you’re coming from 0.9.2, the app opens in Advanced. Switch modes anytime in **Settings → Appearance**. Both modes share your folder, creators, files, notes and update rules.

The first time you open each mode, a short guide appears above the screen. Follow the outline around the next button. You’ll use the actual controls and download a real file if you choose to. If your game already runs well, you can keep the system driver.

**Tap Skip at any step** to close the guide for that mode. If Android’s folder picker is open, go back to Driver Driver first. Skipping keeps your choices and lets any download you started finish. If you close the app partway through, the guide remembers where you were.

To try again, open **? → Start walkthrough**. You can also switch modes or replay the current walkthrough under **Settings → Appearance**. If you explore another tab in Advanced and see **Guide paused**, tap **Resume** when you’re ready.

| Simple starts with your folder | Advanced starts with creators |
| --- | --- |
| ![Simple highlights Choose a folder, with Skip in the top right.](docs/screenshots/guide/simple-start.png) | ![Advanced highlights Creators in the driver list.](docs/screenshots/guide/advanced-tour.png) |

1. **In Advanced, open Creators.** Choose who to follow, then tap **Done**. In Simple you can go straight to the next step.
2. **Choose a folder.** On Android 10 or later, tap **Downloads → Driver Driver** to create a folder for each creator. For a custom location, follow the [folder instructions](#choose-storage) below. The guide reuses a working folder if you already chose one.
3. **Review the suggestion.** The guide checks your graphics chip and looks for a stable match for that model, then its family, then a unified build. You can tap **Try another**. If there’s no clear match, keep the system driver.
4. **Download the highlighted file.** Keep the ZIP or ADPKG intact. The guide moves on when the file is ready and can reuse a verified copy. In Simple, tap **Show install steps**. In Advanced, open **My drivers** and tap **Install guide** on the highlighted file.
5. **[Select the file in your emulator](#use-it).** The guide shows the folder and filename. Restart the game and check how it looks and runs. If you used an emulator shortcut, the guide asks how it went when you return. If you opened the emulator yourself, tap **How did it run?** Driver Driver can’t see which driver you selected.
6. **Tell the guide what happened.** Choose **It worked** to finish or log a test. **I had a problem** shows how to switch back. **I couldn’t find the driver menu** explains what to check if your emulator has no custom driver option.

**Need to go back in Simple?** Use the arrow under the setup title or Android’s Back button. **Previous driver** undoes **Try another**. **Back to folder** lets you keep or change your folder. From the first step, **Back to app mode** returns to the mode chooser. After a download, **Back to driver** lets you review it again. Tap **Use saved file** to continue with the copy you already have.

| When the download finishes | Return to the same file |
| --- | --- |
| ![Tap Show install steps after a download or Back to driver to review your choice.](docs/screenshots/guide/saved.png) | ![Simple shows Back to folder and Use saved file when you revisit a saved driver.](docs/screenshots/guide/saved-review.png) |

| Download a suggested file | Find the saved file in Advanced |
| --- | --- |
| ![Simple highlights Download driver for a unified driver that may work with Adreno 740.](docs/screenshots/guide/driver-choice.png) | ![The guide highlights My drivers after the download finishes.](docs/screenshots/guide/saved-step.png) |

| Open the install guide | Find the file in the emulator |
| --- | --- |
| ![The saved file has a highlighted Install guide button.](docs/screenshots/guide/install-step.png) | ![Install steps show the creator folder, filename and emulator shortcuts.](docs/screenshots/guide/install.png) |

In Simple, tap **My downloads** to find a saved file. In Advanced, tap **My drivers → Install guide**.

| Reopen a download | Switch back after a problem |
| --- | --- |
| ![My downloads and Show install steps on the Simple home screen.](docs/screenshots/guide/simple-home.png) | ![Instructions to select System or the previous driver.](docs/screenshots/guide/switch-back.png) |

The following sections cover the full Advanced controls.

<a id="choose-storage"></a>
### 2. Pick a folder you'll remember

1. In **Drivers**, tap **Choose a folder** or the current folder. You can change this later in **Settings → Downloads**.
2. On Android 10 or later, choose **Downloads → Driver Driver** for quick setup. You can use this option even on an Android TV that has no folder picker.
3. For a different location, tap **Choose another folder** if available. In Android’s picker, open **Documents** and create a folder called **Drivers**. Open it, choose **Use this folder** and allow access. On Android 8 and 9, you need a working folder picker.
4. Check the folder shown on the Drivers screen. Changing the folder affects future downloads. Your current files stay where they are.

| Pick a storage location | Adjust the driver list |
| --- | --- |
| ![Use Downloads or select a folder on your device or SD card.](docs/screenshots/guide/storage.png) | ![Filters for GPU match, prereleases, device recommendations and recent releases.](docs/screenshots/guide/folder.png) |

For your first test, leave **Automatic updates** off, **Hide GitHub prereleases** and **Recommended for your device** on, and **Show most recent only** off. That keeps older releases available if you need to go back. Tap **Done** if you opened the filters.

### 3. Choose a creator

A **creator** publishes drivers, usually on GitHub. A **repository** is their project page. A **release** is a version they published, sometimes with several files for different devices or emulators.

1. In **Drivers**, tap **Creators**. On a wide screen, look below the device details on the left.
2. Start with **Recommended**. Tap a creator to turn it on or off. A tick means it's enabled. **All creators** shows the full list, including your own additions. Switching views doesn't change what you follow.
3. Tap **Done** to close the list. Use the circular arrow to refresh.

![Creator list with Recommended selected. A tick beside KIMCHI shows it's enabled. Each row includes the GitHub project name.](docs/screenshots/guide/creators.png)

Tap the **profile icon** on a row to learn about a creator without changing who you follow. You can also open **Settings → Creators → Profile**. See what the project publishes, your saved file count and the latest release in your catalog when available. **Project**, **Releases** and **GitHub profile** take you to the original sources.

For **faux123**, the profile also links to [device tests](https://github.com/faux123/turnip-faux123-driver/blob/main/MATRIX.md), FauxVkTest, published results and [the creator’s GitHub Sponsors page](https://github.com/sponsors/faux123).

| Before following a creator | After following a creator |
| --- | --- |
| ![The faux123 profile with device testing resources and a link to sponsor the creator.](docs/screenshots/guide/faux123.png) | ![TurnipZ profile showing the last release in the catalog and manual download guidance.](docs/screenshots/guide/turnipz.png) |

**Which one should I try?** Start with a driver someone has tested with your game, GPU and emulator. [Look up a game](#games) if you're unsure. A GPU match narrows the options. It can't tell you which file will work best.

- **Adreno 740** (including the Retroid Pocket 6) — Check for your exact model first. A file marked **7xx** targets a family of GPUs. Check the notes for any exclusions or a more specific model.
- **Adreno 722** (including the Retroid Pocket Duo) — Look for a build that explicitly includes this model. Fresh setups select [Turnip Duo](https://github.com/sherft2607/turnip-adreno722-duo), [Vauzi](https://github.com/Vauzi-17/710) and [faux123](https://github.com/faux123/turnip-faux123-driver). If you upgraded, you can enable them yourself. [Banner](https://github.com/The412Banner/Banners-Turnip) has experimental 722 builds and [ARMSX2](https://github.com/bmdhacks/armsx2-turnip) targets that emulator. Both are in **All creators**.
- **DroidDeck** — WinNative moved to [DroidDeck on GitLab](https://gitlab.com/droiddeck/Drivers/-/releases). Driver Driver skips the old GitHub feeds and keeps your saved drivers. Previous followers can tap **Follow DroidDeck** in **Creators**. Everyone can enable DroidDeck in **All creators**. The app lists the standalone `DD-Turnip-Emu` ZIP for manual review. GitLab checks are public and separate from GitHub sign-in.
- **Other GPUs** — Check the GPU shown in the app. If detection is wrong and you know your Adreno family, use **Settings → Downloads → Device matching**. A manual selection changes Advanced filtering and automatic downloads. Simple and both walkthroughs always use the detected GPU. A family choice can’t confirm a specific model. If your device reports a different GPU, you can’t override it as Adreno.

[Mesa Android](https://github.com/nihui/mesa-turnip-android-driver/releases/tag/26.3.3) and [PanVK for Mali](https://github.com/zenithblue-oss/panvk-kbase-android/releases/tag/panvk-kbase-v27.0.0) need manual review. Mesa Android 26.3.3 contains a raw Vulkan library. Only use it with a loader that accepts this format. PanVK needs a compatible Arm GPU, kernel, 64-bit Android environment and loader. Check the project’s device list. The AdrenoTools archive needs at least Android 10 and the ADPKG archive at least Android 15. If in doubt, keep the system driver.

| Follow DroidDeck on GitLab | Review a standalone emulator ZIP |
| --- | --- |
| ![DroidDeck profile with project, releases and the latest version in the catalog.](docs/screenshots/guide/droiddeck-profile.png) | ![The review shows the GitLab source, file size, checksum check and download folder.](docs/screenshots/guide/droiddeck-review.png) |

**Three other projects in All creators** offer manual downloads. You can follow them for release alerts. They won’t be selected by the walkthrough or downloaded automatically. Check the release notes for your hardware, emulator and Android version before trying a build.

- [TurnipZ](https://github.com/AlexSanz0902/turnip-sd865-z/releases/tag/v0.5.0) targets Adreno 650 and added initial Adreno 740 support in 0.5.0.
- [Balemuni Apex v2](https://github.com/Balemuni/Balemunis-Aurora/releases/tag/V2) needs Android 13 or newer. The Ultimate variant targets Snapdragon 8 Gen 2.
- [Peanuts Native P1-Fix](https://github.com/Alliance-Sky/turnip-peanuts-native/releases/tag/P1-Fix) has separate archives for Adreno 6xx and 7xx on Android 12 or newer, and 8xx on Android 14 or newer.

![Downloads on Android. Device matching is set to Automatic and detects the Adreno 740.](docs/screenshots/guide/downloads.png)

#### Read the GPU label

In **Drivers**, tap **GPU matches** to see likely matches when available. Tap again to show the rest. Use **Filters → GPU match** for a specific category. These filters change what you see. Tap a filename or match label to see why it was included.

| Label | How to use it |
| --- | --- |
| **Exact GPU** | The filename, release or a device-specific creator identifies your model. A game can still behave differently. |
| **Family** | A file marked A7xx covers a group that includes the Adreno 740. Check the creator's exclusions. |
| **Unified** | The creator uses one package for several models. Check that your model is included. |
| **Experimental** | Read the notes for test builds, firmware or emulator requirements. |
| **Unclear** | There's too little information to confirm support. Try another file if you're unsure. |

**Recommended for your device** hides known mismatches. Experimental and unclear files remain available for manual review. Neither is downloaded automatically. If **Exact GPU** returns nothing, clear the GPU filter and look for a compatible family or unified build.

| See likely matches | Understand why a file appears |
| --- | --- |
| ![Four likely matches after selecting GPU matches.](docs/screenshots/guide/gpu-match.png) | ![An example of a unified build and its checksum information.](docs/screenshots/guide/gpu-why.png) |

### 4. Download one archive

1. Find a release in **Drivers**. Use **Search drivers** to narrow the list by creator, version or filename.
2. Tap **Details**. To compare two builds, choose **Compare with another release** and tap **Compare** on the second one. Check the creator's instructions and the exact file for your GPU and emulator. If the app says **GPU support unclear**, check the notes before proceeding. Skip files you can't identify.
3. Tap **Download** next to the file you want. If you see **Review**, check the source, filename, requirements and any warnings first. **Requirements** explains why a file is blocked. If you’re unsure, keep your current driver. To bookmark a release for later, tap the bookmark icon.
4. Wait for the saved message and check mark. **Install guide** opens instructions for the downloaded file. To get a fresh copy, use **My drivers → More → Download again**. Keep the full filename and **leave the archive zipped**.

| Check what the creator published | Review a file with unclear GPU support |
| --- | --- |
| ![Driver details include the filename, compatibility, comparison and GitHub buttons.](docs/screenshots/guide/driver.png) | ![Review download shows a missing GPU target, source, download size, checksum and creator folder.](docs/screenshots/guide/review.png) |

With the built-in Downloads option, the example file is here.

`Downloads/Driver Driver/StevenMXZ/Turnip_v27.0.0-R4-Unified.zip`

Each GitHub owner gets a separate folder. The owner name can differ from the creator's display name.

<a id="use-it"></a>
### 5. Select the file in your emulator

1. Open the emulator you use to play the game. Make a note of the current driver so you can switch back.
2. Open the game's settings if the emulator supports per-game drivers. Otherwise open the emulator's graphics settings. A global change can affect other games too.
3. Look for **GPU driver**, **Driver manager** or **Custom driver**. The wording varies. If you can't find it, check whether that emulator and device support custom drivers.
4. Choose **Install**, **Import** or **+** in the emulator's driver menu. Browse to the folder from step 2, open the creator's subfolder and pick the archive from step 4.
5. If the emulator adds it to a list, select the new driver and confirm. Check which driver is marked active, then restart the game.

**Getting a new file in Driver Driver doesn't switch the active driver.** Repeat this step when you want to try another version. If the emulator doesn't accept the file, leave the system driver selected and check its supported formats.

### 6. Test it and keep a way back

Load the same save or scene you tried before. Keep the resolution and other settings the same. Look for the original problem and check that menus, shadows and textures still look right.

- **Better?** In **My drivers**, tap the pin icon on that archive. Use **Pins** to find it quickly later.
- **Worse or crashing?** Close the game, return to the emulator's driver menu, choose **System**, **Default** or your previous working driver, and restart the game. You don't need to delete anything to switch back.

![My drivers shows the downloaded file, a pin, Install guide, Log a test and More.](docs/screenshots/guide/library.png)

Tap **Log a test**, enter the game title and emulator version, choose **Known good** or **Has issues**, then scroll down to add notes and tap **Save**. For example, “The black road textures are gone, but the menu still flickers.” Use the same game title and emulator spelling each time to keep results together.

![Game notes dialog with fields for the game and emulator version. Scroll inside the dialog for the verdict and notes.](docs/screenshots/guide/notes.png)

**Known good only** uses the latest completed test for each game, emulator and GPU. A failed retest replaces the earlier success for that combination. Both tests stay in your notes. **Share setup** previews the game, emulator, GPU, driver and verdict without your private notes. **Share archive** sends the actual file to an app you choose.

<a id="games"></a>
## Find a driver by game

**Advanced** lets you search, compare and save setups. When you open a shared report in Simple, you can read it without changing your downloads.

1. Open **Games**. Type part of a title or tap one of your five most recently tested games to fill in the search box. Tap **Find games** or use the keyboard search key. Check the platform before choosing **View reports**. If your game doesn't appear, try a shorter title.
2. Select **Same GPU only** to narrow the community reports. Compare the device and emulator too. Tap **Load more reports** to check another page. The filter applies to the pages you've loaded. If a report omits the GPU name, Driver Driver checks the chip ID against EmuReady’s public catalog. Turn off the filter to include reports where the GPU is still unknown.
3. On a report, tap **Show driver & settings**. Check what the player actually used. **Save report for this game** bookmarks the report even if the file isn't available.
4. If Driver Driver finds a unique matching filename, review the source, then tap **Download** or **Save for this game**. If there's no match, try **Drivers → Filters → Older releases** and check that creator is enabled. Return to the report or open the original on EmuReady.

| Find the right game | Compare similar hardware |
| --- | --- |
| ![Mario Kart 8 Deluxe with View reports and Eden only in the search results.](docs/screenshots/guide/search.png) | ![Same GPU only filters the loaded reports for Adreno 740.](docs/screenshots/guide/reports.png) |

When your own test history matches the game title and detected GPU, **Your last working driver** shows a successful archive for each emulator. A later failed test rules that archive out for that combination. Share or download the older file and [select it in the emulator](#use-it).

You can remove an unwanted bookmark from **Saved reports** even when offline. Tap **Undo** to put it back. If your device cannot save a change, DD keeps the last saved version. Free some storage and tap **Retry**. If a page or report fails to load, try the same button again. DD keeps the reports you already loaded. If a driver conflicts with the listed GPU or yours, DD explains the mismatch and leaves the original report available to read.

Choose **Eden only** on a Switch game. Use **Eden version** and **Game version** to narrow the results. On supported devices you can also compare the [chip and GPU](docs/eden-chip-matching.md). Loading more reports updates the counts. For example, when we checked *Mario Kart 8 Deluxe*, 2 of the 140 Eden reports matched Eden 0.2.1 and game version 3.0.4. Your results can change as players add reports.

Reports come from [EmuReady](https://www.emuready.com). Searching sends your query and opening reports sends the selected IDs. Your test notes, driver library and GitHub token stay out of those requests. No EmuReady account is needed. [Privacy policy](https://www.emuready.com/privacy) · [Public API](https://www.emuready.com/docs/api/reference)

<a id="autopilot"></a>
## Eden Autopilot (beta)

**This feature is optional.** It’s for the standard Android build of **Eden 0.2.1** on Android 11 or newer. You can skip it and keep using the regular install guide for any compatible emulator.

1. Go to **Advanced → Games → Eden Autopilot (beta)**. Choose **Try Autopilot** or **Not now**.
2. Pick **Set up a game**. Copy its details from Eden or fill in the fields yourself. Check the active game update.
3. Choose **System driver** or review a compatible ZIP you downloaded in Driver Driver. For a ZIP, choose **Copy or verify in Eden**, then select Eden’s `gpu_drivers` folder.
4. **Select the driver for that game in Eden.** If Eden asks how to launch, choose **Custom**. A saved setting alone can’t tell you which driver ran.
5. Try the same part of the game. Save your result or choose **Not tested** if you’re unsure. The bug icon opens an optional report you can review before sending.

| Start or skip the beta | Compare emulator and game versions |
| --- | --- |
| ![Eden Autopilot beta invitation with Try Autopilot, Not now and Report a problem.](docs/screenshots/guide/autopilot.png) | ![Eden reports filtered by emulator and game version.](docs/screenshots/guide/eden-filters.png) |

[Follow the illustrated guide](docs/eden-preview.md) · [Report a beta issue](docs/eden-preview.md#report-a-problem)

<a id="add"></a>
## Add a creator or suggest one

The list is handpicked. It doesn't automatically find every GitHub project.

1. Open a creator's public GitHub repository. Check **Releases** for downloadable driver ZIP or ADPKG files. GitHub's automatic source code downloads aren't driver packages.
2. In **Advanced**, finish the walkthrough or tap **Skip**. Open **Drivers → Creators → Add own** and tap **Continue** if the introduction appears.
3. Paste the project address or just `owner/repository`. For example, the project part of `https://github.com/Vauzi-17/710` is `Vauzi-17/710`. This example is already built in, so you can simply enable it in **All creators**.
4. Tap **Add source**. Custom sources start in notification mode. To propose a source for everyone, tap **Creators → Suggest a creator** and review the public GitHub issue before submitting it.

| Your first custom creator | Enter the repository |
| --- | --- |
| ![First-use guide showing where to find a GitHub repository name.](docs/screenshots/guide/add-guide.png) | ![Add a GitHub creator with the owner/repository field and Add source button.](docs/screenshots/guide/add.png) |

<a id="app-updates"></a>
## Update Driver Driver itself

**Coming from 0.9.1 or earlier?** [Install the latest APK](#first-download) once to get app alerts. The older versions only check for driver releases.

1. Tap the **gear** and choose **App updates**. Here you can see your installed version, the last successful check and **Check now**.
2. Leave **Automatic app checks** on for a banner when a new stable APK is ready. Driver Driver checks GitHub on opening if it hasn't checked recently and schedules a background check about every 12 hours. Android decides the timing. You can turn this off and use **Check now** at any time.
3. To hear about updates while the app is closed, tap **Enable Android alerts** and allow notifications. If you previously blocked alerts, enable **Driver Driver app updates** in Android's notification settings. You'll still see the banner with Android notifications off.
4. Tap the banner, the notification or the new version in Settings. Review the release on GitHub, download the **.apk** under **Assets**, open it and choose **Update**. Keep your existing installation so your notes and creator choices carry over.

![App updates showing the installed version, Check now, Android alerts, the last successful check and the automatic checks switch.](docs/screenshots/guide/app-updates.png)

Closing the banner hides it for that version. The release stays available in Settings. If a check fails, the last successful check time stays visible. App checks use the public Driver Driver release page and work without GitHub sign-in, a driver folder or automatic driver downloads.

<a id="updates"></a>
## Set up automatic downloads

If you only want to check for drivers when you open the app, use the refresh arrow instead.

1. Choose a folder and enable the creators you follow. In **Settings → Downloads**, turn on **Automatic updates**. This schedules a check roughly every 12 hours. Android decides the exact timing.
2. Tap **Settings → Downloads**. Leave **Unmetered network only** on to avoid using metered data. The last background check appears below the switch.
3. Select **Creators** in Settings. Tap **Allow release notifications** and accept Android's prompt if you'd like alerts.
4. Choose a rule for each enabled creator. For automatic downloads, tap **Size limit** to cycle through 25, 50 or 100 MiB and no limit. For manual downloads, choose **Notify** or **Off**. Tap **Done** when finished.

![Creator settings with notifications, download rules and a size limit.](docs/screenshots/guide/updates.png)

| Rule | What happens |
| --- | --- |
| **Notify** | Get an alert about a new release and choose the file yourself. A good starting point. |
| **Download** | Save a new archive automatically when there's one eligible choice within your limit. |
| **Balanced** or **Performance** | Look for the creator's `-b_` or `-p_` filename marker. Many creators don't use these markers. |
| **Off** | Skip background checks for this creator. You can still browse manually. |

A custom creator starts on **Notify**. If you explicitly choose automatic downloads for that project, the release must identify an Android package, match your selected GPU and include a SHA-256 checksum from GitHub.

For DroidDeck, **Notify** can still alert you about a verified newest release if only an older archive failed its check. DD waits if it can’t confirm which release is newest. A partial check never starts an automatic download.

If there are several possible files, no eligible automatic match or a file over the size limit, look for a notification and review the release manually. Automatic downloads save files only. Your emulator keeps using the driver you selected.

<a id="login"></a>
## Sign in to GitHub (optional)

If you refresh often or see a request limit message, signing in raises the usual GitHub API allowance from 60 to 5,000 requests per hour. This counts requests for release information. A single refresh can use several requests.

1. Open **Settings → Downloads**. Look for **GitHub guest** and tap **Sign in**.
2. Tap **Copy code & open GitHub**. Sign in on GitHub, paste the code for the request you just started, and review the authorization for Driver Driver.
3. Return to Driver Driver. It checks automatically. Tap **I've authorized** if you're still waiting. **Hide** leaves the check running. **View code** brings the window back.
4. Look for your account name and **Sign out** where **GitHub guest** used to be. If the request expires, tap **Retry** for a new code.

![GitHub guest, Sign in and the project star link in Settings under Downloads.](docs/screenshots/guide/github.png)

Keep your code private. Driver Driver uses GitHub's device flow without requesting repository scopes. Credentials are encrypted using Android Keystore. Use **Cancel sign-in** to abandon a pending request or **Sign out** to remove the saved session from the app.

<a id="files"></a>
## Manage files and back up your notes

**My drivers** checks that linked files are still accessible and the right size when you return to the app. Tap **Show problems only** to see what needs attention. Expand **More** on a file to open, share, download again, delete or forget it.

1. **Moved a file?** Tap **Relink** and pick the original archive, even if you renamed it. The app compares the contents against the saved checksum. A match reconnects the file read-only. To delete a relinked file, use Android's Files app.
2. **Lost a file or changed its contents?** Tap **Download a new copy**. If the original upload is still available, the app saves it in the creator's folder. It leaves existing files alone. If an older download lacks a checksum, use this option to get a verifiable copy.
3. **The creator changed the file at the same link?** Tap **Download as separate driver**. Your old entry keeps its tests and pin. Log a new test for the new file before relying on it. If you already saved the new version, look for **New file saved separately**.

For a full check or a backup, open **My drivers → Storage & backup**. Before moving devices or uninstalling the app, export your library and copy any driver files you want to keep.

![Storage and backup tools showing Storage, Check all files, Export library and Import / merge.](docs/screenshots/guide/backup.png)

| Task | Steps |
| --- | --- |
| Check downloads | Tap **Check all files**. The result tells you whether the file matches GitHub’s checksum, your original download or a backup. A size match alone can’t verify the contents. Use **Show problems only** if any files need attention. |
| Find a missing file | Tap **Storage** to see linked files, then **Check file**. If access changed, select the folder again. Use **Relink** or **Download a new copy** to recover the archive. |
| Back up notes | Tap **Export library** and save the JSON file somewhere safe. It contains game notes and GitHub links. Keep it private and copy the archive folder separately. The app checks the restore limits of 10,000 drivers and four million characters before asking where to save. |
| Restore notes | Tap **Import / merge**, select the JSON file, review the counts and tap **Merge**. Existing notes win for the same archive. Different uploads at a reused URL stay separate. Relink matching files or download them again. |
| Share a file | Tap **Share archive** to choose a receiving app. **Open** works if an installed app handles the file. You can always browse to the file inside your emulator. |

### Delete file or Forget?

- **Delete file** permanently removes the linked archive. The library entry and game history stay. If you also want to remove the record, delete the file first.
- **Forget** removes the library entry and its notes. The archive stays in your folder. Use **Undo** if you forgot a record by mistake. Undo can't restore a deleted file.

When separate releases use the same name and contents, new downloads keep their own files. If two older entries already point to one file, DD blocks deletion to protect the other entry. Check your notes before you forget a record or link it to a separate copy.

Both actions ask for confirmation. Tap the filled pin to unpin a protected archive first. If the app can't confirm the file belongs to the selected folder, check its location before trying again. Automatic downloads skip a copy you deliberately deleted. You can still download it again manually.

![Delete confirmation showing the creator and filename and explaining that game history is kept.](docs/screenshots/guide/delete.png)

<a id="trouble"></a>
## Troubleshooting

| What you see | What to try |
| --- | --- |
| No drivers listed | Enable a creator, clear the search and tap refresh. Check your connection and any error beside the source. |
| A creator failed to refresh | Tap **Details** for the reason. **Try again** checks just the affected creators. Saved results can be older than the creator’s release page. |
| GitHub request limit reached | Wait until the time shown or [sign in](#login) for a higher catalog allowance. You can still use **My drivers**. App update checks use GitHub’s guest allowance. |
| A version is missing | Turn off **Show most recent only** and tap **Older releases**. Repeat to expand the search up to 96 releases per GitHub source. DroidDeck checks the six latest GitLab releases. **Hide GitHub prereleases** follows the creator's GitHub label. |
| Unsure which version changed something | Open **Details → Compare with another release** and tap **Compare** on the second one. Read the notes and filenames together. Tap **Clear** on the first release when done. |
| The emulator can't see the file | Check **My drivers** for **Downloaded**. A **Saved for later** entry still needs downloading. Open the creator subfolder and check the emulator accepts that archive type. |
| Storage is full, read-only or unavailable | Check that your card is connected. If it shows read errors, protect your files before trying more writes. Choose **Downloads** for a new copy on internal storage, or free space if the destination is full. Changing folders leaves your existing files where they are. |
| The screen goes black or the game crashes | Return to the emulator's settings before launching the game. Restore the previous driver or **System**. Check both per-game and global settings. |
| Automatic updates seem quiet | Check the folder, global switch, network restriction, notification permission, creator rule and size limit. Check **Settings → Downloads** for the last result. |
| GitHub approved the request but you're still a guest | Reopen Driver Driver and wait a few seconds. Use **View code** and **I've authorized**. If the request expired, retry with the newest code. |

### Report a problem

Tap **Help → Report a problem** or the bug icon in **Settings**. Describe what went wrong and tap **Review report**. Choose **Review on GitHub** for a public issue, **Draft email** to contact the studio directly, or **Copy report** to keep the text for later. You decide when to post or send. Device details are optional and off by default.

Trying [Eden Autopilot (beta)](docs/eden-preview.md#report-a-problem)? The bug icon is also at the top of each setup screen. **I had a problem** opens a short checklist. Choose **Not tested** to keep your last result or **Save issue for this driver** to record a problem on your device. Use **Report a problem** separately to tell us about a bug.

![Report a problem in Driver Driver 0.9.5 with optional device information turned off.](docs/screenshots/guide/report-problem.png)

On any version you can [open a GitHub issue](https://github.com/chosen-man/driver-driver/issues/new) or [email Chosen Man Studio](mailto:hello@chosenman.studio). Tell us what you tapped, what you expected and what happened. Please leave out sign-in codes, personal details, paths and library backups.

<a id="appearance"></a>
## Make Driver Driver your own

Open the gear at the top right and select **Appearance**. Changes show up immediately and stay selected after you close the app.

| Switch modes or replay the guide | Choose a language |
| --- | --- |
| ![Appearance settings with Language, Simple, Advanced and Replay Advanced walkthrough.](docs/screenshots/guide/mode-settings.png) | ![Choose a language by its own name, or follow Android’s language. Scroll to see all 11 choices.](docs/screenshots/guide/language.png) |

1. Under **Display**, choose **Auto** to follow Android, or choose **Light**, **Dark** or **Black**. Black keeps the background pure black and hides the wallpaper.
2. Scroll down to **Theme**. Tap an illustration to try it. Your choice works in both Simple and Advanced and keeps your display setting.
3. To customize **Classic**, tap a **Classic accent** circle. Picking a circle switches back to Classic. Choose **Auto** and **Lime** to restore the original look.
4. Tap **Done** to return.

![All eight theme choices with Boy with Sword selected on an Android handheld.](docs/screenshots/guide/themes.png)

<details>
<summary>See the console and retro themes on an Android handheld</summary>

| Switch It Up | PlayStaysOn |
| --- | --- |
| ![Red and cyan controls with a handheld badge.](docs/screenshots/guide/switch-it-up.png) | ![Blue panels and the four controller button shapes.](docs/screenshots/guide/play-stays-on.png) |
| **X in a Box** | **Boy with Sword** |
| ![Green power ring and dark panels.](docs/screenshots/guide/x-in-a-box.png) | ![Forest green with a gold border and sword emblem.](docs/screenshots/guide/boy-with-sword.png) |
| **Super Pipe Bros.** | **Blue Blur** |
| ![Pixel clouds and brick trim under the header.](docs/screenshots/guide/super-pipe-bros.png) | ![Cobalt checkerboard with gold rings.](docs/screenshots/guide/blue-blur.png) |
| **Game Brick** | **Classic** |
| ![Green LCD grid and berry buttons.](docs/screenshots/guide/game-brick.png) | ![Classic with Lime selected.](docs/screenshots/guide/home.png) |

</details>

In Advanced on smaller screens, **Drivers**, **My drivers** and **Games** sit along the bottom. When you have a keyboard open, finish typing or close it to see the tabs again.

| Light with Blue | Black with Violet |
| --- | --- |
| ![Light mode with Blue on an Android handheld.](docs/screenshots/guide/light.png) | ![Black mode with Violet on an Android handheld.](docs/screenshots/guide/black.png) |

## More controls

- **?** opens the quick guide and includes **Start walkthrough**. You’ll also find the optional Rambo Mode under **Settings → Appearance**.
- Share a GitHub release tag link or EmuReady report link to Driver Driver from Android's share menu to review it.
- Tap the **star** beside the coffee cup or **Star Driver Driver on GitHub** in the GitHub panel. GitHub opens the [project](https://github.com/chosen-man/driver-driver). Tap **Star** there if you’d like to support it. If you already see **Starred**, you’re all set. The app’s sign-in permissions stay the same.
- The **coffee cup** opens a thank-you note in both modes. You’ll also find it under **Settings → Appearance → Buy me a coffee**.

### Meet the developer

Tap the coffee cup, then **Josh** to see the business card right in the app, even offline. To connect, scan the code with a phone signed in to LinkedIn or tap **Copy profile link**. LinkedIn may ask you to sign in. You can also visit the [studio website](https://chosenman.studio).

| Thank-you note | Studio card |
| --- | --- |
| ![A note from Josh with the optional support actions below it.](docs/screenshots/guide/thank-you.png) | ![Josh’s business card with LinkedIn and the studio website.](docs/screenshots/guide/studio-card.png) |

If you’d like to support Driver Driver, tap **Star on GitHub** or **Leave a tip**. The latter opens a separate screen where you can open PayPal, copy the link or scan the PayPal code from your phone. Driver Driver generates both codes locally. PayPal handles the payment. Every feature is free.

![The separate Leave a tip screen with a note from Josh, PayPal link and QR code.](docs/screenshots/guide/tip.png)

## Project information

[Release history](https://github.com/chosen-man/driver-driver/releases) · [APK license](LICENSE) · [Security policy](SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md)

You can download and use the official APK for free. App stores and update services can also host the unchanged, signed APK and deliver free updates under the [APK license](LICENSE). Please link to the [official releases](https://github.com/chosen-man/driver-driver/releases) and the license in the listing. The source code and branding have separate restrictions.

<details>
<summary>Build from source and configure signing</summary>

### Build

Open the project in Android Studio with Android SDK Platform 37.0 installed, or run the following command.

`bash gradlew :app:assembleDebug`

For an isolated test app that can coexist with the production install, run `bash gradlew :app:assembleDebug -PDRIVER_DRIVER_PREVIEW=true`. This uses the package ID `com.ubercharged.driverdriver.preview` and the label Driver Driver Preview. Both builds include [Eden Autopilot (beta)](docs/eden-preview.md). The isolated build uses **Downloads → Driver Driver Preview** for new automatic folder choices and skips official app update checks. Keep test builds separate from official releases.

Forks can provide their own GitHub OAuth app with Device Flow enabled and can override the donation destination with these options.

`bash gradlew :app:assembleDebug -PDRIVER_DRIVER_GITHUB_CLIENT_ID='YOUR_PUBLIC_CLIENT_ID' -PDRIVER_DRIVER_DONATION_URL='YOUR_DONATION_URL'`

The checked-in GitHub OAuth client ID is public application configuration. No client secret belongs in this Android project. Forks can override the public client ID and donation destination with the Gradle properties above. Use an HTTPS checkout link without embedded credentials. The button, clipboard and tip QR code use the same link.

The package ID is `com.ubercharged.driverdriver` and the minimum supported Android version is Android 8 (API 26).

### Signed release builds

Official release builds are signed with the private Driver Driver release key. The key and passwords are never stored in this repository. Maintainers can provide them at build time through these environment variables.

- `DRIVER_DRIVER_KEYSTORE_FILE`
- `DRIVER_DRIVER_KEYSTORE_PASSWORD`
- `DRIVER_DRIVER_KEY_ALIAS`
- `DRIVER_DRIVER_KEY_PASSWORD`

Release builds use R8 and resource shrinking. Keep the matching `app/build/outputs/mapping/release/mapping.txt` privately for crash reports. Publish the signed APK as `Driver-Driver-vX.Y.Z.apk` on a full `vX.Y.Z` release marked latest. The app and [website](https://chosenman.studio/driver-driver/) both look for that file and tag together. The website updates the download link automatically.

With those variables set, run `bash gradlew :app:assembleRelease`. Without them, Gradle can still create an unsigned release build for local inspection, but it must not be distributed as an official Driver Driver release.

</details>

## Safety and scope

Driver Driver downloads release assets exactly as their creators published them. Android and emulator settings stay unchanged. Eden Autopilot (beta) can copy a checked ZIP into Eden’s driver folder when you choose it in Android’s file picker. You select the driver inside Eden. Before showing import steps, the app checks the archive against a saved checksum, looks for driver metadata and the named library, and checks the minimum Android version. These checks cannot guarantee that a file is trustworthy or will work. Compatibility depends on the device GPU, Android version, emulator, game, and individual driver release. Keep a known-good driver and change one variable at a time.

Driver Driver is not affiliated with GitHub, EmuReady, emulator projects, hardware manufacturers, or the listed driver creators. Users are responsible for reviewing each repository and complying with its terms.

## Artwork

The console and retro themes use original illustrations drawn in the app. The optional Rambo Mode uses AI-generated jungle artwork. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for its source and licensing details.

## Studio

If Driver Driver helped you get a game running, [give it a star on GitHub](https://github.com/chosen-man/driver-driver) to help other Android players find it.

Built by [Chosen Man Studio](https://chosenman.studio). Support development through [Buy me a coffee](https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ).
