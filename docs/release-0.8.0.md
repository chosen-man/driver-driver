# Driver Driver v0.8.0

You can now keep track of the drivers you've tried and look up community reports by game. This update also includes the new DD logo.

## What's new

- **My drivers:** save a driver for later, add game and emulator notes, and mark your own results as known good or having issues. Search your library by game, file or notes.
- **Games:** search EmuReady's community reports and check the device, GPU, emulator and settings used. Filter reports by your GPU and follow the link to the original report. You can download a named driver if its exact filename appears in the loaded GitHub releases.
- **Downloads:** watch byte progress, cancel a transfer, and open or share a downloaded archive. Driver Driver checks the published file size and preserves an existing file if a new download has the same name but a different size.
- **Browsing:** switch between Drivers, My drivers and Games; collapse the setup controls; read release notes; and hide prereleases. You can browse saved catalog results during a refresh or a connection failure, with source errors shown in the feed.
- **Background updates:** use the stable-release and GPU filters, choose unmetered downloads, and check the last run in Settings. Background downloads also appear in My drivers.
- **Branding:** the new stepped DD monogram appears in the app, launcher and splash screen.

## Install or update

Download **Driver-Driver-v0.8.0.apk** from the assets below. Android 8.0 or newer is required.

If you use the production v0.7.0 APK, install this over it. This release uses the same Chosen Man Studio signing key, package ID and a higher version code. Keep the existing app installed to preserve its settings.

The old v0.7.0-preview used a different signing key. Android cannot upgrade it with a production APK. Record its settings before removing that old preview; uninstalling removes app settings and local notes. The separate app named **Driver Driver Preview** can remain alongside the production app.

Your driver archives stay in your chosen folder. To add a pre-0.8.0 download to My drivers, download that file again; Driver Driver reuses the existing file if its size matches. Select and apply drivers inside your emulator as before.

## Game-report limits and privacy

Community results are not compatibility guarantees. Matching a filename does not prove that a driver will work on your device. Older archives outside the loaded release catalog and ambiguous driver names remain unmatched.

The Games tab uses [EmuReady's public integration API](https://www.emuready.com/docs/api/reference). Searches send your search text and selected game/report IDs to EmuReady. Your GitHub token and personal library notes stay separate from these requests. Driver Driver is not affiliated with or endorsed by EmuReady.

## Checks

- 11 unit tests passed; Android lint reported no errors.
- Tested on the Retroid Pocket 6: folder selection, creator-folder download, saved-note persistence after restart, live game search and report details.
- Verified an Android-scheduled background run downloaded a new archive and added it to My drivers.
- Verified the production package ID, version code and permanent release-signing certificate.

SHA-256 for `Driver-Driver-v0.8.0.apk`:

`680cf4d6d8834c72d2e7fbb4e739cb7e9ad504f2c1c05abe947057dce116c3be`

## Screenshots

![Driver Driver home and new DD logo](https://raw.githubusercontent.com/chosen-man/driver-driver/v0.8.0/docs/screenshots/home-v0.8.png)

![My drivers library](https://raw.githubusercontent.com/chosen-man/driver-driver/v0.8.0/docs/screenshots/library-v0.8.png)
