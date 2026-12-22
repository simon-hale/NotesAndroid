
# Notes-Android

This Android App is an AI-built project by using GPT-5 & GPT-6 series, ported from [NotesFrontend (Vue3-Web)](https://github.com/simon-hale/NotesFrontend)

1. Environment

    - Open the repository root (the directory containing `settings.gradle.kts` and `gradlew`), not the `app` subdirectory.
    - Import the project using the included Gradle Wrapper.
    - Install Android SDK Platform 37 to match `compileSdk = 37`.
    - Let Android Gradle Plugin manage the compatible SDK Build-Tools version. AGP 9.2.0 defaults to Build-Tools 36.0.0.

2. local.properties

   Create `local.properties` in the repository root:

   ```properties
   sdk.dir=C:/Users/YourName/AppData/Local/Android/Sdk
   notes.baseUrl=https://your-domain.example.com
   ```

    - `sdk.dir`: local Android SDK path
    - `notes.baseUrl`: backend base URL

   `local.properties` is local-only and must not be committed.
