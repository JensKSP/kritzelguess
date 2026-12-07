#!/usr/bin/env python3
"""Compare local reference models with identical doodles and 500 candidate labels.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT

Model snapshots and pinned upstream sources are expected under build/model-comparison.
Run one model per process: python tools/compare_drawing_models.py --model sketchclip
Reports distinguish author-reference preprocessing from diagnostic variants.
"""

import argparse
import hashlib
import importlib.metadata
import json
import time
from pathlib import Path

import evaluate_tinyclip as trial
import numpy as np
import torch
from drawing_model_adapters import create_adapter, unit
from PIL import ImageOps


def metrics(predictions, target_ids, candidate_count):
    ranking = np.argsort(-predictions, axis=1)
    targets = np.asarray(target_ids)
    return {
        "samples": len(targets),
        "candidate_categories": candidate_count,
        "top1_correct": int(np.count_nonzero(ranking[:, 0] == targets)),
        "top3_correct": int(np.count_nonzero(np.any(ranking[:, :3] == targets[:, None], axis=1))),
        "top1_accuracy": float(np.mean(ranking[:, 0] == targets)),
        "tested_categories": len(set(target_ids)),
    }


def text_matrix(adapter, names, template):
    vectors = []
    for start in range(0, len(names), 32):
        vectors.append(
            adapter.encode_texts([template.format(name) for name in names[start : start + 32]])
        )
    return torch.cat(vectors)


def write_report(path, report):
    temporary = path.with_suffix(".json.tmp")
    temporary.write_text(json.dumps(report, indent=2) + "\n")
    temporary.replace(path)


def files_hashes(folder):
    paths = [p for p in folder.iterdir() if p.suffix in (".pt", ".pth", ".bin", ".safetensors")]
    result = {}
    for path in paths:
        with path.open("rb") as source:
            result[path.name] = {
                "bytes": path.stat().st_size,
                "sha256": hashlib.file_digest(source, "sha256").hexdigest(),
            }
    return result


