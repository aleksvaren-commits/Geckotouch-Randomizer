# Geckotouch Randomizer — Android 0.3.2

Native Android application for Geckotouch interactive panels. Built with Kotlin, Jetpack Compose and Room.

## Included

- Landscape, immersive full-screen interface; adaptive Compose layout for 16:9 displays, including 1920×1080 and 3840×2160.
- Geckotouch brand palette: `#60D812`, `#067D06`, `#474747`, `#FFFFFF`.
- Supplied Gecko mascot artwork and subtle scale/tilt animation during generation.
- Positive integer range (minimum 1; maximum up to `Int.MAX_VALUE`).
- Optional no-repeat cycle; used values are stored locally. The supported range is capped at 1,000,000 values for responsive no-repeat selection.
- Persistent generation history in a local Room database.
- Speech-language UI: Russian is currently enabled; other languages are visible but not yet available.
- Sound and mascot-animation settings stored locally.
- Russian offline Piper voice can be downloaded manually from Settings, with progress, status, error reporting and a test playback button. The model remains on-device after download.
- No account or cloud TTS. Internet permission is used only for the one-time voice-model download; after download, speech synthesis runs offline.

## Build APK without Android Studio

This repository is configured to build the APK in GitHub Actions.

1. Upload the contents of this project to the root of your GitHub repository (keep the `.github/workflows/android.yml` file).
2. Open the repository on GitHub and select **Actions**.
3. Select **Android debug APK**.
4. Click **Run workflow** (or push to `main` / `master`, which also triggers a build).
5. When the workflow finishes successfully, open the run and download the artifact named **GeckotouchRandomizer-debug-apk**.
6. Unzip the artifact; it contains `app-debug.apk`. Install it on a test panel.

The workflow installs JDK 17 and Gradle 8.9 on GitHub's hosted runner. A local Android Studio installation and a committed Gradle wrapper are not required for this CI workflow.

## Important compatibility notes

- `minSdk = 23` is provisional. The Android versions on the target panel fleet have not yet been confirmed.
- The interface is landscape-first and adaptive, but has not yet been tested on physical Geckotouch 4K panels.
- Speech uses Sherpa-ONNX with a Piper voice model. The current Russian voice is Denis (male); a female Russian voice is not included until its full training-data licensing chain is cleared for commercial distribution.
- This repository contains source code, not a prebuilt or signed APK. The workflow currently creates a debug APK for testing. A production release requires signing configuration.

## Main source files

```text
app/src/main/java/ru/geckotouch/randomizer/MainActivity.kt
app/src/main/java/ru/geckotouch/randomizer/data/History.kt
app/src/main/java/ru/geckotouch/randomizer/ui/theme/Brand.kt
app/src/main/res/drawable-nodpi/gecko_mascot.png
.github/workflows/android.yml
```
