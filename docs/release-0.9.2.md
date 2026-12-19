# Driver Driver 0.9.2

Download **Driver-Driver-v0.9.2.apk** and choose **Update** over your existing GitHub install. This is the last time you'll need to remember to check GitHub yourself if you leave automatic app checks on.

## App updates

- See a banner when a newer stable APK is available. Tap it to view the release on GitHub. You choose when to install.
- Open **Settings → App updates** to check now, see the last successful check or turn off automatic checks.
- Tap **Enable Android alerts** for a notification when the app is closed. Android schedules background checks roughly twice a day.
- No sign-in, folder or automatic driver downloads required. Dismissing a version leaves it accessible in Settings.

## Recover a driver

- **My drivers** flags missing files, size changes and replaced GitHub uploads. Use **Show problems only** to find them.
- **Relink** verifies a moved or renamed file and opens it read-only. **Download a new copy** keeps any existing file in place.
- When a creator reuses a link, **Download as separate driver** gives the replacement a fresh test history. Your original notes and pin stay with the driver you tested.
- New downloads save a local checksum when GitHub doesn't provide one. Older files without a checksum can still be checked by size.
- Backups omit local paths and check the import limits before writing. Android 8 can select JSON backups even when the file picker gives them a generic type.

## Understand GPU matches

- Filter **Drivers** by exact GPU, family, unified, experimental or unclear support. Tap **Why?** for the reason behind a match.
- A file for the Adreno 722 no longer qualifies for the 740 just because both are 7xx. The app keeps experimental and uncertain matches out of automatic downloads.

## Driver and library fixes

- **Retry failed** refreshes only the creators that had trouble. Previous results stay visible when a request fails.
- **Known good only** and Games now agree after a failed retest. Earlier notes stay in your library.
- Large libraries load and save in the background. Search and downloads do less repeated work.
- Blocked creator notifications stay eligible after you enable them. Incomplete uploads are filtered out and oversized transfers stop early.
- The release APK is smaller. Settings and Help have scroll indicators for handheld screens.
