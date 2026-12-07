#!/usr/bin/env python3
"""Screen known QuickDraw categories with separate selection and validation drawings.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import gzip
import hashlib
import json
import time
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

import evaluate_tinyclip as trial
import numpy as np
from transformers import CLIPImageProcessor


def export_device_catalog(path):
    report = json.loads(path.read_text())
    assert report["complete"] and report["model"] == "Sketchformer 345"
    assert report["candidate_count"] == len(report["categories"]) == 345
    model_path = trial.ROOT / "KritzelGuess/src/main/assets/ml/sketchformer-345.tflite"
    model_sha = hashlib.sha256(model_path.read_bytes()).hexdigest()
    apk = trial.ROOT / "KritzelGuess/build/outputs/apk/debug/KritzelGuess-debug.apk"
    with ZipFile(apk) as archive:
        assert (
            hashlib.sha256(archive.read("assets/ml/sketchformer-345.tflite")).hexdigest()
            == model_sha
        )
    selected = report["selected_labels"]
    categories = {
        label: {key: value for key, value in row.items() if key != "samples"}
        for label, row in report["categories"].items()
    }
    actual = [label for label, row in categories.items() if row["provisionally_accepted"]]
    assert selected == actual and len(selected) == report["selected_count"]
    output = {
        "generated_by": "tools/curate_drawing_catalog.py --device-report",
        "status": "provisional research catalogue; not installed as game catalogue",
        "model": report["model"],
        "model_sha256": model_sha,
        "device": report["device"],
        "candidate_data_sha256": report["candidate_data_sha256"],
        "source_report_sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
        "samples_per_split": report["samples_per_split"],
        "minimum_correct_per_split": report["minimum_correct_per_split"],
        "total_samples": report["total_samples"],
        "top1_correct": report["top1_correct"],
        "top3_correct": report["top3_correct"],
        "selected_count": len(selected),
        "latency_ms": report["latency_ms"],
        "limits": report["limits"]
        + ["Complete source-recognized drawings; incomplete player sketches are untested."],
        "categories": categories,
    }
    datasets = trial.ROOT / "datasets"
    (datasets / "sketchformer-catalog-review.json").write_text(json.dumps(output, indent=2) + "\n")
    header = "# Generated provisional selection, not the active game catalogue.\n# Model contract and counts: sketchformer-catalog-review.json\n"
    (datasets / "sketchformer-provisional-labels.txt").write_text(
        header + "\n".join(selected) + "\n"
    )
    print(f"Exported {len(selected)} provisional labels and 345 category scores to datasets/")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--per-split", type=int, default=10)
    parser.add_argument("--minimum-correct", type=int, default=8)
    parser.add_argument("--candidate-set", choices=("known", "all"), default="known")
    parser.add_argument("--reuse-embeddings", action="store_true")
    parser.add_argument(
        "--device-report", type=Path, help="Export a completed Android Sketchformer review"
    )
    args = parser.parse_args()
    if args.device_report:
        export_device_catalog(args.device_report)
        return
    if not 1 <= args.minimum_correct <= args.per_split:
        parser.error("minimum-correct must be within the split size")
    folder = trial.ROOT / "build/model-comparison/vitamin"
    output = folder / "catalog"
    output.mkdir(exist_ok=True)
    names, original_count = trial.labels()
    reference = json.loads((folder / "report-reference.json").read_text())
    assert reference["complete"] and reference["candidate_labels"] == names
    texts = np.load(folder / "text-drawing_ensemble.npy")
    known = names[:original_count]
    if args.candidate_set == "known":
        names = known
        texts = texts[:original_count]
    candidates_file = trial.ROOT / "build/doodle-examples/candidates.json.gz"
    candidates = json.loads(gzip.decompress(candidates_file.read_bytes()))
    assert set(known) == set(candidates)
    candidate_hash = hashlib.sha256(candidates_file.read_bytes()).hexdigest()
    cached = None
    if args.reuse_embeddings:
        previous = json.loads((output / "report.json").read_text())
        assert previous["complete"] and previous["candidate_data_sha256"] == candidate_hash
        assert previous["weights"] == reference["weights"]
        cached = np.load(output / "image-embeddings.npy")
        assert cached.shape == (len(known) * args.per_split * 2, texts.shape[1])
    else:
        processor = CLIPImageProcessor.from_pretrained(folder, local_files_only=True)
        encoder = trial.session(folder / "vision_fp16.onnx")
    report = {
        "model": "vitamin",
        "source": reference["source"],
        "weights": reference["weights"],
        "candidate_labels": names,
        "candidate_data_sha256": candidate_hash,
        "candidate_set": args.candidate_set,
        "samples_per_split": args.per_split,
        "minimum_correct_per_split": args.minimum_correct,
        "selection_rule": "First-choice correct at least minimum-correct in EACH split against the declared candidate list",
        "limits": [
            "Exploratory screening, not an independent final accuracy test or calibrated acceptance policy.",
            "Public QuickDraw samples may overlap model pretraining.",
            "Source prefix contains only drawings marked recognized; real-player drawings can be harder.",
            "No positive examples for the additional 155 labels; none can enter the catalogue here.",
            "One author and country may occur repeatedly; this is not an author-disjoint split.",
            "The app catalogue is unchanged; exported lists are provisional research artifacts.",
        ],
        "categories": {},
    }
    selected, all_predictions, all_embeddings = [], [], []
    started = time.monotonic()
    for category_index, label in enumerate(known):
        records = candidates[label][: args.per_split * 2]
        assert len(records) == args.per_split * 2
        keys = [str(row["key_id"]) for row in records]
        assert len(set(keys)) == len(keys)
        rows, embeddings = [], []
        for index, record in enumerate(records):
            if cached is None:
                pixels = processor(images=trial.render_image(record), return_tensors="np")[
                    "pixel_values"
                ]
                embedding = encoder.run(None, {"pixel_values": pixels})[0][0]
            else:
                embedding = cached[category_index * args.per_split * 2 + index]
            embeddings.append(embedding)
            ranking = np.argsort(-(embedding @ texts.T))
            rows.append(
                {
                    "key_id": keys[index],
                    "split": "selection" if index < args.per_split else "validation",
                    "target_rank": int(np.flatnonzero(ranking == names.index(label))[0]) + 1,
                    "guesses": [names[i] for i in ranking[:3]],
                }
            )
        split_counts = {}
        for split in ("selection", "validation"):
            split_rows = [row for row in rows if row["split"] == split]
            split_counts[split] = {
                "top1_correct": sum(row["target_rank"] == 1 for row in split_rows),
                "top3_correct": sum(row["target_rank"] <= 3 for row in split_rows),
                "confused_with": dict(
                    Counter(row["guesses"][0] for row in split_rows if row["target_rank"] != 1)
                ),
            }
        passed = all(row["top1_correct"] >= args.minimum_correct for row in split_counts.values())
        if passed:
            selected.append(label)
        report["categories"][label] = {
            **split_counts,
            "provisionally_accepted": passed,
            "samples": rows,
        }
        all_predictions.extend({"target": label, **row} for row in rows)
        all_embeddings.extend(embeddings)
        if len(report["categories"]) % 10 == 0:
            print(
                f"{len(report['categories'])}/345 categories, {len(selected)} provisional, {time.monotonic() - started:.1f}s",
                flush=True,
            )
    report["complete"] = True
    report["selected_labels"] = selected
    report["selected_count"] = len(selected)
    report["total_samples"] = len(all_predictions)
    report["top1_correct_all_candidates"] = sum(row["target_rank"] == 1 for row in all_predictions)
    report["top3_correct_all_candidates"] = sum(row["target_rank"] <= 3 for row in all_predictions)
    if cached is None:
        np.save(output / "image-embeddings.npy", np.asarray(all_embeddings))
        (output / "report.json").write_text(json.dumps(report, indent=2) + "\n")
    (output / f"predictions-{args.candidate_set}.json").write_text(
        json.dumps(all_predictions, indent=2) + "\n"
    )
    (output / f"report-{args.candidate_set}.json").write_text(json.dumps(report, indent=2) + "\n")
    (output / f"provisional-labels-{args.candidate_set}.txt").write_text("\n".join(selected) + "\n")
    print(
        json.dumps(
            {
                key: report[key]
                for key in (
                    "selected_count",
                    "total_samples",
                    "top1_correct_all_candidates",
                    "top3_correct_all_candidates",
                )
            },
            indent=2,
        )
    )


if __name__ == "__main__":
    main()
