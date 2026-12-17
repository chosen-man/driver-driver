# Driver Driver

Driver Driver is a handheld-first Android app for discovering and downloading emulator graphics-driver packages from public GitHub releases. It was designed around Android gaming handhelds such as the Retroid Pocket family, but it works on Android 8.0 and newer.

[Download the latest APK](https://github.com/chosen-man/driver-driver/releases/latest)

## 0.9.1 release candidate

- **Creators** separates the device shortlist from **All creators**. This is a curated catalog. Changing views keeps your existing selections. Use **Suggest a creator** to review a public GitHub issue before sending it, or use **+** to follow a repository locally.
- A fresh Pocket Duo setup on Adreno 722 selects [Turnip Duo](https://github.com/sherft2607/turnip-adreno722-duo), [Vauzi](https://github.com/Vauzi-17/710) and [faux123](https://github.com/faux123/turnip-faux123-driver). Upgraders can enable these in Creators. [Banner](https://github.com/The412Banner/Banners-Turnip) has experimental 722 packages and [ARMSX2](https://github.com/bmdhacks/armsx2-turnip) targets that emulator. These five additions start in notification mode. Review experimental and emulator-specific builds manually.
- In **My drivers**, **Delete file** removes a linked archive while retaining your history. **Forget** removes the library record and keeps the archive. Pinned files must be unpinned first. If no published checksum exists, review the folder, name and size carefully.
- GitHub sign-in can continue after you hide the dialog or switch apps. Reopen it with **View code**, or choose **Cancel sign-in** to stop checking. Temporary codes are encrypted on device.

## 0.9.0 highlights

- The new DD mark and compact landscape header leave more room for the first driver. Use **Creators** to toggle repositories and **+** to add one. **Older releases** expands the search up to 96 releases per enabled source.
- Compare two releases by selecting **Compare** on one and **Compare now** on another. Check the creator's notes before using an archive. Filtering out GitHub prereleases follows the creator's label.
- **Games** loads 50 reports per page. Bookmark a report independently of matching files, or log your own test against an exact archive match. Share a supported GitHub release tag or EmuReady listing to Driver Driver to review it.
- **My drivers** keeps game and emulator results, pins, and a preview of the text shared with other players. Setup sharing excludes private test notes. Use **Storage & backup** to inspect linked files and merge backups. Bookmarks are local to this device and separate from the library export.
- Manual downloads use WorkManager and survive activity recreation. Selecting **Again** requests a fresh copy. Reuse requires a matching published checksum. Choose the resulting archive inside your emulator.
- Under **Settings**, configure each creator's automatic downloads, notifications, preferred build and size limit. Custom creators start in notification mode. Global automatic updates must be enabled. Grant notification permission for alerts. Ambiguous builds require review.

For a separate test installation, build with `bash gradlew assembleDebug -PDRIVER_DRIVER_PREVIEW=true`.

Under **My drivers → Storage & backup**, choose **Check all files** for a read-only audit of linked archives. A size match alone is listed separately from a checksum match. The results are local to the current screen.

When you select a game, **Games** shows the last successful archive per emulator for that exact title and GPU. A later failed test rules that archive out for that combination. You can share the existing file or download a saved build again. Select the driver in your emulator yourself.

## 0.8.0 highlights

- **New app mark:** a custom stepped DD monogram, used consistently in the app, launcher and splash screen.
- **My drivers:** save releases for later, keep downloaded files together, record the games and emulator you tested, and mark a driver as known good or problematic. Search by game, filename, creator or notes.
- **Games:** search EmuReady's public community reports, view hardware and emulator settings, filter by the same GPU, and open the original report. If a report names an exact archive in the loaded GitHub catalog, download it directly. Older or ambiguous versions are left unmatched.
- **Better downloads:** byte progress, cancellation, file-size validation, optional GitHub-published SHA-256 verification, and Open / share for saved files. Files with colliding names and different sizes are preserved.
- **Better browsing:** dedicated tabs, collapsible setup, release notes, stable-only filtering, immediate saved-catalog browsing and visible errors for individual sources. Refreshes use GitHub's conditional requests.
- **Background updates:** respect stable-release and GPU filters, optionally wait for an unmetered connection, save successful downloads to My drivers, and show the last update result in Settings.

Game reports are community observations, not guarantees of compatibility. Matching a filename does not establish that two devices will behave identically. The current integration searches the first 20 game results and additional pages of reports on request. Driver Driver is not affiliated with or endorsed by EmuReady.

The Games tab sends search text and selected game/report IDs to EmuReady only when requested. It uses their [public integration API](https://www.emuready.com/docs/api/reference), caches responses briefly in memory, and never sends your GitHub token, local notes, or driver library. Read [EmuReady's privacy policy](https://www.emuready.com/privacy). No EmuReady login is required for browsing.

Notes are stored locally and survive app upgrades. Export or import the My drivers library as JSON from its tab; imports merge with the existing library and preserve current entries when archive URLs collide. Imports can also recover a library that could not be read. Imports ignore file references and recheck archive identity on GitHub before downloading. Uninstalling Driver Driver removes its local notes. Forgetting a library entry does not delete the driver archive from your chosen folder. Files downloaded before 0.8.0 can be added to the library by downloading them again; reuse requires a verified checksum.

## Features

- Shows GitHub star counts for sources that have been loaded.
- Includes KIMCHI, StevenMXZ, whitebelyash, WinNative, Mr Purple, and Mesa Android sources.
- Reads the newest releases from each selected creator.
- Lists ZIP and adpkg assets with file size and GPU matching information.
- Lets the user add any public GitHub `owner/repository` source.
- Shows a short first-use guide for custom sources with a persistent **Don't show again** option.
- Saves packages to a folder chosen with Android's Storage Access Framework.
- Keeps driver archives byte-for-byte as published; it never unpacks or injects them into an emulator.
- Can check selected sources every 12 hours and download new latest-release assets over a connected network.
- Detects the device GPU family and enables `Recommended for your device` by default.
- Lets users override automatic Adreno 6xx/7xx/8xx detection when the device is misidentified.
- Offers an optional, off-by-default `Show most recent only` filter.
- Supports GitHub OAuth device sign-in for an authenticated API allowance; access tokens are encrypted with Android Keystore.
- Includes a coffee-cup `Buy me a coffee` button linked to the configured PayPal donation page.
- Creates one folder per GitHub creator inside the user-selected destination and keeps each creator's downloads together.
- Includes an in-app driver guide explaining why custom drivers exist, how to install one, and how to recover safely when one causes crashes or rendering problems.
- Offers Auto, Light, and Dark appearance modes plus Lime, Cyan, Violet, Amber, and Coral highlight colors.
- Includes an optional Rambo Mode with panoramic jungle artwork, a field patch and a shortcut to your pinned files.
- Credits Chosen Man Studio in the app footer and links to `https://chosenman.studio`.
- Writes through a `.download` file and verifies the published byte count before finalizing a file.

## Screenshots from the Retroid Pocket 6

| Drivers | My drivers |
| --- | --- |
| ![Driver browser](docs/screenshots/home-090.png) | ![Library](docs/screenshots/library-090.png) |
| ![Driver help](docs/screenshots/help-090.png) | ![Settings](docs/screenshots/settings-090.png) |

## Build

Open the project in Android Studio with Android SDK 36 installed, or run:

`./gradlew :app:assembleDebug`

For an isolated test app that can coexist with the production install, run `./gradlew :app:assembleDebug -PDRIVER_DRIVER_PREVIEW=true`. This uses the package ID `com.ubercharged.driverdriver.preview` and the label Driver Driver Preview. Do not publish that debug build as a production release.

Forks can provide their own GitHub OAuth app with Device Flow enabled and can override the donation destination:

`./gradlew :app:assembleDebug -PDRIVER_DRIVER_GITHUB_CLIENT_ID='YOUR_PUBLIC_CLIENT_ID' -PDRIVER_DRIVER_DONATION_URL='YOUR_DONATION_URL'`

The checked-in GitHub OAuth client ID is public application configuration. No client secret belongs in this Android project. Forks can override the public client ID and donation destination with the Gradle properties above.

The package ID is `com.ubercharged.driverdriver` and the minimum supported Android version is Android 8 (API 26).

### Signed release builds

Official release builds are signed with the private Driver Driver release key. The key and passwords are never stored in this repository. Maintainers can provide them at build time through these environment variables:

- `DRIVER_DRIVER_KEYSTORE_FILE`
- `DRIVER_DRIVER_KEYSTORE_PASSWORD`
- `DRIVER_DRIVER_KEY_ALIAS`
- `DRIVER_DRIVER_KEY_PASSWORD`

With those variables set, run `./gradlew :app:assembleRelease`. Without them, Gradle can still create an unsigned release build for local inspection, but it must not be distributed as an official Driver Driver release.

## GitHub API note

The app works with GitHub's unauthenticated public REST API and shows the remaining hourly request count when supplied by the API. When OAuth is configured, sign-in uses GitHub's device flow without requesting repository scopes. The resulting access token is stored using an Android Keystore AES-GCM key and is never logged.

## Safety and scope

Driver Driver downloads release assets exactly as their creators published them. It does not flash system drivers, modify another app's files, unpack archives, or install a driver into an emulator. Compatibility depends on the device GPU, Android version, emulator, game, and individual driver release. Keep a known-good driver and change one variable at a time.

Driver Driver is not affiliated with GitHub, emulator projects, hardware manufacturers, or the listed driver creators. Users are responsible for reviewing each repository and complying with its terms.

## Artwork

The optional theme uses AI-generated jungle artwork. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for its source and licensing details.

## Studio

Built by [Chosen Man Studio](https://chosenman.studio). Support development through [Buy me a coffee](https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ).
