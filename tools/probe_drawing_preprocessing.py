#!/usr/bin/env python3
"""Probe rasterization choices separately from each model's required input processor.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import json

import evaluate_tinyclip as trial
import numpy as np
from PIL import ImageOps
from transformers import CLIPImageProcessor, SiglipImageProcessor


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", choices=("vitamin", "siglip2"), default="vitamin")
    args = parser.parse_args()
    folder = trial.ROOT / "build/model-comparison" / args.model
    reference = json.loads((folder / "report-reference.json").read_text())
    names, _ = trial.labels()
    assert reference["complete"] and reference["candidate_labels"] == names
    records = json.loads(
        (
            trial.ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json"
        ).read_text()
    )
    processor_type = CLIPImageProcessor if args.model == "vitamin" else SiglipImageProcessor
    processor = processor_type.from_pretrained(folder, local_files_only=True)
    encoder = trial.session(folder / "vision.onnx")
    texts = np.load(folder / "text-drawing_ensemble.npy")
    target_ids = np.asarray([names.index(row["label"]) for row in records])
    # Native resolution and normalization stay fixed; only rendering is varied.
    recipes = [
        {"padding": padding, "stroke_fraction": width, "raw_canvas": False, "inverted": False}
        for padding in (0.0, 0.1, 0.2)
        for width in (0.005, 0.01, 0.02, 0.04)
    ]
    recipes.extend(
        {"padding": 0.1, "stroke_fraction": 0.02, "raw_canvas": raw, "inverted": inverted}
        for raw, inverted in ((True, False), (False, True))
    )
    results = []
    for recipe in recipes:
        vectors = []
        for row in records:
            image = trial.render_image(row, **{k: v for k, v in recipe.items() if k != "inverted"})
            if recipe["inverted"]:
                image = ImageOps.invert(image)
            pixels = processor(images=image, return_tensors="np")["pixel_values"]
            vectors.append(encoder.run(None, {"pixel_values": pixels})[0][0])
        order = np.argsort(-(np.asarray(vectors) @ texts.T), axis=1)
        result = {
            **recipe,
            "top1_correct": int(np.count_nonzero(order[:, 0] == target_ids)),
            "top3_correct": int(
                np.count_nonzero(np.any(order[:, :3] == target_ids[:, None], axis=1))
            ),
        }
        results.append(result)
        print(result, flush=True)
    report = {
        "model": args.model,
        "samples": len(records),
        "tested_categories": len(set(target_ids.tolist())),
        "candidate_count": len(names),
        "source": reference["source"],
        "results": results,
        "limits": [
            "Diagnostic tuning on a small reused cohort; choosing its best recipe needs independent validation.",
            "The models' official input processing stays unchanged; no app assets were modified.",
            "Rendering parameters are exploratory, not author-specified requirements.",
        ],
    }
    (folder / "preprocessing-probe.json").write_text(json.dumps(report, indent=2) + "\n")


if __name__ == "__main__":
    main()
