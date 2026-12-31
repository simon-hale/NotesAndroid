# Notes Android

Android client for [Notes Backend](https://github.com/simon-hale/NotesBackend), adapted from [Notes Web](https://github.com/simon-hale/NotesFrontend) with assistance from the GPT-5 and GPT-6 model families.

## Setup

Open the repository root in Android Studio and use the included Gradle Wrapper. Install Android SDK Platform 37. The app requires API 35 or later.

Create the ignored `local.properties` in the repository root using [local.properties.example](local.properties.example). Keep existing local settings during upgrades.

```properties
sdk.dir=C:/Users/YourName/AppData/Local/Android/Sdk
notes.baseUrl=https://notes.example.com
```

Set the HTTPS origin without the `/api/` path. The app uses Bearer authentication.

## Build and release

From the root directory in PowerShell, run

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

On Linux or macOS, replace `.\gradlew.bat` with `./gradlew`. Before publishing, increment `versionCode`, set `versionName` in [app/build.gradle.kts](app/build.gradle.kts), and sign with the existing release key. Keep the previous signed APK and your signing material in secure storage.

Complete the [backend upgrade](https://github.com/simon-hale/NotesBackend#install-or-upgrade) before installing the matching client. Check login, upload, download and restore on a device.

## Files

- Long-press a file or tap **Select files** to select multiple files in the current folder. Use Back to cancel. Moving to Trash requires confirmation and runs in batches of up to 200 files.
- Batch downloads add individual tasks to the download drawer, skipping existing tasks. Up to three workers transfer files concurrently. Local names already in use or reserved by pending tasks get a suffix such as ` (1)` before the extension. If the selected revision changes, remove the stale task and select the updated file.
- The search panel lists files and folders together and shows Trash separately. Tap a folder to open it or a file to briefly highlight its card in its parent folder. Search supports space-separated keywords, ordered abbreviations, pinyin, pinyin initials and minor typos in longer words. Each group loads up to 24 items per page.
- The Trash sheet supports individual restore and permanent deletion. **Restore all** and **Empty Trash** include every page. If the contents change before confirmation, review them again.
- If another device deletes the current folder, refresh shows an error. Tap Home to reload the root.
- Resolve unfinished uploads before deleting the account. Account deletion also removes all files in Trash.
