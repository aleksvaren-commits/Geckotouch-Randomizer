# Geckotouch Randomizer — Android 0.3.5

Native Android application for Geckotouch interactive panels. Built with Kotlin, Jetpack Compose, Room and Sherpa-ONNX.

## Included

- Landscape, immersive full-screen interface; adaptive Compose layout for 16:9 displays, including 1920×1080 and 3840×2160.
- Geckotouch brand palette and supplied Gecko mascot artwork with subtle generation animation.
- Positive integer range (minimum 1; maximum up to `Int.MAX_VALUE`).
- Optional no-repeat cycle; used values are stored locally. The supported range is capped at 1,000,000 values for responsive no-repeat selection.
- Persistent generation history in a local Room database.
- Five speech languages: Russian (Luka), English (Kristin), German (Kerstin), French (Siwis), and Simplified Chinese (Kokoro `zf_001`).
- Each selected voice is downloaded on demand and retained in app-private storage. Speech synthesis runs locally/offline after download.
- Sound, animation, and speech language settings are stored locally.
- No account and no cloud TTS. Internet permission is used for model-pack downloads only.

## Build APK without Android Studio

This repository prepares and publishes the voice packs and builds the APK in GitHub Actions.

1. Upload the contents of this project to the root of your public GitHub repository (keep `.github/workflows/android.yml`).
2. Open **Actions** and run **Android debug APK + offline voice packs** (or push to `main` / `master`).
3. The workflow downloads and converts the Piper models, packages the Kokoro Chinese model, and publishes five archives to release `tts-models-v0.3.5`.
4. After the voice packs are published, the workflow builds the Android debug APK.
5. Download artifact **GeckotouchRandomizer-0.3.5-debug-apk** from the completed workflow run. It contains `app-debug.apk`.
6. Install the APK on the Geckotouch panel and test each voice from Settings.

The workflow requires `contents: write` to publish the model-pack release assets. The repository must remain public so the app can download the voice packs without authentication. A local Android Studio installation and a committed Gradle wrapper are not required for this CI workflow.

## Voice and licensing notes

See [VOICE_LICENSES_0.3.5.md](VOICE_LICENSES_0.3.5.md) before commercial redistribution. In particular, the Luka model repository states Apache-2.0 but does not clearly state the separate training dataset license. The Piper phonemization dependency also has GPL-3.0-or-later licensing implications that should be reviewed for a commercial app. The selected voices have not yet been auditioned on the target panel; verify sound quality and pronunciation on hardware.

## Compatibility notes

- `minSdk = 23` is provisional; the Android versions on the target panel fleet have not yet been confirmed.
- The interface is landscape-first and adaptive, but final validation on physical Geckotouch 4K panels is still required.
- The workflow creates a debug APK for testing. A production release requires signing configuration.

## Main source files

```text
app/src/main/java/ru/geckotouch/randomizer/MainActivity.kt
app/src/main/java/ru/geckotouch/randomizer/tts/MultiLanguageOfflineTts.kt
app/src/main/java/ru/geckotouch/randomizer/data/History.kt
app/src/main/java/ru/geckotouch/randomizer/ui/theme/Brand.kt
app/src/main/res/drawable-nodpi/gecko_mascot.png
scripts/prepare_voice_packs.py
.github/workflows/android.yml
```
