# Driver Driver

Driver Driver is a handheld-first Android app for discovering and downloading emulator graphics-driver packages from public GitHub releases. It was designed around Android gaming handhelds such as the Retroid Pocket family, but it works on Android 8.0 and newer.

## Features

- Ranks a curated starter catalog by live GitHub star counts.
- Includes KIMCHI, StevenMXZ, whitebelyash, WinNative, Mr Purple, and Mesa Android sources.
- Reads the newest releases from each selected creator.
- Lists ZIP and adpkg assets with file size and download count.
- Lets the user add any public GitHub `owner/repository` source.
- Shows a short first-use guide for custom sources with a persistent **Don't show again** option.
- Saves packages to a folder chosen with Android's Storage Access Framework.
- Keeps driver archives byte-for-byte as published; it never unpacks or injects them into an emulator.
- Can check selected sources every 12 hours and download new latest-release assets over a connected network.
- Detects the device GPU family and enables `Recommended for your device` by default.
- Offers an optional, off-by-default `Show most recent only` filter.
- Supports GitHub OAuth device sign-in for an authenticated API allowance; access tokens are encrypted with Android Keystore.
- Includes a coffee-cup `Buy me a coffee` button linked to the configured PayPal donation page.
- Creates one folder per GitHub creator inside the user-selected destination and keeps each creator's downloads together.
- Includes an in-app driver guide explaining why custom drivers exist, how to install one, and how to recover safely when one causes crashes or rendering problems.
- Offers Auto, Light, and Dark appearance modes plus Lime, Cyan, Violet, Amber, and Coral highlight colors.
- Includes an optional Rambo Mode with an Army-inspired woodland treatment, alternate field copy, and battle-damaged artwork.
- Credits Chosen Man Studio in the app footer and links to `https://chosenman.studio`.
- Writes through a `.download` file and verifies the published byte count before finalizing a file.

## Screenshots

<table>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Driver Driver home screen" /></td>
    <td><img src="docs/screenshots/release-feed.png" alt="Recommended driver release and download options" /></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/driver-help.png" alt="Driver help guide" /></td>
    <td><img src="docs/screenshots/settings.png" alt="Appearance and Rambo Mode settings" /></td>
  </tr>
  <tr>
    <td colspan="2"><img src="docs/screenshots/rambo-mode.png" alt="Driver Driver in Rambo Mode" /></td>
  </tr>
</table>

## Build

Open the project in Android Studio with Android SDK 36 installed, or run:

`./gradlew :app:assembleDebug`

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

The Rambo Mode camouflage background is based on a CC0 subdued woodland photograph. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for its source and licensing details.

## Studio

Built by [Chosen Man Studio](https://chosenman.studio). Support development through [Buy me a coffee](https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ).