def run(args):
    torch.set_num_threads(args.threads)
    torch.set_num_interop_threads(1)
    torch.manual_seed(args.seed)
    names, _ = trial.labels()
    source_file = trial.ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json"
    records = json.loads(source_file.read_text())
    if args.balanced:
        by_label = {}
        for item in records:
            by_label.setdefault(item["label"], item)
        records = list(by_label.values())
    records = records[: args.limit]
    folder = args.work_dir / args.model
    output = folder / f"report-{args.variant}{'-balanced' if args.balanced else ''}.json"
    started = time.perf_counter()
    adapter = create_adapter(args.model, folder, names, args.seed)
    print(args.model, "loaded in", round(time.perf_counter() - started, 2), "seconds", flush=True)
    images = [trial.render_image(item) for item in records]
    if args.variant == "inverted":
        images = [ImageOps.invert(image) for image in images]
    pixels = adapter.images(images)
    if args.variant == "clip_normalized":
        assert args.model == "sketchclip", (
            "Only SketchCLIP omits CLIP normalization in its reference app"
        )
        mean = torch.tensor([0.48145466, 0.4578275, 0.40821073])[None, :, None, None]
        std = torch.tensor([0.26862954, 0.26130258, 0.27577711])[None, :, None, None]
        pixels = (pixels - mean) / std
    report = {
        "model": args.model,
        "source": json.loads((folder / "source.json").read_text()),
        "weights": files_hashes(folder),
        "threads": args.threads,
        "seed": args.seed,
        "variant": args.variant,
        "balanced_diagnostic": args.balanced,
        "sample_file_sha256": hashlib.sha256(source_file.read_bytes()).hexdigest(),
        "candidate_labels": names,
        "loading": adapter.load_info,
        "compatibility_patches": getattr(adapter, "compatibility_patches", []),
        "input": {
            "shape": list(pixels.shape),
            "dtype": str(pixels.dtype),
            "minimum": float(pixels.min()),
            "maximum": float(pixels.max()),
        },
        "image_parameters": adapter.image_parameters(),
        "image_parameter_bytes_fp16_estimate": adapter.image_parameters() * 2,
        "dependencies": {
            key: importlib.metadata.version(key)
            for key in ("torch", "torchvision", "transformers", "timm", "open_clip_torch")
        },
        "limits": [
            "Only 12 existing QuickDraw categories are covered by the 60 samples.",
            "Additional 155 candidate categories have no positive test examples here.",
            "Desktop CPU timings are not Android timings; model files are not Android exports.",
            "Training overlap with these public QuickDraw samples cannot be excluded.",
        ],
        "predictions": [],
    }
    if args.model == "sketchclip":
        report["upstream"] = json.loads((folder / "upstream.json").read_text())
        report["cpu_cuda_placement_replacements"] = adapter.cuda_replacements
        report["visual_context_in_checkpoint"] = adapter.has_checkpointed_visual_context
        report["limits"].append(
            "Upstream's shallow visual context is random and absent from its checkpoint; seed is fixed."
        )
    with torch.inference_mode():
        validation = adapter.validate(pixels[:1])
        report["reference_validation"] = validation
        print("Reference validation:", validation, flush=True)
        for key, error in validation.items():
            if key.endswith("_error"):
                assert error < 1e-4, validation
        if "reference_top5_agrees" in validation:
            assert validation["reference_top5_agrees"]
        if args.model == "sketchclip":
            methods = {"author_reference": None}
        else:
            author = text_matrix(adapter, names, adapter.default_template)
            variants = [text_matrix(adapter, names, template) for template in trial.PROMPTS]
            methods = {
                "author_reference": author,
                "drawing_ensemble": unit(torch.stack(variants).mean(dim=0)),
            }
            report["author_text_template"] = adapter.default_template
            report["drawing_text_templates"] = trial.PROMPTS
            for name, matrix in methods.items():
                np.save(folder / f"text-{name}.npy", matrix.numpy())
        elapsed, results = [], {key: [] for key in methods}
        for index, (record, image) in enumerate(zip(records, pixels)):
            tick = time.perf_counter()
            if args.model == "sketchclip":
                scores = {"author_reference": adapter.scores(image[None]).numpy()[0]}
            else:
                embedding = adapter.encode_images(image[None])
                scores = {key: (embedding @ matrix.T).numpy()[0] for key, matrix in methods.items()}
            elapsed.append((time.perf_counter() - tick) * 1000)
            target = names.index(record["label"].lower().replace("_", " "))
            prediction = {
                "target": record["label"],
                "key_id": record["key_id"],
                "latency_ms": elapsed[-1],
            }
            for key, values in scores.items():
                assert values.shape == (len(names),) and np.isfinite(values).all()
                results[key].append(values)
                order = np.argsort(-values)
                prediction[key] = {
                    "guesses": [names[i] for i in order[:3]],
                    "target_rank": int(np.flatnonzero(order == target)[0]) + 1,
                }
            report["predictions"].append(prediction)
            write_report(output, report)
            if (index + 1) % 5 == 0 or index + 1 == len(records):
                print(
                    args.model,
                    f"{index + 1}/{len(records)}",
                    "target:",
                    record["label"],
                    "top:",
                    prediction["author_reference"]["guesses"][0],
                    flush=True,
                )
        target_ids = [names.index(item["label"]) for item in records]
        report["metrics"] = {
            key: metrics(np.asarray(values), target_ids, len(names))
            for key, values in results.items()
        }
        report["cpu_latency_ms"] = {
            "median": float(np.median(elapsed)),
            "p95": float(np.percentile(elapsed, 95)),
        }
        report["complete"] = True
        write_report(output, report)
        print(
            json.dumps(
                {key: report[key] for key in ("metrics", "cpu_latency_ms", "image_parameters")},
                indent=2,
            ),
            flush=True,
        )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", choices=("sketchclip", "vitamin", "siglip2"), required=True)
    parser.add_argument("--work-dir", type=Path, default=trial.ROOT / "build/model-comparison")
    parser.add_argument("--limit", type=int, default=60)
    parser.add_argument("--threads", type=int, default=8)
    parser.add_argument("--seed", type=int, default=1)
    parser.add_argument(
        "--variant", choices=("reference", "inverted", "clip_normalized"), default="reference"
    )
    parser.add_argument(
        "--balanced", action="store_true", help="One example per class for diagnostic probes"
    )
    run(parser.parse_args())


if __name__ == "__main__":
    main()
