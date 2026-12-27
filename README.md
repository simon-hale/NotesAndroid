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

- Use the floating search panel to locate active files or restore results from Trash. Results load in separate groups of up to 24 items.
- Open the Trash bottom sheet to restore a file or permanently delete it. Restore opens the destination and highlights the file.
- If another device deletes the current folder, refresh shows an error. Tap Home to reload the root.
- Resolve unfinished uploads before deleting the account. Account deletion also removes all files in Trash.
