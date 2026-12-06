#!/usr/bin/env python3
"""Fetch candidate vectors, then pack the selections made by the Android curator.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import concurrent.futures
import gzip
import json
from pathlib import Path
import struct
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "KritzelGuess/src/main/assets"
WORK = ROOT / "build/doodle-examples"
SOURCE = "https://storage.googleapis.com/quickdraw_dataset/full/simplified/"
MODELS = {"QUICK_DRAW_100": 1, "QUICK_DRAW_200": 2, "QUICK_DRAW_345": 4}


def fetch(count):
    WORK.mkdir(parents=True, exist_ok=True)
    cache = WORK / "candidates"
    cache.mkdir(exist_ok=True)
    labels = (ASSETS / "ml/quickdraw-345-labels.txt").read_text().splitlines()

    def category(label):
        path = cache / f"{label}.json"
        if path.exists():
            samples = json.loads(path.read_text())
            if len(samples) >= count:
                return label.lower(), samples[:count]
        url = SOURCE + urllib.parse.quote(label) + ".ndjson"
        # Stream only the small prefix needed for this category, never its entire dataset.
        samples = []
        with urllib.request.urlopen(url, timeout=60) as response:
            for line in response:
                record = json.loads(line)
                if record["recognized"] and all(stroke[0] for stroke in record["drawing"]):
                    samples.append({"key_id": record["key_id"], "drawing": record["drawing"]})
                if len(samples) == count:
                    break
        path.write_text(json.dumps(samples, separators=(",", ":")))
        return label.lower(), samples

    candidates = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        for label, samples in pool.map(category, labels):
            candidates[label] = samples
            if len(candidates) % 50 == 0:
                print(f"Downloaded {len(candidates)}/{len(labels)} categories", flush=True)
    output = WORK / "candidates.json.gz"
    output.write_bytes(gzip.compress(json.dumps(candidates, separators=(",", ":")).encode(), mtime=0))
    print(f"{output}: {output.stat().st_size:,} bytes", flush=True)


def pack(selection_path):
    selected = json.loads(selection_path.read_text())
    candidates = json.loads(gzip.decompress((WORK / "candidates.json.gz").read_bytes()))
    records = {}
    for model, entries in selected.items():
        assert model in MODELS
        expected = {100: 100, 200: 200, 345: 345}[int(model.rsplit("_", 1)[1])]
        assert len(entries) == expected, f"Incomplete {model}: {len(entries)}/{expected}"
        for label, result in entries.items():
            key = (label, result["key_id"])
            if key not in records:
                sample = next(s for s in candidates[label] if s["key_id"] == result["key_id"])
                records[key] = {"models": 0, "drawing": sample["drawing"]}
            records[key]["models"] |= MODELS[model]
    data = bytearray(b"TDE1" + struct.pack(">H", len(records)))
    for (label, _), record in sorted(records.items()):
        encoded = label.encode("ascii")
        data.extend(struct.pack(">H", len(encoded)) + encoded)
        data.extend(struct.pack(">BH", record["models"], len(record["drawing"])))
        for xs, ys in record["drawing"]:
            assert len(xs) == len(ys) and xs
            data.extend(struct.pack(">H", len(xs)))
            data.extend(bytes(v for xy in zip(xs, ys) for v in xy))
    output = ASSETS / "examples/doodles.bin"
    output.parent.mkdir(exist_ok=True)
    # Android's asset packager compresses this in the APK and transparently reads it.
    output.write_bytes(data)
    assert output.stat().st_size <= 200 * 1024, "Example asset exceeds the 200 KiB budget"
    provenance = ROOT / "datasets/doodle-examples-selection.json"
    provenance.parent.mkdir(exist_ok=True)
    provenance.write_text(json.dumps(selected, sort_keys=True, indent=2) + "\n")
    print(f"{len(records)} unique drawings, {output.stat().st_size:,} bytes before APK compression")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    download = commands.add_parser("fetch")
    download.add_argument("--count", type=int, default=80)
    bundle = commands.add_parser("pack")
    bundle.add_argument("selection", type=Path)
    args = parser.parse_args()
    if args.command == "fetch":
        fetch(args.count)
    else:
        pack(args.selection)


if __name__ == "__main__":
    main()
