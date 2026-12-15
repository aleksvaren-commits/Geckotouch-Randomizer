#!/usr/bin/env python3
"""Prepare Piper, Kokoro-RU Sveta, and Kokoro Chinese offline voice packs."""
import json
import pathlib
import shutil
import tarfile
import urllib.request
import onnx

ROOT = pathlib.Path("build/voice-packs")
ROOT.mkdir(parents=True, exist_ok=True)

PIPER = {
    "en": {
        "repo": "rhasspy/piper-voices",
        "model_path": "en/en_US/kristin/medium/en_US-kristin-medium.onnx",
        "config_path": "en/en_US/kristin/medium/en_US-kristin-medium.onnx.json",
        "filename": "en_US-kristin-medium.onnx",
        "archive": "voice-en.tar.bz2",
    },
    "de": {
        "repo": "rhasspy/piper-voices",
        "model_path": "de/de_DE/kerstin/medium/de_DE-kerstin-medium.onnx",
        "config_path": "de/de_DE/kerstin/medium/de_DE-kerstin-medium.onnx.json",
        "filename": "de_DE-kerstin-medium.onnx",
        "archive": "voice-de.tar.bz2",
    },
    "fr": {
        "repo": "rhasspy/piper-voices",
        "model_path": "fr/fr_FR/siwis/medium/fr_FR-siwis-medium.onnx",
        "config_path": "fr/fr_FR/siwis/medium/fr_FR-siwis-medium.onnx.json",
        "filename": "fr_FR-siwis-medium.onnx",
        "archive": "voice-fr.tar.bz2",
    },
}


def fetch(url: str, target: pathlib.Path, min_size: int = 100_000):
    target.parent.mkdir(parents=True, exist_ok=True)
    request = urllib.request.Request(url, headers={"User-Agent": "Geckotouch-Randomizer/0.3.8"})
    with urllib.request.urlopen(request, timeout=180) as response, target.open("wb") as out:
        shutil.copyfileobj(response, out)
    if target.stat().st_size < min_size:
        raise RuntimeError(f"Downloaded file unexpectedly small: {url}")


def make_piper_pack(code: str, item: dict):
    work = ROOT / f"work-{code}"
    if work.exists():
        shutil.rmtree(work)
    work.mkdir(parents=True)
    base = f"https://huggingface.co/{item['repo']}/resolve/main/"
    model = work / item["filename"]
    config_file = work / "voice.json"
    fetch(base + item["model_path"], model)
    fetch(base + item["config_path"], config_file, min_size=100)
    config = json.loads(config_file.read_text(encoding="utf-8"))

    tokens = work / "tokens.txt"
    with tokens.open("w", encoding="utf-8") as out:
        for symbol, ids in config["phoneme_id_map"].items():
            out.write(f"{symbol} {ids[0]}\n")

    sample_rate = int(config["audio"]["sample_rate"])
    if sample_rate == 22500:
        sample_rate = 22050
    metadata = {
        "model_type": "vits",
        "comment": "piper",
        "language": {"ru": "Russian", "en": "English", "de": "German", "fr": "French"}[code],
        "voice": config["espeak"]["voice"],
        "has_espeak": 1,
        "n_speakers": int(config["num_speakers"]),
        "sample_rate": sample_rate,
    }
    graph = onnx.load(str(model))
    existing = {entry.key for entry in graph.metadata_props}
    for key, value in metadata.items():
        if key not in existing:
            entry = graph.metadata_props.add()
            entry.key = key
            entry.value = str(value)
    onnx.save(graph, str(model))
    config_file.unlink()
    (work / "VOICE_NOTICE.txt").write_text(
        f"Geckotouch Randomizer voice pack: {code}\n"
        f"Source model: https://huggingface.co/{item['repo']}\n"
        "This package is a format conversion for Sherpa-ONNX. It does not change the upstream model license.\n",
        encoding="utf-8",
    )

    # Keep model and generated tokens at the archive root for simple Android extraction.
    archive = ROOT / item["archive"]
    with tarfile.open(archive, "w:bz2") as tar:
        tar.add(model, arcname=item["filename"])
        tar.add(tokens, arcname="tokens.txt")
        tar.add(work / "VOICE_NOTICE.txt", arcname="VOICE_NOTICE.txt")
    print(f"Prepared {archive} ({archive.stat().st_size} bytes)")



def make_sveta_pack():
    """Download the published quantized Kokoro-RU model and the Sveta style vector."""
    work = ROOT / "work-ru-sveta"
    if work.exists():
        shutil.rmtree(work)
    work.mkdir(parents=True)
    # Pinned upstream revision so a future upstream update cannot silently change the pack.
    base = "https://huggingface.co/zaakirio/kokoro-ru/resolve/d649c57/"
    model = work / "model_quantized.onnx"
    voice = work / "sveta.bin"
    config = work / "config.json"
    fetch(base + "onnx/model_quantized.onnx", model, min_size=100_000_000)
    fetch(base + "voices/sveta.bin", voice, min_size=500_000)
    fetch(base + "config.json", config, min_size=1_000)
    metadata = json.loads(config.read_text(encoding="utf-8"))
    if "vocab" not in metadata or not isinstance(metadata["vocab"], dict):
        raise RuntimeError("The upstream Kokoro-RU config does not contain the expected vocab map")
    tokens = work / "tokens.txt"
    with tokens.open("w", encoding="utf-8") as out:
        for symbol, token_id in sorted(metadata["vocab"].items(), key=lambda item: int(item[1])):
            if "\n" in symbol or "\r" in symbol:
                raise RuntimeError(f"Unexpected newline in vocabulary symbol: {symbol!r}")
            out.write(f"{symbol} {int(token_id)}\n")
    notice = work / "VOICE_NOTICE.txt"
    notice.write_text(
        "Geckotouch Randomizer Russian voice pack: Sveta (ru-f)\n"
        "Model: zaakirio/kokoro-ru, pinned revision d649c57\n"
        "Model license: OpenRAIL; use is subject to the restrictions in the upstream model card.\n"
        "Model card: https://huggingface.co/zaakirio/kokoro-ru\n"
        "Voice pack: https://huggingface.co/news-production-app/news-voice-packs\n"
        "The app uses the bundled Piper/eSpeak phonemizer for local Russian G2P.\n",
        encoding="utf-8",
    )
    archive = ROOT / "voice-ru-sveta.tar.bz2"
    with tarfile.open(archive, "w:bz2") as tar:
        tar.add(model, arcname="model_quantized.onnx")
        tar.add(voice, arcname="sveta.bin")
        tar.add(tokens, arcname="tokens.txt")
        tar.add(notice, arcname="VOICE_NOTICE.txt")
    print(f"Prepared {archive} ({archive.stat().st_size} bytes)")


for code, item in PIPER.items():
    if code != "ru":
        make_piper_pack(code, item)

make_sveta_pack()

kokoro = ROOT / "voice-zh.tar.bz2"
fetch(
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-multi-lang-v1_1.tar.bz2",
    kokoro,
)
print(f"Prepared {kokoro} ({kokoro.stat().st_size} bytes)")
