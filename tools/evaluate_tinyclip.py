#!/usr/bin/env python3
"""Evaluate TinyCLIP offline and measure a vision-only deployment, without changing Android assets.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT

Dependencies: numpy, onnx, onnxruntime, Pillow, tokenizers.
Run: python tools/evaluate_tinyclip.py --export-fp16
Downloads and generated results stay in the ignored build/tinyclip directory.
"""

import argparse
import hashlib
import importlib.metadata
import json
import time
import urllib.request
from pathlib import Path

import numpy as np
import onnx
import onnxruntime as ort
from PIL import Image, ImageDraw
from tokenizers import Tokenizer

ROOT = Path(__file__).resolve().parents[1]
MODEL_REPO = "onnx-community/TinyCLIP-ViT-8M-16-Text-3M-YFCC15M-ONNX"
MODEL_REVISION = "9463a9c508a344c837ffefe9d724f3827bf2dc79"
PROMPTS = ("a sketch of a {}", "a drawing of a {}", "a doodle of a {}")
ort.disable_telemetry_events()


def download(work):
    files = ("onnx/model.onnx", "preprocessor_config.json", "tokenizer.json", "config.json")
    for filename in files:
        path = work / Path(filename).name
        if not path.exists():
            url = f"https://huggingface.co/{MODEL_REPO}/resolve/{MODEL_REVISION}/{filename}"
            temporary = path.with_suffix(path.suffix + ".download")
            with urllib.request.urlopen(url, timeout=60) as source, temporary.open("wb") as target:
                while block := source.read(1024 * 1024):
                    target.write(block)
            temporary.replace(path)


def session(path):
    options = ort.SessionOptions()
    options.intra_op_num_threads = 4
    options.inter_op_num_threads = 1
    return ort.InferenceSession(str(path), sess_options=options, providers=["CPUExecutionProvider"])


def split_model(work):
    contracts = {
        "vision": (["pixel_values"], ["image_embeds"]),
        "text": (["input_ids", "attention_mask"], ["text_embeds"]),
    }
    for component, (inputs, outputs) in contracts.items():
        destination = work / f"{component}.onnx"
        if not destination.exists():
            onnx.utils.extract_model(str(work / "model.onnx"), str(destination), inputs, outputs)
    print("Extracted vision and text encoders", flush=True)


def labels():
    original = (
        (ROOT / "datasets/expansion-pilot/archive/legacy-labels/quickdraw-345-labels.txt")
        .read_text()
        .lower()
        .splitlines()
    )
    extras = (ROOT / "datasets/tinyclip-extra-labels.txt").read_text().splitlines()
    all_labels = original + [line for line in extras if line and not line.startswith("#")]
    assert len(all_labels) == len(set(all_labels)) == 500
    return all_labels, len(original)


def text_embeddings(work, names):
    tokenizer = Tokenizer.from_file(str(work / "tokenizer.json"))
    tokenizer.enable_truncation(max_length=77)
    tokenizer.enable_padding(length=77, pad_id=49407, pad_token="<|endoftext|>")
    encoder = session(work / "text.onnx")
    vectors = []
    for prompt in PROMPTS:
        batches = []
        for start in range(0, len(names), 32):
            encoded = tokenizer.encode_batch(
                [prompt.format(name) for name in names[start : start + 32]]
            )
            feed = {
                "input_ids": np.asarray([item.ids for item in encoded], dtype=np.int64),
                "attention_mask": np.asarray(
                    [item.attention_mask for item in encoded], dtype=np.int64
                ),
            }
            batches.append(encoder.run(None, feed)[0])
        vectors.append(np.concatenate(batches))
    result = np.mean(vectors, axis=0)
    result /= np.linalg.norm(result, axis=1, keepdims=True)
    np.save(work / "label_embeddings.npy", result)
    (work / "labels.json").write_text(json.dumps(names, indent=2) + "\n")
    print(f"Precomputed {len(names)} label embeddings ({result.nbytes:,} bytes)", flush=True)
    return result


def render_image(record, size=224, padding=0.1, stroke_fraction=0.02, raw_canvas=False):
    # Crop vector ink, preserve aspect ratio, add 10% padding, and antialias black ink on white.
    strokes = record["drawing"]
    points = [(x, y) for stroke in strokes for x, y in zip(stroke[0], stroke[1])]
    xs, ys = zip(*points)
    span = max(max(xs) - min(xs), max(ys) - min(ys), 1)
    center_x, center_y = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    if raw_canvas:
        span, center_x, center_y = 256, 128, 128
    scale = size * 4 / (span * (1 + 2 * padding))
    image = Image.new("RGB", (size * 4, size * 4), "white")
    pen = ImageDraw.Draw(image)
    width = max(1, round(size * 4 * stroke_fraction))
    for stroke in strokes:
        path = [
            ((x - center_x) * scale + size * 2, (y - center_y) * scale + size * 2)
            for x, y in zip(stroke[0], stroke[1])
        ]
        if len(path) > 1:
            pen.line(path, fill="black", width=width, joint="curve")
        for x, y in path:
            radius = width / 2
            pen.ellipse((x - radius, y - radius, x + radius, y + radius), fill="black")
    return image.resize((size, size), Image.Resampling.BICUBIC)


def normalize_image(image, processor):
    assert image.mode == "RGB" and image.size == (224, 224)
    pixels = np.asarray(image).astype(np.float32) * processor["rescale_factor"]
    mean = np.asarray(processor["image_mean"], dtype=np.float32)
    std = np.asarray(processor["image_std"], dtype=np.float32)
    return np.transpose((pixels - mean) / std, (2, 0, 1))[None].astype(np.float32)


