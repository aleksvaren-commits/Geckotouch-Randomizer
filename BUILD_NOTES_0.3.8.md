# Geckotouch Randomizer 0.3.8 — Sveta prototype

## Changes
- Android version: `0.3.8` (`versionCode = 11`).
- Russian voice label changed from Luka to Sveta.
- Russian voice pack is now `voice-ru-sveta.tar.bz2`.
- Uses the existing Sherpa-ONNX Kokoro backend for the Kokoro-RU quantized ONNX model.
- Russian inference uses the upstream Kokoro-RU ONNX interface: `input_ids`, `style`, `speed`.
- Sveta style vector is loaded from `sveta.bin`; the upstream `config.json` vocabulary is converted into Sherpa's `tokens.txt` during pack preparation.
- Russian G2P currently uses the bundled Piper/eSpeak phonemizer with the `ru` voice. It does not yet include the upstream RUAccent neural stress resolver, so stress-heavy homographs need testing. For this number-generator use case, test number reading first.
- Other four voices remain on their previous engines.
- Previous speech interruption and stale-request cancellation remain in place.

## Voice pack build
GitHub Actions runs `scripts/prepare_voice_packs.py`, which downloads the quantized model and Sveta style vector from pinned upstream revision `d649c57`, creates `voice-ru-sveta.tar.bz2`, and publishes it with the other packs under release tag `tts-models-v0.3.8`.

## Important validation
This source has not been built with Android Gradle/SDK in this environment. GitHub Actions must confirm compilation. The ONNX model must then be exercised on the Geckotouch A311D2 panel for:
1. model load and memory use;
2. Russian number pronunciation;
3. latency and synthesis speed;
4. interruption on rapid repeated taps.

The upstream model is OpenRAIL-licensed. Review the current license restrictions and redistribution conditions before commercial distribution.
