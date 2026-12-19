# Driver Driver

Find and download Turnip and Qualcomm Adreno GPU drivers for Android emulators. Follow your favourite creators on GitHub and remember which build worked for each game.

**[Download the latest APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [First download](#first-download) · [Use it in an emulator](#use-it) · [Change the theme](#appearance) · [Fix a problem](#trouble) · [All releases](https://github.com/chosen-man/driver-driver/releases)

![Driver Driver on a Retroid Pocket 6. The Drivers tab shows the detected Adreno 740, creator controls and a saved driver.](docs/screenshots/guide/home.png)

## Do I need a driver?

**If your game already looks right and runs well, keep using the default.** You can use Driver Driver later if you run into a problem.

An **emulator** is the app that runs your game. The **GPU** is the part of your handheld that draws the picture. A **graphics driver** translates drawing instructions into work the GPU understands. Android already has one, usually called **System** or **Default** in your emulator.

Some emulators let you try another driver for a game. That can help with missing textures, flickering, crashes or slowdowns. It can also make things worse. **Turnip** is a Vulkan graphics driver (Vulkan is a way for games and emulators to communicate with graphics hardware) for supported Qualcomm Adreno GPUs. If you see **Mali** on your device, skip the Adreno Turnip packages in this guide.

Driver Driver finds and downloads files. **You choose which driver to use inside your emulator.** This leaves Android’s system driver alone. You don't need root or a GitHub account.

**Already set up?** [Find a game](#games) · [Add a creator](#add) · [App updates](#app-updates) · [Automatic driver downloads](#updates) · [GitHub sign-in](#login) · [Files and backups](#files)

## Your first game

These examples use **Driver Driver 0.9.2** on a Retroid Pocket 6 and an Android phone emulator. Open a screenshot for a closer look. On a wider screen, look for the folder and creator controls in the side panel. The **?** at the top opens the in-app guide.

<a id="first-download"></a>
### 1. Install Driver Driver

1. On your Android device, open the [latest release](https://github.com/chosen-man/driver-driver/releases/latest). You'll need Android 8.0 or newer.
2. Under **Assets**, tap the file ending in **.apk**. For 0.9.2 that's `Driver-Driver-v0.9.2.apk`. The `.sha256` file is for checking the download. The source code ZIP is for developers.
3. Open the APK from your downloads. If Android asks for permission to install from your browser or file manager, allow it for this install. You can turn that permission off again afterwards.
4. Tap **Install** or **Update**, then **Open**. If you're updating, install over the previous GitHub version to keep your notes.

**Already use Obtainium?** [Add Driver Driver to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.ubercharged.driverdriver%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fchosen-man%2Fdriver-driver%22%2C%22author%22%3A%22chosen-man%22%2C%22name%22%3A%22Driver%20Driver%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%7D%22%2C%22overrideSource%22%3A%22GitHub%22%7D) on your Android device to track new app releases. If the link stays in your browser, open **Add app** in Obtainium and paste `https://github.com/chosen-man/driver-driver`. Driver Driver handles the individual driver downloads.

**The APK installs Driver Driver.** The ZIP or ADPKG you download next is the driver file your emulator will open.

### 2. Pick a folder you'll remember

1. In **Drivers**, tap **Filters & folder**. On small screens it can say **Filters**. On tablets these controls sit beside the driver list.
2. Tap **Choose a folder** or the current folder name under **Download folder**. On your first visit you can also tap **Choose a folder** directly on the driver list.
3. In Android's folder picker, open **Documents**, create a folder called **Drivers**, and open it. Choose **Use this folder** and confirm access. If Android won't let you select a location, try a new subfolder inside Documents.
4. Check that **Drivers** now appears as the folder name. The example device below uses a folder called **DriverDriver-Preview**. Choose any name you like.

![Folder and filter controls. The selected folder is at the top, followed by automatic updates, prereleases and device recommendations.](docs/screenshots/guide/folder.png)

For your first test, leave **Automatic updates** off, **Hide GitHub prereleases** and **Recommended for your device** on, and **Show most recent only** off. That keeps older releases available if you need to go back. Tap **Done** if you opened the filters.

### 3. Choose a creator

A **creator** publishes drivers on GitHub. A **repository** is their project page. A **release** is a version they published, sometimes with several files for different devices or emulators.

1. Tap **Creators** near the search bar. The number shows how many sources you've enabled. On tablets, scroll down the side panel to reach **Creators**.
2. Start with **Recommended**. Tap a creator to turn it on or off. A tick means it's enabled. **All creators** shows the full list, including your own additions. Switching views doesn't change what you follow.
3. Tap **Creators** again to close the list on a phone or handheld. Use the circular arrow to refresh.

![Creator list with Recommended selected. A tick beside KIMCHI shows it's enabled. Each row includes the GitHub project name.](docs/screenshots/guide/creators.png)

**Which one should I try?** Start with a driver someone has tested with your game, GPU and emulator. [Look up a game](#games) if you're unsure. A GPU match narrows the options. It can't tell you which file will work best.

- **Retroid Pocket 6** — Look for **Adreno 740**. A file marked **7xx** targets a family of GPUs. Check the notes for any exclusions or a more specific model.
- **Retroid Pocket Duo** — Look for **Adreno 722**. Fresh setups select [Turnip Duo](https://github.com/sherft2607/turnip-adreno722-duo), [Vauzi](https://github.com/Vauzi-17/710) and [faux123](https://github.com/faux123/turnip-faux123-driver). If you upgraded, you can enable them yourself. [Banner](https://github.com/The412Banner/Banners-Turnip) has experimental 722 builds and [ARMSX2](https://github.com/bmdhacks/armsx2-turnip) targets that emulator. Both are in **All creators**.
- **Other devices** — Check the GPU shown in the app. If detection is wrong and you know your Adreno family, use **Settings → Downloads → Device matching**. A manual selection changes the family used for recommendations and automatic downloads. It can't confirm a specific model.

![Downloads on the Retroid Pocket 6. Device matching is set to Automatic and detects the Adreno 740.](docs/screenshots/guide/downloads.png)

#### Read the GPU label

Tap **GPU match** in **Drivers** to narrow the list. This filter only changes what you see. Tap **Why?** beside a file to check how the app chose its label.

| Label | How to use it |
| --- | --- |
| **Exact GPU** | The filename, release or a device-specific creator identifies your model. A game can still behave differently. |
| **Family** | A file marked A7xx covers a group that includes the Adreno 740. Check the creator's exclusions. |
| **Unified** | The creator uses one package for several models. Check that your model is included. |
| **Experimental** | Read the notes for test builds, firmware or emulator requirements. |
| **Unclear** | There's too little information to confirm support. Try another file if you're unsure. |

**Recommended for your device** hides known mismatches. Experimental and unclear files remain available for manual review. Neither is downloaded automatically. If **Exact GPU** returns nothing, clear the GPU filter and look for a compatible family or unified build.

![The RP6 shows seven unified files. One release also has a Gen8 build, but only its unified archive appears here.](docs/screenshots/guide/gpu-match.png)

![Why shows the GPU detected on this device and the filename clue for a unified build.](docs/screenshots/guide/gpu-why.png)

### 4. Download one archive

1. Find a release in **Drivers**. Use **Search drivers** to narrow the list by creator, version or filename.
2. Tap **Notes & source**. Check the creator's instructions and the exact file for your GPU and emulator. If the app says **GPU support unclear**, check the notes before proceeding. Skip files you can't identify.
3. Tap **Download** next to the file you want. To save it in **My drivers** for later, tap the bookmark icon. A filled bookmark means it’s in your library. **Again** requests a fresh copy.
4. Wait for the saved message and check mark. Keep the archive as downloaded, including the full filename. **Don't unzip or rename it.**

![A Mr Purple release with Notes and source, Compare, a bookmark icon and the green Download button.](docs/screenshots/guide/driver.png)

Here's how to read the result. The creator is **Mr Purple**, the GitHub owner is **MrPurple666**, and the file ends in **.adpkg.zip**. The file in this example has unclear GPU support. Check compatibility with your own device before trying it.

<img src="docs/screenshots/guide/saved.png" width="340" alt="The saved message shows MrPurple666 and the downloaded archive. A check mark appears next to the file size.">

If you chose **Documents → Drivers**, look for this path in the file picker.

`Documents/Drivers/MrPurple666/turnip_mrpurple_T31v2-toasted.adpkg.zip`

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

![My drivers shows a pin icon, Log test, Open, Share archive, Download again, Delete file and Forget on the archive card.](docs/screenshots/guide/library.png)

Tap **Log test**, enter the game title and emulator version, choose **Known good** or **Has issues**, then scroll down to add notes and tap **Save**. For example, “The black road textures are gone, but the menu still flickers.” Use the same game title and emulator spelling each time to keep results together.

![Game notes dialog with fields for the game and emulator version. Scroll inside the dialog for the verdict and notes.](docs/screenshots/guide/notes.png)

**Known good only** uses the latest completed test for each game, emulator and GPU. A failed retest replaces the earlier success for that combination. Both tests stay in your notes. **Share setup** previews the game, emulator, GPU, driver and verdict without your private notes. **Share archive** sends the actual file to an app you choose.

<a id="games"></a>
## Find a driver by game

1. Open **Games**. Type part of a title or tap one of your five most recently tested games to fill in the search box. Tap **Find games** or use the keyboard search key. Check the platform before choosing **View reports**. If your game doesn't appear, try a shorter title.
2. Select **Same GPU only** to narrow the community reports. Compare the device and emulator too. Tap **Load more reports** to check another page. The filter applies to the pages you've loaded.
3. On a report, tap **Load driver & settings**. Check what the player actually used. **Save report for this game** bookmarks the report even if the file isn't available.
4. If Driver Driver finds a unique matching filename, review the source, then tap **Download** or **Save for this game**. If there's no match, try **Drivers → Older releases** and check that creator is enabled. On a phone, tap the clock with a backwards arrow beside **GPU match** or scroll to the bottom of the list. Return to the report or open the original on EmuReady.

| Find the right game | Compare similar hardware |
| --- | --- |
| ![Mario Kart 8 Deluxe in the game search results with View reports.](docs/screenshots/guide/search.png) | ![Same GPU only selected for Adreno 740. Nine matches appear in the first 50 loaded reports.](docs/screenshots/guide/reports.png) |

When your own test history matches the game title and detected GPU, **Your last working driver** shows a successful archive for each emulator. A later failed test rules that archive out for that combination. Share or download the older file and [select it in the emulator](#use-it).

Reports come from [EmuReady](https://www.emuready.com). Searching sends your query and opening reports sends the selected IDs. Your test notes, driver library and GitHub token stay out of those requests. No EmuReady account is needed. [Privacy policy](https://www.emuready.com/privacy) · [Public API](https://www.emuready.com/docs/api/reference)

<a id="add"></a>
## Add a creator or suggest one

The list is handpicked. It doesn't automatically find every GitHub project.

1. Open a creator's public GitHub repository. Check **Releases** for downloadable driver ZIP or ADPKG files. GitHub's automatic source code downloads aren't driver packages.
2. In **Drivers**, tap **+** next to **Creators** or **Add own** on a wider layout. Tap **Continue** on the first-use guide.
3. Paste the project address or just `owner/repository`. For example, the project part of `https://github.com/Vauzi-17/710` is `Vauzi-17/710`. This example is already built in, so you can simply enable it in **All creators**.
4. Tap **Add source**. Custom sources start in notification mode. To propose a source for everyone, tap **Creators → Suggest a creator** and review the public GitHub issue before submitting it.

![Add a GitHub creator dialog showing the owner/repository field and Add source button.](docs/screenshots/guide/add.png)

<a id="app-updates"></a>
## Update Driver Driver itself

**Coming from 0.9.1 or earlier?** [Install the latest APK](#first-download) once to get app alerts. The older versions only check for driver releases.

1. Tap the **gear** and choose **App updates**. Here you can see your installed version, the last successful check and **Check now**.
2. Leave **Automatic app checks** on for a banner when a new stable APK is ready. Driver Driver checks GitHub on opening if it hasn't checked recently and schedules a background check about every 12 hours. Android decides the timing. You can turn this off and use **Check now** at any time.
3. To hear about updates while the app is closed, tap **Enable Android alerts** and allow notifications. If you previously blocked alerts, enable **Driver Driver app updates** in Android's notification settings. You'll still see the banner with Android notifications off.
4. Tap the banner, the notification or the new version in Settings. Review the release on GitHub, download the **.apk** under **Assets**, open it and choose **Update**. Keep your existing installation so your notes and creator choices carry over.

![App updates on the RP6 showing the installed version, Check now, Android alerts, the last successful check and the automatic checks switch.](docs/screenshots/guide/app-updates.png)

Closing the banner hides it for that version. The release stays available in Settings. If a check fails, the last successful check time stays visible. App checks use the public Driver Driver release page and work without GitHub sign-in, a driver folder or automatic driver downloads.

<a id="updates"></a>
## Set up automatic downloads

If you only want to check for drivers when you open the app, use the refresh arrow instead.

1. Choose a folder and enable the creators you follow. In **Drivers → Filters & folder**, turn on **Automatic updates**. This schedules a check roughly every 12 hours. Android decides the exact timing.
2. Tap **Settings → Downloads**. Leave **Unmetered network only** on to avoid using metered data. The last background check appears below the switch.
3. Select **Creators** in Settings. Tap **Allow release notifications** and accept Android's prompt if you'd like alerts.
4. Choose a rule for each enabled creator. Tap **Size limit** to cycle through 25, 50 or 100 MiB and no limit. Tap **Done** when finished.

![Settings showing the alert permission, size limit and update choices for KIMCHI.](docs/screenshots/guide/updates.png)

| Rule | What happens |
| --- | --- |
| **Notify** | Get an alert about a new release and choose the file yourself. A good starting point. |
| **Download** | Save a new archive automatically when there's one eligible choice within your limit. |
| **Balanced** or **Performance** | Look for the creator's `-b_` or `-p_` filename marker. Many creators don't use these markers. |
| **Off** | Skip background checks for this creator. You can still browse manually. |

If there are several possible files, no eligible automatic match or a file over the size limit, look for a notification and review the release manually. Automatic downloads save files only. Your emulator keeps using the driver you selected.

<a id="login"></a>
## Sign in to GitHub (optional)

If you refresh often or see a request limit message, signing in raises the usual GitHub API allowance from 60 to 5,000 requests per hour. This counts requests for release information. A single refresh can use several requests.

1. Open **Drivers → Filters & folder**. Scroll past the filters to **GitHub guest** and tap **Sign in**.
2. Tap **Copy code & open GitHub**. Sign in on GitHub, paste the code for the request you just started, and review the authorization for Driver Driver.
3. Return to Driver Driver. It checks automatically. Tap **I've authorized** if you're still waiting. **Hide** leaves the check running. **View code** brings the window back.
4. Look for your account name and **Sign out** where **GitHub guest** used to be. If the request expires, tap **Retry** for a new code.

<img src="docs/screenshots/guide/github.png" width="340" alt="Phone in Light mode. GitHub guest appears below the filters with Sign in on the right.">

Keep your code private. Driver Driver uses GitHub's device flow without requesting repository scopes. Credentials are encrypted using Android Keystore. Use **Cancel sign-in** to abandon a pending request or **Sign out** to remove the saved session from the app.

<a id="files"></a>
## Manage files and back up your notes

**My drivers** checks that linked files are still accessible and the right size when you return to the app. Tap **Show problems only** to see what needs attention.

1. **Moved a file?** Tap **Relink** and pick the original archive, even if you renamed it. The app compares the contents against the saved checksum. A match reconnects the file read-only. To delete a relinked file, use Android's Files app.
2. **Lost a file or changed its contents?** Tap **Download a new copy**. If the original upload is still available, the app saves it in the creator's folder. It leaves existing files alone. If an older download lacks a checksum, use this option to get a verifiable copy.
3. **The creator changed the file at the same link?** Tap **Download as separate driver**. Your old entry keeps its tests and pin. Log a new test for the new file before relying on it. If you already saved the new version, look for **New file saved separately**.

For a full check or a backup, open **My drivers → Storage & backup**. Before moving devices or uninstalling the app, export your library and copy any driver files you want to keep.

![Storage and backup tools showing Storage, Check all files, Export library and Import / merge.](docs/screenshots/guide/backup.png)

| Task | Steps |
| --- | --- |
| Check downloads | Tap **Check all files**. **Verified** means the checksum matches. The app uses GitHub's checksum when available, or a fingerprint saved during download. **Size only** means an older entry has neither. Use **Show problems only** if any files need attention. |
| Find a missing file | Tap **Storage** to see linked files, then **Check file**. If access changed, select the folder again. Use **Relink** or **Download a new copy** to recover the archive. |
| Back up notes | Tap **Export library** and save the JSON file somewhere safe. It contains game notes and GitHub links. Keep it private and copy the archive folder separately. The app checks the restore limits of 10,000 drivers and four million characters before asking where to save. |
| Restore notes | Tap **Import / merge**, select the JSON file, review the counts and tap **Merge**. Existing notes win for the same archive. Different uploads at a reused URL stay separate. Relink matching files or download them again. |
| Share a file | Tap **Share archive** to choose a receiving app. **Open** works if an installed app handles the file. You can always browse to the file inside your emulator. |

### Delete file or Forget?

- **Delete file** permanently removes the linked archive. The library entry and game history stay. If you also want to remove the record, delete the file first.
- **Forget** removes the library entry and its notes. The archive stays in your folder. Use **Undo** if you forgot a record by mistake. Undo can't restore a deleted file.

Both actions ask for confirmation. Tap the filled pin to unpin a protected archive first. If the app can't confirm the file belongs to the selected folder, check its location before trying again.

![Delete confirmation showing the creator and filename and explaining that game history is kept.](docs/screenshots/guide/delete.png)

<a id="trouble"></a>
## Troubleshooting

| What you see | What to try |
| --- | --- |
| No drivers listed | Enable a creator, clear the search and tap refresh. Check your connection and any error beside the source. |
| A creator failed to refresh | Tap **Details** for the reason. **Retry failed** checks just the affected creators. Saved results may be older than GitHub. |
| A version is missing | Turn off **Show most recent only** and tap **Older releases**. Repeat to expand the search up to 96 releases per source. **Hide GitHub prereleases** follows the creator's GitHub label. |
| Unsure which version changed something | Tap **Compare** on one release and **Compare now** on another. Read the notes and filenames together. Tap **Clear** on the first release when done. |
| The emulator can't see the file | Check **My drivers** for **File linked**. A **Saved for later** entry still needs downloading. Open the creator subfolder and check the emulator accepts that archive type. |
| The screen goes black or the game crashes | Return to the emulator's settings before launching the game. Restore the previous driver or **System**. Check both per-game and global settings. |
| Automatic updates seem quiet | Check the folder, global switch, network restriction, notification permission, creator rule and size limit. Check **Settings → Downloads** for the last result. |
| GitHub approved the request but you're still a guest | Reopen Driver Driver and wait a few seconds. Use **View code** and **I've authorized**. If the request expired, retry with the newest code. |

Still stuck? [Open an issue](https://github.com/chosen-man/driver-driver/issues/new) with your device, GPU, Android version, emulator, driver filename and what happened. Leave out sign-in codes, personal details and library backups.

<a id="appearance"></a>
## Make Driver Driver your own

Open the gear at the top right and select **Appearance**. Changes show up immediately and stay selected after you close the app.

1. **Auto** follows your Android light or dark setting. **Light** uses light backgrounds. **Dark** uses charcoal. **Black** gives you a pure black background with slightly lighter cards.
2. Tap a circle to try **Lime**, **Cyan**, **Blue**, **Violet**, **Coral** or **Amber**. The preview tiles update as you choose. A check mark and the color name show the active choice.
3. Tap **Done** to return. To get back to the original look, choose **Auto** and **Lime**.

On smaller screens, **Drivers**, **My drivers** and **Games** sit along the bottom. When you have a keyboard open, finish typing or close it to see the tabs again.

| Light with Blue | Black with Violet |
| --- | --- |
| <img src="docs/screenshots/guide/light.png" width="310" alt="Drivers in Light mode on a phone with Blue selected."> | <img src="docs/screenshots/guide/black.png" width="310" alt="Drivers in Black mode on a phone with Violet selected."> |

## More controls

- **?** opens the quick guide. You’ll also find the optional Rambo Mode under **Settings → Appearance**.
- Share a GitHub release tag link or EmuReady report link to Driver Driver from Android's share menu to review it.
- In builds after 0.9.2, tap the **star** beside the coffee cup or **Star Driver Driver on GitHub** in the GitHub panel. GitHub opens the [project](https://github.com/chosen-man/driver-driver). Tap **Star** there if you’d like to support it. If you already see **Starred**, you’re all set. The app’s sign-in permissions stay the same.
- The coffee cup opens [Buy me a coffee](https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ). Donations are optional.

## Project information

[Release history](https://github.com/chosen-man/driver-driver/releases) · [APK license](LICENSE) · [Security policy](SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md)

You can download and use the official APK for free. App stores and update services can also host the unchanged, signed APK and deliver free updates under the [APK license](LICENSE). Please link to the [official releases](https://github.com/chosen-man/driver-driver/releases) and the license in the listing. The source code and branding have separate restrictions.

<details>
<summary>Build from source and configure signing</summary>

### Build

Open the project in Android Studio with Android SDK 36 installed, or run the following command.

`bash gradlew :app:assembleDebug`

For an isolated test app that can coexist with the production install, run `bash gradlew :app:assembleDebug -PDRIVER_DRIVER_PREVIEW=true`. This uses the package ID `com.ubercharged.driverdriver.preview` and the label Driver Driver Preview. Do not publish that debug build as a production release.

Forks can provide their own GitHub OAuth app with Device Flow enabled and can override the donation destination with these options.

`bash gradlew :app:assembleDebug -PDRIVER_DRIVER_GITHUB_CLIENT_ID='YOUR_PUBLIC_CLIENT_ID' -PDRIVER_DRIVER_DONATION_URL='YOUR_DONATION_URL'`

The checked-in GitHub OAuth client ID is public application configuration. No client secret belongs in this Android project. Forks can override the public client ID and donation destination with the Gradle properties above.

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

Driver Driver downloads release assets exactly as their creators published them. It does not flash system drivers, modify another app's files, unpack archives, or install a driver into an emulator. Compatibility depends on the device GPU, Android version, emulator, game, and individual driver release. Keep a known-good driver and change one variable at a time.

Driver Driver is not affiliated with GitHub, EmuReady, emulator projects, hardware manufacturers, or the listed driver creators. Users are responsible for reviewing each repository and complying with its terms.

## Artwork

The optional theme uses AI-generated jungle artwork. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for its source and licensing details.

## Studio

If Driver Driver helped you get a game running, [give it a star on GitHub](https://github.com/chosen-man/driver-driver) to help other handheld owners find it.

Built by [Chosen Man Studio](https://chosenman.studio). Support development through [Buy me a coffee](https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ).
