# Eden Autopilot (beta)

**Driver Driver 0.9.5 · Optional beta · Android 11 or later · Eden 0.2.1 (standard Android build)**

[Install Driver Driver](../README.md#first-download) · [Set up one game](#set-up-one-game) · [Report a problem](#report-a-problem) · [Troubleshooting](#if-something-goes-wrong)

**Thanks for trying Autopilot.** It’s still in beta. If you hit a bug, even a couple of lines about what happened and what you expected would help me improve it. You can [report a problem](#report-a-problem) right where it happened.

Autopilot remembers which driver worked for a game on this device. With your permission, it can check a downloaded ZIP and copy it into Eden’s driver library. **Choose the driver once in that game’s settings in Eden.** Eden saves the choice for later launches. A successful copy or a saved setting cannot confirm which driver the game loaded.

![Eden Autopilot (beta) offers Try Autopilot, Not now and Report a problem.](screenshots/guide/autopilot.png)

## Before you start

- [Install or update Driver Driver](../README.md#first-download). The beta is part of the regular APK. You don’t need a separate app.
- The folder and settings checks support **Eden 0.2.1, standard Android build** on Android 11 or newer. Open Eden once and finish its setup. On Android 8 through 10 you can still use the regular install guide and Eden report filter. The Autopilot button appears on Android 11 and newer. If you install Eden while Autopilot is open, tap **Check again**. Other Eden releases and forks can use the regular guide.
- Choose **Advanced → Games**. If you started in Simple, use **Settings → Appearance → App mode**. You can switch back when you’re done.
- Keep your current working driver. Close the game before changing anything. Choose a [download folder](../README.md#choose-storage) you can find again. With **Downloads**, look under **Driver Driver** and the creator’s name.

## Find a candidate

1. In **Games**, search for the title. Check the platform and edition, then tap **Eden only** on the matching Switch result.
2. Compare **Same chip only** with **Same GPU only**. Counts cover the reports loaded so far. Tap **Load more reports** for another page. On Android 12 and newer the [chip filter](eden-chip-matching.md) appears when DD recognizes both the chip and the detected GPU. If the list is empty, tap **Show all reports**.
3. Open **Eden version** or **Game version** to match an exact version. The number next to each version counts the loaded reports that fit your other filters. **All versions** clears just that menu. Reports with no usable version still appear when that menu is unfiltered. A label such as `3.0.5 + DLC` stays separate from `3.0.5`. If a report’s details contain conflicting versions, DD leaves it out of exact version matches.
4. Compare performance and notes. These versions are entered by players. Two devices can share an Adreno 740 and have different chips. DD hides the download shortcut when a driver conflicts with the reported GPU or yours. Use **Original report on EmuReady** to review the source.
5. To try a custom driver, use **Drivers** to download a standalone emulator ZIP. Check the creator, GPU and Android requirements. A public report is a lead. It never authorizes an automatic download or changes your settings.

When we searched for *Mario Kart 8 Deluxe*, 140 Eden reports were available. Choosing Eden 0.2.1 and game version 3.0.4 narrowed them down to two. Check the hardware in each report before trying the same setup.

| Find the right edition | Compare the same versions |
| --- | --- |
| ![A Switch search result with Eden only.](screenshots/guide/search.png) | ![Two reports match the selected versions.](screenshots/guide/eden-filters.png) |

## Set up one game

The pictures use a sample game and a virtual GPU to show the controls. Use your own game’s details. The driver shown is an example.

### Enter the game and choose a driver

1. Open **Games → Eden Autopilot (beta)**. On the first visit, tap **Try Autopilot** to continue or **Not now** to return to Games. Choosing **Not now** leaves the invitation available next time. Tap **Set up a game**.
2. Let Eden finish scanning. Long-press your game and check the enabled update in **Add-ons**. Go back to **Info → Copy details**. Return and tap **Paste Eden details**. You can also enter the game name, 16-digit hexadecimal Program ID and game version manually. Check the version each time you reopen a test.
3. Tap **Continue**. Choose **System driver** or a ZIP you downloaded in Driver Driver. An eligible previous success appears first for review. If you chose System, skip the copy.

| Check the game and version | Choose System or a ZIP | Review the match |
| --- | --- | --- |
| ![Enter a title, Program ID and game version.](screenshots/guide/eden-entry.png) | ![System and a downloaded ZIP are available.](screenshots/guide/eden-pick.png) | ![The review explains that the GPU cannot be confirmed and the ZIP needs manual review.](screenshots/guide/eden-review.png) |

### Copy a ZIP and set the driver in Eden

4. For a ZIP, tap **Copy or verify in Eden**. In the Android folder picker, open the side menu, choose **Eden → gpu_drivers → Use this folder**, then allow access. The separate `gpu` folder is the wrong one. You can also tap **Eden** in the path at the top if the picker opens in another Eden folder.
5. For a ZIP, wait for **Copy verified in Eden** or **Same ZIP already in Eden**. For either choice, open Eden, long-press this game and select the driver in its **GPU driver manager**. Leave global settings alone. If Eden clears the game’s shaders, the first run may stutter while they rebuild.

| Pick the right folder | Check its name | Allow folder access |
| --- | --- | --- |
| ![Choose gpu_drivers inside Eden.](screenshots/guide/eden-root.png) | ![The Android picker shows gpu_drivers and Use this folder.](screenshots/guide/eden-folder.png) | ![Android asks for access to gpu_drivers.](screenshots/guide/eden-permission.png) |

### Check the setting and test the game

6. To check the saved choice, return and tap **Check Eden’s selection**. If Android opens the last folder you used, tap **Eden** in the path at the top or choose it from the side menu. Open **config → custom** and choose the exact `<Program ID>.ini` shown in DD. Skip backups with extra text after `.ini`. This reads one file. If there’s no file, open that game’s settings in Eden first. An inherited choice means the game uses the global setting.
7. Start the game from the library. If Eden shows **Launch config**, choose **Custom**. **Global** skips the per-game choice for that launch, even when the file you checked still shows the driver you picked.
8. Try the same part of the game before deciding. Reaching a title screen only checks startup. Return and tap **It worked** or **I had a problem**. If you’re unsure which driver ran, choose **Not tested** to keep your last result. For a ZIP, DD checks the original and Eden’s copy when you return and again when you save. If either changed, go back and review the driver before trying again. If you picked the wrong game or need to change its version, use the back arrow to go back a step.

| Check the ZIP | Check the saved setting | Troubleshoot a launch |
| --- | --- | --- |
| ![DD recognizes a matching ZIP in Eden.](screenshots/guide/eden-verified.png) | ![The example setting matches. DD asks you to play before saving a result.](screenshots/guide/eden-settings.png) | ![Troubleshooting offers Not tested and a separate option to save an issue.](screenshots/guide/eden-issue.png) |

## Report a problem

**I had a problem** opens a short troubleshooting guide. Check the game storage, restart Eden, then try the same game with the system driver. Choose **Not tested** if you cannot tell which driver ran. Only **Save issue for this driver** records a problem. If a different driver worked on the same setup, **Your last working driver** offers it for review. You still choose it in Eden.

To let the developer know, use **Report a problem**. You can do this without saving a test or changing your previous result.

1. Tap the bug icon in Autopilot or **Report a problem** under the message you saw. The same form is in **Help** and **Settings** in both modes.
2. Describe what went wrong. Steps are optional. For example, “I picked a ZIP and came back to an empty list. I expected to see the driver I picked.” Leave out private details, codes, paths and game files.
3. Check the version and screen name shown at the top. **Include device details** starts off. Turn it on if the Android version, GPU or chip shown would help. DD leaves your test history, game details, files, logs and account information out of the draft.
4. Tap **Review report**. Use the back arrow to edit. Closing a nonempty draft asks before discarding it.
5. **Review on GitHub** opens a public issue draft in your browser. GitHub may ask you to sign in. **Draft email** opens a message to [hello@chosenman.studio](mailto:hello@chosenman.studio). You decide whether to submit or send. **Copy report** also works offline.

<img src="screenshots/guide/eden-report.png" alt="The beta feedback form includes the current step and leaves device details off by default." width="320">

For a very long report, DD offers to copy the text and open a draft with the title filled in. Paste the text into the description. If the app can’t open a browser or email client, you can still copy your report and paste it into [GitHub Issues](https://github.com/chosen-man/driver-driver/issues/new) later. Review everything before posting publicly.

## If something goes wrong

| What you see | What to do |
| --- | --- |
| A report or a page does not load | Tap **Show driver & settings** or **Load more reports** again where the error appears. Already loaded reports and your filters stay in place. |
| No matching files | Use the original Driver Driver download from a built-in creator. Only supported ZIPs with a published checksum can be checked. A restored note or a manually linked file cannot verify the release. |
| Different file with the same name | DD leaves the existing file in place and blocks both results. Check the source and keep the working file. Use **Try another driver** to pick a different ZIP or System. |
| A 16 KB warning | Look for a compatible release from the creator or keep System. |
| The selection does not match | Recheck the game, version and per-game driver in Eden. Run **Check Eden’s selection** again. Both results stay unavailable for this game in the setup until the saved setting agrees. You can still troubleshoot or leave without saving. |
| The setting matches but the wrong driver runs | Exit emulation. Open the game again and use **Custom** if Eden offers a choice. A saved setting only shows your preference. |
| A game stalls after switching titles | Exit emulation, close Eden completely, then reopen it and try the same game first. If you file a report, include the launch order and whether restarting helped. |
| Eden also fails while scanning or reading a game | Check the game file and storage before changing drivers. If you see a read error, protect your existing files and try a known-good copy on reliable storage. |
| Crashes, glitches or worse performance | Close the game and restore the previous working driver in that game’s settings. Try System if you have no known working choice. Record a confirmed problem to prevent reuse. |
| You want to remove a test | Tap the bin beside its entry in **Recently tested** and confirm. This clears the latest test and the previous working choice for that game. It leaves Eden and your downloaded ZIPs alone. |

## What Autopilot checks

Driver Driver checks the installed Eden package, signing certificate, build and Android document provider. It accepts the specific driver folder through Android’s picker, verifies the published SHA-256 and package structure, checks the Arm64 libraries against the device page size, then reads the copy back. An existing file must have the same name and contents. A restored setting that points to another Android user’s folder cannot confirm the driver. When you come back to the open guide, DD checks the download and any previously verified Eden copy again. A same-size replacement with the same name still fails the checksum check. If the folder permission expired, choose **Copy or verify in Eden** again. DD never writes per-game or global configuration and never requests access to all files.

DD checks each supported library in a driver ZIP, including the companion libraries in Qualcomm v840 and v863.1. Keep the ZIP intact. A second driver, unknown support library or incompatible library stops the handoff. A match in the catalog alone does not guarantee a compatible ZIP.

A remembered custom choice needs the same Program ID, game version, chip, detected GPU, Android build, page size, Eden installation and original download. The latest test and at most one previous working alternative are kept for each game. An issue rules that choice out. If two releases have identical ZIP contents, a different filename or release tag cannot bring a failed driver back as your suggested fallback. A new download, missing file or changed setup needs a fresh review. Automatic custom suggestions require Android 12 or newer and a confirmed device match. You can still review a ZIP manually when the hardware match is uncertain. DroidDeck and other manual-only sources always require review.

Only a deliberate **Paste Eden details** reads the clipboard. Profiles keep game identity, setup, choice, time and result on the device. They exclude the game path and developer line. They stay out of library exports. The separate community search sends the search term and chosen report or catalog identifiers to [EmuReady](https://www.emuready.com). Hardware comparisons happen on the device.

## Checking a driver switch

In an earlier field test on a Retroid Pocket 6 with an Adreno 740, Eden loaded two different drivers in the order A → B → A. Choosing **Global** in a separate check loaded the global driver even though the per-game file still showed the custom driver. Some launches stalled or crashed after the expected renderer loaded. This was a startup test on one device. Gameplay and other devices still need testing.

In 0.9.5 we checked a Qualcomm v840 download against the published checksum, verified the copy in Eden and read a sample per-game setting on an Android virtual device. The per-game and global settings stayed unchanged. This checks the file handoff. It leaves gameplay unverified.

To repeat the check, pick two games with different per-game drivers. Run each first after closing Eden completely, then try A → B → A in one session. Exit emulation between games. In Eden’s log, find the latest **Loading** line for the right game and look at the **Report: Driver** and **Report: Vulkan** lines that follow it. The device information at startup and the ZIP label can differ from the active renderer. If there’s no new renderer entry, leave that launch unconfirmed.

Keep game files, keys, personal folder paths and full logs out of bug reports.
