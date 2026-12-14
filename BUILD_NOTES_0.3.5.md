# Geckotouch Randomizer 0.3.5 — five offline speech languages

## Changes
- Adds offline female voice models for Russian (Luka), English (Kristin), German (Kerstin), French (Siwis), and Simplified Chinese (Kokoro `zf_001`).
- Enables all five language selectors and persists the selected speech language.
- Downloads only the selected language model into app-private storage; synthesis works offline after the first download.
- Piper models are converted to Sherpa-ONNX format in GitHub Actions by adding required ONNX metadata and generating `tokens.txt`.
- Chinese uses the multilingual Kokoro int8 v1.1 package; speaker ID 3 is `zf_001`, classified as a Chinese female voice in the Sherpa model documentation.
- The Russian Luka model is Apache-2.0 according to its model repository. The repository does not clearly identify a separate dataset license, so commercial distribution rights for the training data remain a verification item.

## GitHub Actions workflow
On a push to `main`/`master` or manual workflow run:
1. Downloads the four Piper models and their JSON configs.
2. Converts Piper ONNX metadata and generates `tokens.txt`.
3. Downloads the Kokoro int8 multilingual package.
4. Publishes five downloadable archives to the repository release `tts-models-v0.3.5`.
5. Builds the Android debug APK and uploads `GeckotouchRandomizer-0.3.5-debug-apk`.

The repository workflow requires `contents: write` to publish the model-pack release assets. The repository must remain public for the app's public model download URLs to work without authentication.

## First-use test on the Geckotouch panel
1. Install 0.3.5.
2. Open Settings and choose a language.
3. Press `Скачать голос`; wait for the progress indicator to finish.
4. Press `Проверить голос`.
5. Generate a number and confirm the selected language is used.
6. Repeat for all five languages.
7. Disable the network, force-stop and reopen the app, then repeat the speech test for each downloaded voice.

## Important verification notes
- GitHub Actions packaging verifies downloads, ONNX metadata conversion, archive creation, and APK compilation. It does not audition voice quality on the actual Geckotouch panel.
- Kokoro v1.1 uses speaker `zf_001` (ID 3), not the `Xiaobei` speaker from Kokoro v1.0. This int8 package is used to reduce the Chinese model download size.
- Voice gender and sound quality should be confirmed by listening on the target panel. The Russian Luka model card describes its voice as commanding; it may not match the desired soft presenter tone.
