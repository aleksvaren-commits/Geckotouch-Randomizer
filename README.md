# Geckotouch Randomizer — Android 0.3.8

Native Android application for Geckotouch interactive panels. Built with Kotlin, Jetpack Compose, Room and Sherpa-ONNX. Russian speech in 0.3.8 is a separate Kokoro-RU ONNX engine using the female voice profile Sveta.

## Included

- Landscape, immersive full-screen interface; adaptive Compose layout for 16:9 displays, including 1920×1080 and 3840×2160.
- Geckotouch brand palette and supplied Gecko mascot artwork with subtle generation animation.
- Positive integer range (minimum 1; maximum up to `Int.MAX_VALUE`).
- Optional no-repeat cycle; used values are stored locally. The supported range is capped at 1,000,000 values for responsive no-repeat selection.
- Persistent generation history in a local Room database.
- Five speech languages: Russian (Sveta), English (Kristin), German (Kerstin), French (Siwis), and Simplified Chinese (Kokoro `zf_001`).
- Each selected voice is downloaded on demand and retained in app-private storage. Speech synthesis runs locally/offline after download.
- Sound, animation, and speech language settings are stored locally.
- A new generated number interrupts any previous speech request; stale speech requests are discarded.
- No account and no cloud TTS. Internet permission is used for model-pack downloads only.

## Build APK without Android Studio

This repository prepares and publishes the voice packs and builds the APK in GitHub Actions.

1. Upload the contents of this project to the root of your public GitHub repository (keep `.github/workflows/android.yml`).
2. Open **Actions** and run the workflow **Android debug APK + offline voice packs** (or push to `main` / `master`).
3. The workflow downloads and converts the Piper models, packages the Kokoro Chinese model, downloads the pinned Kokoro-RU Sveta ONNX model and publishes five archives to release `tts-models-v0.3.8`.
4. After the voice packs are published, the workflow builds the Android debug APK.
5. Download artifact **GeckotouchRandomizer-0.3.8-debug-apk** from the completed workflow run. It contains `app-debug.apk`.
6. Install the APK on the Geckotouch panel and test each voice from Settings.

The workflow requires `contents: write` to publish the model-pack release assets. The repository must remain public so the app can download the voice packs without authentication. A local Android Studio installation and a committed Gradle wrapper are not required for this CI workflow.

## Voice and licensing notes

See [VOICE_LICENSES_0.3.8.md](VOICE_LICENSES_0.3.8.md) before commercial redistribution. The Russian Kokoro-RU weights and Sveta voice profile are OpenRAIL-licensed; review the model card and its restrictions. The mobile prototype uses the bundled Piper/eSpeak Russian phonemizer rather than the upstream RUAccent stress resolver. This is a known quality trade-off; verify number pronunciation on the target panel.

## Compatibility notes

- The target hardware is Geckotouch A311D2 / Android 14; real-device performance and memory use must be validated.
- The quantized Russian model is about 138 MB before packaging. The upstream project reports up to 2.39 GB peak RAM on its laptop benchmark; this is not a measurement on the A311D2 panel.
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
