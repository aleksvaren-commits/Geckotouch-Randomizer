#!/usr/bin/env python3
"""Download and verify the pinned Russian female Kokoro-RU (Sveta) pack.

This prepares model assets only. It does not wire the model into the Android app.
"""
import gzip
import hashlib
import json
import pathlib
import shutil
import tarfile
import urllib.request

REPO = "news-production-app/news-voice-packs"
REVISION = "6a6a975"
PACK = "ru-f"
BASE = f"https://huggingface.co/{REPO}/resolve/{REVISION}/{PACK}"
OUT = pathlib.Path("build/sveta-ru")
ARCHIVE = pathlib.Path("build/voice-ru-sveta.tar.bz2")


def fetch(url: str, target: pathlib.Path):
    target.parent.mkdir(parents=True, exist_ok=True)
    request = urllib.request.Request(url, headers={"User-Agent": "Geckotouch-Randomizer/0.3.8-prototype"})
    with urllib.request.urlopen(request, timeout=180) as response, target.open("wb") as stream:
        shutil.copyfileobj(response, stream)


def sha256(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    manifest_path = OUT / "manifest.json"
    fetch(f"{BASE}/manifest.json", manifest_path)
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    if manifest.get("lang") != "ru" or manifest.get("kind") != "kokoro":
        raise RuntimeError("Unexpected Sveta pack manifest")

    for item in manifest["files"]:
        name = item["name"]
        compressed = bool(item.get("gzip", False))
        download_name = name + ".gz" if compressed else name
        downloaded = OUT / download_name
        fetch(f"{BASE}/{download_name}", downloaded)
        if downloaded.stat().st_size != int(item["size"]):
            raise RuntimeError(f"Size mismatch for {download_name}")
        if sha256(downloaded) != item["sha256"]:
            raise RuntimeError(f"SHA-256 mismatch for {download_name}")
        if compressed:
            unpacked = OUT / name
            with gzip.open(downloaded, "rb") as src, unpacked.open("wb") as dst:
                shutil.copyfileobj(src, dst)
            downloaded.unlink()
        print(f"Verified {name}")

    ARCHIVE.parent.mkdir(parents=True, exist_ok=True)
    with tarfile.open(ARCHIVE, "w:bz2") as archive:
        for path in sorted(OUT.iterdir()):
            archive.add(path, arcname=path.name)
    print(f"Created {ARCHIVE} ({ARCHIVE.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
