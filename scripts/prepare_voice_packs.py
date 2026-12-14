#!/usr/bin/env python3
"""Prepare Sherpa-ONNX-compatible Piper packs and the Kokoro Chinese pack."""
import json
import pathlib
import shutil
import tarfile
import urllib.request
import onnx

ROOT = pathlib.Path("build/voice-packs")
ROOT.mkdir(parents=True, exist_ok=True)

PIPER = {
    "ru": {
        "repo": "superkeka/piper-tts-luka",
        "model_path": "ru/ru_RU/luka/medium/ru_RU-luka-medium.onnx",
        "config_path": "ru/ru_RU/luka/medium/ru_RU-luka-medium.onnx.json",
        "filename": "ru_RU-luka-medium.onnx",
        "archive": "voice-ru.tar.bz2",
    },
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
    request = urllib.request.Request(url, headers={"User-Agent": "Geckotouch-Randomizer/0.3.5"})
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


for code, item in PIPER.items():
    make_piper_pack(code, item)

kokoro = ROOT / "voice-zh.tar.bz2"
fetch(
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-multi-lang-v1_1.tar.bz2",
    kokoro,
)
print(f"Prepared {kokoro} ({kokoro.stat().st_size} bytes)")
