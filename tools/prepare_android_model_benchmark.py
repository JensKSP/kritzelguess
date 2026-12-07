#!/usr/bin/env python3
"""Prepare reproducible phone benchmark inputs without changing Android game assets.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import hashlib
import json

import evaluate_tinyclip as trial
import numpy as np
from transformers import CLIPImageProcessor, SiglipImageProcessor


def sha256(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", choices=("vitamin", "siglip2"), default="vitamin")
    args = parser.parse_args()
    folder = trial.ROOT / "build/model-comparison" / args.model
    output = trial.ROOT / "build/model-comparison/android" / args.model
    output.mkdir(parents=True, exist_ok=True)
    names, _ = trial.labels()
    reference = json.loads((folder / "report-reference.json").read_text())
    assert reference["complete"] and reference["candidate_labels"] == names
    sample_file = trial.ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json"
    records = json.loads(sample_file.read_text())
    assert len(records) == len(reference["predictions"]) == 60
    processor_class = CLIPImageProcessor if args.model == "vitamin" else SiglipImageProcessor
    processor = processor_class.from_pretrained(folder, local_files_only=True)
    encoder = trial.session(folder / "vision.onnx")
    embeddings, samples = [], []
    for index, (record, prediction) in enumerate(zip(records, reference["predictions"])):
        assert str(record["key_id"]) == str(prediction["key_id"])
        image = trial.render_image(record)
        png = f"sample-{index:02}.png"
        image.save(output / png)
        pixels = processor(images=image, return_tensors="np")["pixel_values"]
        embeddings.append(encoder.run(None, {"pixel_values": pixels})[0][0])
        if index == 0:
            pixels.astype("<f4").tofile(output / f"{args.model}-pixels.bin")
        samples.append(
            {
                "png": png,
                "png_sha256": sha256(output / png),
                "key_id": str(record["key_id"]),
                "target": record["label"],
                "host_guesses": prediction["drawing_ensemble"]["guesses"],
            }
        )
    texts = np.load(folder / "text-drawing_ensemble.npy")
    assert texts.shape == (len(names), len(embeddings[0]))
    texts.astype("<f4").tofile(output / f"{args.model}-texts.bin")
    np.asarray(embeddings, dtype="<f4").tofile(output / f"{args.model}-embeddings.bin")
    manifest = {
        "source": reference["source"],
        "sample_file_sha256": sha256(sample_file),
        "model_sha256": {
            name: sha256(folder / name) for name in ("vision.onnx", "vision_fp16.onnx")
        },
        "text_cache_sha256": sha256(folder / "text-drawing_ensemble.npy"),
        "labels": names,
        "embedding_dimension": texts.shape[1],
        "samples": samples,
    }
    (output / f"{args.model}-data.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print(output)


if __name__ == "__main__":
    main()
