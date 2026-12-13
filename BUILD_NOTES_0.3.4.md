# Geckotouch Randomizer 0.3.4 — TTS native initialization fix

## Root cause in 0.3.2
The app downloaded the raw Piper ONNX model and its JSON config, but passed only the model path to Sherpa-ONNX. Sherpa-ONNX requires a Piper model converted with Sherpa metadata and a `tokens.txt` vocabulary file. The missing tokens/model metadata caused `Invalid OfflineTtsConfig: failed to create native OfflineTts`.

## Fixes
- Download the Sherpa-ONNX converted Piper archive `vits-piper-ru_RU-denis-medium.tar.bz2`.
- Extract the ONNX model and `tokens.txt` into the app's private files directory.
- Validate both files before marking the voice as downloaded.
- Pass both model and tokens paths to `OfflineTtsVitsModelConfig`.
- Pass an empty text string when using pre-phonemized `phonemeCodepoints`, as required by Sherpa-ONNX.
- Add Apache Commons Compress for BZip2/TAR extraction.
- Bump Android version to 0.3.4 / versionCode 7.

## Build
GitHub Actions: `Android debug APK` → `Run workflow`. Artifact: `GeckotouchRandomizer-debug-apk`.

## Test
1. Install 0.3.4.
2. In Settings, press `Скачать голос`; wait until completion.
3. Press `Проверить голос`.
4. Confirm the Russian phrase is audible.
5. Disable network, force-stop and reopen the app, then test again.

Note: the current voice remains Russian Denis (male). This patch fixes model compatibility; it does not introduce the female voice pack.


## Kotlin compile fix in 0.3.4
- Removed stale fallback references to MODEL_URL, CONFIG_URL and configFile, which were no longer declared after switching to the Sherpa-ONNX TAR.BZ2 model package.
- speak() now checks that the converted model and tokens.txt are present and returns a clear error if the user has not downloaded the voice.