def render(record, processor):
    return normalize_image(render_image(record, size=processor["crop_size"]["height"]), processor)


def evaluate(encoder, samples, pixels, embeddings, names, original_count):
    elapsed, outputs = [], []
    encoder.run(None, {"pixel_values": pixels[0]})  # Warm up outside timings.
    for image in pixels:
        started = time.perf_counter()
        outputs.append(encoder.run(None, {"pixel_values": image})[0][0])
        elapsed.append((time.perf_counter() - started) * 1000)
    outputs = np.asarray(outputs)
    similarities = outputs @ embeddings.T
    ranking = np.argsort(-similarities, axis=1)
    targets = np.asarray([names.index(item["label"].lower().replace("_", " ")) for item in samples])
    top1 = ranking[:, 0] == targets
    subset_top1 = np.argmax(similarities[:, :original_count], axis=1) == targets
    top3 = np.any(ranking[:, :3] == targets[:, None], axis=1)
    return {
        "samples": len(samples),
        "tested_categories": len(set(targets.tolist())),
        "candidate_categories": len(names),
        "top1_correct": int(top1.sum()),
        "top3_correct": int(top3.sum()),
        "top1_accuracy": float(top1.mean()),
        "top3_accuracy": float(top3.mean()),
        "top1_accuracy_345_candidates": float(subset_top1.mean()),
        "host_cpu_latency_ms_median": float(np.median(elapsed)),
        "host_cpu_latency_ms_p95": float(np.percentile(elapsed, 95)),
        "predictions": [
            {
                "target": sample["label"],
                "key_id": sample["key_id"],
                "guesses": [names[index] for index in order[:3]],
            }
            for sample, order in zip(samples, ranking)
        ],
    }, outputs


def verify_split(work, pixel_values):
    tokenizer = Tokenizer.from_file(str(work / "tokenizer.json"))
    encoded = tokenizer.encode("a sketch of a house")
    text_inputs = {
        "input_ids": np.asarray([encoded.ids], dtype=np.int64),
        "attention_mask": np.asarray([encoded.attention_mask], dtype=np.int64),
    }
    full = session(work / "model.onnx")
    values = full.run(None, {**text_inputs, "pixel_values": pixel_values})
    expected = dict(zip([output.name for output in full.get_outputs()], values))
    vision = session(work / "vision.onnx").run(None, {"pixel_values": pixel_values})[0]
    text = session(work / "text.onnx").run(None, text_inputs)[0]
    errors = {
        "vision_maximum_error": float(np.max(np.abs(vision - expected["image_embeds"]))),
        "text_maximum_error": float(np.max(np.abs(text - expected["text_embeds"]))),
    }
    assert max(errors.values()) < 1e-5, f"Extracted encoders disagree with original ONNX: {errors}"
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--work-dir", type=Path, default=ROOT / "build/tinyclip")
    parser.add_argument("--export-fp16", action="store_true")
    args = parser.parse_args()
    work = args.work_dir
    work.mkdir(parents=True, exist_ok=True)
    download(work)
    split_model(work)
    names, original_count = labels()
    embeddings = text_embeddings(work, names)
    processor = json.loads((work / "preprocessor_config.json").read_text())
    samples = json.loads(
        (ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json").read_text()
    )
    pixels = [render(item, processor) for item in samples]
    result, baseline = evaluate(
        session(work / "vision.onnx"), samples, pixels, embeddings, names, original_count
    )
    report = {
        "repository": MODEL_REPO,
        "revision": MODEL_REVISION,
        "model_sha256": hashlib.sha256((work / "model.onnx").read_bytes()).hexdigest(),
        "dependencies": {
            package: importlib.metadata.version(package)
            for package in ("onnx", "onnxruntime", "tokenizers", "numpy", "Pillow")
        },
        "prompts": PROMPTS,
        "split_validation": verify_split(work, pixels[0]),
        "limitations": [
            "Only 12 existing QuickDraw categories are tested; the 155 new categories are unvalidated.",
            "CPU latency is measured on the development host, not an Android device.",
            "Cosine similarities are ranking scores, not calibrated recognition probabilities.",
        ],
        "fp32": result,
    }
    if args.export_fp16:
        from onnxruntime.transformers.float16 import convert_float_to_float16

        half = work / "vision_fp16.onnx"
        onnx.save(
            convert_float_to_float16(onnx.load(work / "vision.onnx"), keep_io_types=True), half
        )
        report["fp16"], converted = evaluate(
            session(half), samples, pixels, embeddings, names, original_count
        )
        report["fp16"]["maximum_embedding_error"] = float(np.max(np.abs(baseline - converted)))
    report["file_sizes_bytes"] = {
        name: (work / name).stat().st_size
        for name in (
            "model.onnx",
            "vision.onnx",
            "vision_fp16.onnx",
            "label_embeddings.npy",
            "labels.json",
        )
        if (work / name).exists()
    }
    (work / "report.json").write_text(json.dumps(report, indent=2) + "\n")
    print(
        json.dumps(
            {
                key: value
                for key, value in report.items()
                if key in ("file_sizes_bytes", "limitations")
            },
            indent=2,
        ),
        flush=True,
    )
    print(
        f"FP32: {result['top1_correct']}/{len(samples)} top-1, {result['top3_correct']}/{len(samples)} top-3"
    )


if __name__ == "__main__":
    main()
