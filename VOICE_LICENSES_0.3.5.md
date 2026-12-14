# Voice model sources and licensing notes — 0.3.5

| Language | Voice | Model source | License / caveat |
|---|---|---|---|
| Russian | Luka | https://huggingface.co/superkeka/piper-tts-luka | Model repository states Apache-2.0. Its card links a training dataset but does not clearly declare that dataset's license. Confirm dataset rights before commercial redistribution. |
| English | Kristin | https://huggingface.co/rhasspy/piper-voices/tree/main/en/en_US/kristin/medium | Model card / training data are listed as public domain. Preserve upstream attribution and card where supplied. |
| German | Kerstin | https://huggingface.co/rhasspy/piper-voices/tree/main/de/de_DE/kerstin/medium | CC0 is listed in the voice commercial-use catalog. Recheck upstream card before a commercial release. |
| French | Siwis | https://huggingface.co/rhasspy/piper-voices/tree/main/fr/fr_FR/siwis/medium | CC BY 4.0; provide attribution and retain the license notice. |
| Chinese | Kokoro `zf_001` | https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models | Multilingual Kokoro int8 v1.1 package. Verify the current upstream model license and include its notice when redistributing. |

The conversion step only adds Sherpa-ONNX metadata and creates `tokens.txt`; it does not change ownership or grant additional rights. This table is an engineering checklist, not a legal opinion.
