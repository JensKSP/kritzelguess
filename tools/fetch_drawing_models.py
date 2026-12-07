#!/usr/bin/env python3
"""Download pinned model snapshots for the offline drawing comparison into build/.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import concurrent.futures
import hashlib
import json
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODELS = {
    "sketchclip": (
        "Hmrishav/SketchCLIP",
        "da199c1c3094d4b7d5935cd3e8e98d4db86e236e",
        ("SketchCLIP.pth",),
    ),
    "vitamin": (
        "jienengchen/ViTamin-S",
        "a33161305bb0c4154173fdb306de6a224440f616",
        (
            "config.json",
            "configuration_vitamin.py",
            "model.py",
            "preprocessor_config.json",
            "pytorch_model.bin",
            "timm_model.py",
            "vitamin.py",
        ),
    ),
    "siglip2": (
        "google/siglip2-base-patch16-224",
        "75de2d55ec2d0b4efc50b3e9ad70dba96a7b2fa2",
        (
            "config.json",
            "model.safetensors",
            "preprocessor_config.json",
            "special_tokens_map.json",
            "tokenizer.json",
            "tokenizer.model",
            "tokenizer_config.json",
        ),
    ),
}
SKETCH_SOURCE_REVISION = "3495bb91f9300ff488dd11ee24f6dec4a446bb4b"
BACKBONE_SHA256 = "5806e77cd80f8b59890b7e101eabd078d9fb84e6937f9e85e4ecb61988df416f"


def download(item):
    destination, url = item
    destination.parent.mkdir(parents=True, exist_ok=True)
    if not destination.exists():
        temporary = destination.with_suffix(destination.suffix + ".download")
        with urllib.request.urlopen(url, timeout=120) as source, temporary.open("wb") as target:
            while block := source.read(1024 * 1024):
                target.write(block)
        temporary.replace(destination)
    print(destination, destination.stat().st_size, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--models", nargs="+", choices=MODELS, default=list(MODELS))
    parser.add_argument("--work-dir", type=Path, default=ROOT / "build/model-comparison")
    args = parser.parse_args()
    jobs = []
    for model in args.models:
        repo, revision, files = MODELS[model]
        folder = args.work_dir / model
        folder.mkdir(parents=True, exist_ok=True)
        (folder / "source.json").write_text(
            json.dumps({"repository": repo, "revision": revision}, indent=2) + "\n"
        )
        jobs.extend(
            (folder / name, f"https://huggingface.co/{repo}/resolve/{revision}/{name}")
            for name in files
        )
        if model == "sketchclip":
            upstream = {
                "repository": "hmrishavbandy/SketchCLIP",
                "revision": SKETCH_SOURCE_REVISION,
            }
            (folder / "upstream.json").write_text(json.dumps(upstream, indent=2) + "\n")
            files = ["app.py", "helper.py", "category_list.py", "environment.yml", "LICENSE"]
            files.extend(
                "clip_sp/" + name
                for name in (
                    "__init__.py",
                    "clip.py",
                    "model.py",
                    "simple_tokenizer.py",
                    "bpe_simple_vocab_16e6.txt.gz",
                )
            )
            jobs.extend(
                (
                    folder / "upstream" / name,
                    f"https://raw.githubusercontent.com/{upstream['repository']}/{SKETCH_SOURCE_REVISION}/{name}",
                )
                for name in files
            )
            jobs.append(
                (
                    folder / "ViT-B-16.pt",
                    f"https://openaipublic.azureedge.net/clip/models/{BACKBONE_SHA256}/ViT-B-16.pt",
                )
            )
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(download, jobs))
    if "sketchclip" in args.models:
        with (args.work_dir / "sketchclip/ViT-B-16.pt").open("rb") as source:
            assert hashlib.file_digest(source, "sha256").hexdigest() == BACKBONE_SHA256


if __name__ == "__main__":
    main()
