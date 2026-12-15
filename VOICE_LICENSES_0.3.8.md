# Voice model licenses — 0.3.8

| Language | Voice | Source | License / note |
|---|---|---|---|
| Russian | Sveta | https://huggingface.co/zaakirio/kokoro-ru (pinned revision d649c57); packaged model source https://huggingface.co/news-production-app/news-voice-packs | OpenRAIL. The license's use restrictions apply to the model and voice pack. Review before commercial redistribution. |
| English | Kristin | https://huggingface.co/rhasspy/piper-voices | Public-domain voice/model listing; retain upstream notices. |
| German | Kerstin | https://huggingface.co/rhasspy/piper-voices | CC0 is listed in the voice commercial-use catalog; recheck upstream card. |
| French | Siwis | https://huggingface.co/rhasspy/piper-voices | CC BY 4.0; attribution required. |
| Chinese | Kokoro zf_001 | https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models | Preserve upstream model notices and verify its current license. |

Sveta's inference code in this app uses ONNX Runtime Android (MIT) and the bundled Piper/eSpeak phonemizer. This mobile prototype currently uses eSpeak's Russian G2P rather than the upstream RUAccent lexical-stress resolver. That difference must be included in quality testing.

This is an engineering attribution checklist, not legal advice.
