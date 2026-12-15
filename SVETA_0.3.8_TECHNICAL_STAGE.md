# Geckotouch Randomizer 0.3.8 — Sveta integration, technical stage 1

## Scope of this package

This stage adds a reproducible, checksum-verified download of the published Russian female `ru-f` pack. It does **not** yet replace the Russian TTS engine in the Android app.

## Pinned upstream pack

- Repository: `news-production-app/news-voice-packs`
- Revision: `6a6a975`
- Folder: `ru-f`
- Model family: Kokoro-RU, int8 ONNX
- Voice: `sveta`
- Pack size reported upstream: approximately 111 MB

The pack contains `model.onnx`, external weights `model.onnx.data`, `voice.bin`, `vocab.json`, `nn_accent.onnx`, `nn_accent_vocab.txt`, `stress.sqlite` (downloaded gzip-compressed), and license/notice files.

## Build the pack

Run in GitHub Actions or locally with Python 3:

```bash
python scripts/prepare_sveta_pack.py
```

The script downloads the pinned revision, checks every downloaded file against the upstream manifest's byte size and SHA-256, expands the compressed stress dictionary, and creates:

`build/voice-ru-sveta.tar.bz2`

## Android integration status

Not implemented in this stage. The current Android app uses Sherpa-ONNX `OfflineTts` and Piper phonemization. The Russian Sveta package requires the Kokoro-RU ONNX graph plus a Russian G2P frontend that handles lexical stress, `ё`, homographs and Russian orthoepy. The upstream model card documents the ONNX inputs as `input_ids`, `style`, and `speed`; this must be validated against the Android ONNX Runtime build before the app switches engines.

Do not publish this stage as a working 0.3.8 APK. It is an asset-acquisition and integrity-validation stage only.

## Licensing

The Russian model weights are under OpenRAIL with use restrictions. The stress/accent components have separate notices/licenses. Review all included notices and the complete upstream model card before commercial redistribution.
