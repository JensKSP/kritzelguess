#!/usr/bin/env python3
"""Audit the experimental TinyCLIP pipeline against its independent upstream implementation.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT

Run with the evaluate_tinyclip dependencies plus CPU torch/torchvision, timm, ftfy,
regex, and transformers==4.49.0. No Android models are replaced.
"""

import argparse
import concurrent.futures
import hashlib
import importlib.metadata
import json
import sys
import urllib.request
from pathlib import Path

import evaluate_tinyclip as trial
import numpy as np
import torch
from PIL import Image, ImageOps
from tokenizers import Tokenizer
from transformers import CLIPModel

UPSTREAM_REVISION = "4a13c4091e78f9abd2160e7e01c02e48c1cf8fb9"
HF_REVISION = "a2a8c6eaa2549ad66eb7c31b85022bf58273a26c"
REFERENCE_PROMPTS = {
    "sketch": "a sketch of a {}",
    "drawing": "a drawing of a {}",
    "doodle": "a doodle of a {}",
    "photo": "a photo of a {}.",
    "bare_name": "{}",
    "black_white": "a black and white drawing of a {}.",
    "simple_drawing": "a simple drawing of a {}.",
}
RENDER_RECIPES = {
    "baseline": {},
    "thin": {"stroke_fraction": 0.01},
    "thick": {"stroke_fraction": 0.03},
    "wide_margin": {"padding": 0.25},
    "raw_canvas": {"raw_canvas": True, "padding": 0},
    "inverted": {"invert": True},
    "inverted_thin": {"invert": True, "stroke_fraction": 0.01},
    "inverted_thick": {"invert": True, "stroke_fraction": 0.03},
}


def prepare(audit):
    source_files = [
        "__init__.py",
        "constants.py",
        "factory.py",
        "l0module.py",
        "loss.py",
        "model.py",
        "openai.py",
        "pretrained.py",
        "resnet.py",
        "timm_model.py",
        "tokenizer.py",
        "transform.py",
        "utils.py",
        "version.py",
        "bpe_simple_vocab_16e6.txt.gz",
        "model_configs/TinyCLIP-ViT-8M-16-Text-3M.json",
    ]
    prefix = "TinyCLIP/src/open_clip/"
    raw = f"https://raw.githubusercontent.com/microsoft/Cream/{UPSTREAM_REVISION}/TinyCLIP/"
    assets = {
        "official.pt": "https://github.com/wkcn/TinyCLIP-model-zoo/releases/download/checkpoints/"
        "TinyCLIP-ViT-8M-16-Text-3M-YFCC15M.pt",
        "official-example.jpg": raw + "figure/TinyCLIP.jpg",
        "cats-positive-control.png": "https://huggingface.co/datasets/huggingface/documentation-images/"
        "resolve/main/coco_sample.png",
    }
    for name in source_files:
        assets["upstream/" + prefix + name] = raw + "src/open_clip/" + name
    hf = (
        "https://huggingface.co/wkcn/TinyCLIP-ViT-8M-16-Text-3M-YFCC15M/resolve/"
        + HF_REVISION
        + "/"
    )
    for name in ("config.json", "model.safetensors", "preprocessor_config.json", "tokenizer.json"):
        assets["hf/" + name] = hf + name

    def fetch(item):
        name, url = item
        path = audit / name
        path.parent.mkdir(parents=True, exist_ok=True)
        if not path.exists():
            temporary = path.with_suffix(path.suffix + ".download")
            with urllib.request.urlopen(url, timeout=60) as source, temporary.open("wb") as target:
                while block := source.read(1024 * 1024):
                    target.write(block)
            temporary.replace(path)

    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(fetch, assets.items()))


def unit_vectors(values):
    return values / np.linalg.norm(values, axis=-1, keepdims=True)


def torch_features(model, values, kind, batch_size=32):
    result = []
    method = model.encode_image if kind == "image" else model.encode_text
    with torch.inference_mode():
        for start in range(0, len(values), batch_size):
            features = method(values[start : start + batch_size])
            result.append(torch.nn.functional.normalize(features, dim=-1).numpy())
    return np.concatenate(result)


def onnx_text(encoder, tokenizer, texts):
    vectors, encodings = [], []
    for start in range(0, len(texts), 32):
        encoded = tokenizer.encode_batch(texts[start : start + 32])
        feed = {
            "input_ids": np.asarray([item.ids for item in encoded], dtype=np.int64),
            "attention_mask": np.asarray([item.attention_mask for item in encoded], dtype=np.int64),
        }
        vectors.append(encoder.run(None, feed)[0])
        encodings.extend(encoded)
    return np.concatenate(vectors), encodings


def metrics(images, texts, targets, original_count):
    scores = images @ texts.T
    ranking = np.argsort(-scores, axis=1)
    tested_ids = np.unique(targets)
    restricted = tested_ids[np.argmax(scores[:, tested_ids], axis=1)]
    return {
        "top1_correct": int(np.count_nonzero(ranking[:, 0] == targets)),
        "top3_correct": int(np.count_nonzero(np.any(ranking[:, :3] == targets[:, None], axis=1))),
        "top1_correct_345_candidates": int(
            np.count_nonzero(np.argmax(scores[:, :original_count], axis=1) == targets)
        ),
        "tested_candidate_count": len(tested_ids),
        "top1_correct_tested_candidates": int(np.count_nonzero(restricted == targets)),
    }


def text_audit(original, hf_model, open_clip, work, names):
    tokenizer = Tokenizer.from_file(str(work / "tokenizer.json"))
    tokenizer.enable_padding(length=77, pad_id=49407, pad_token="<|endoftext|>")
    tokenizer.enable_truncation(max_length=77)
    encoder = trial.session(work / "text.onnx")
    matrices, mismatches = {}, []
    max_onnx, max_hf = 0.0, 0.0
    for key, prompt in REFERENCE_PROMPTS.items():
        texts = [prompt.format(name) for name in names]
        original_ids = open_clip.tokenize(texts)
        reference = torch_features(original, original_ids, "text")
        onnx, encoded = onnx_text(encoder, tokenizer, texts)
        for index, item in enumerate(encoded):
            count = sum(item.attention_mask)
            if item.ids[:count] != original_ids[index, :count].tolist():
                mismatches.append({"prompt": key, "name": names[index]})
        max_onnx = max(max_onnx, float(np.max(np.abs(reference - onnx))))
        if key == "sketch":
            with torch.inference_mode():
                result = hf_model.get_text_features(
                    input_ids=torch.tensor([v.ids for v in encoded[:32]]),
                    attention_mask=torch.tensor([v.attention_mask for v in encoded[:32]]),
                )
                result = torch.nn.functional.normalize(result, dim=-1).numpy()
            max_hf = float(np.max(np.abs(reference[:32] - result)))
        matrices[key] = reference
    matrices["existing_ensemble"] = unit_vectors(
        np.mean([matrices[key] for key in ("sketch", "drawing", "doodle")], axis=0)
    )
    cache_error = float(
        np.max(np.abs(matrices["existing_ensemble"] - np.load(work / "label_embeddings.npy")))
    )
    return matrices, {
        "tested_descriptions": len(names) * len(REFERENCE_PROMPTS),
        "tokenization_mismatches": mismatches,
        "original_vs_onnx_maximum_embedding_error": max_onnx,
        "original_vs_hf_maximum_embedding_error": max_hf,
        "existing_label_cache_maximum_error": cache_error,
        "padding": "Upstream uses zero padding; our EOS padding is masked and has identical valid token IDs.",
    }


def image_audit(original, hf_model, preprocess, work, records, processor):
    images = [trial.render_image(item) for item in records]
    pixels = torch.stack([preprocess(image) for image in images])
    existing = np.concatenate([trial.render(item, processor) for item in records])
    normalization_error = float(np.max(np.abs(pixels.numpy() - existing)))
    reference = torch_features(original, pixels, "image")
    encoder = trial.session(work / "vision.onnx")
    onnx = np.concatenate(
        [encoder.run(None, {"pixel_values": image[None]})[0] for image in existing]
    )
    with torch.inference_mode():
        hf = hf_model.get_image_features(pixel_values=pixels)
        hf = torch.nn.functional.normalize(hf, dim=-1).numpy()
    errors = {
        "tested_images": len(records),
        "original_vs_custom_preprocess_maximum_error": normalization_error,
        "original_vs_onnx_maximum_embedding_error": float(np.max(np.abs(reference - onnx))),
        "original_vs_hf_maximum_embedding_error": float(np.max(np.abs(reference - hf))),
    }
    return reference, onnx, errors


def positive_controls(original, open_clip, preprocess, audit):
    controls = (
        ("official_diagram", "official-example.jpg", ["a diagram", "a dog", "a cat"], "a diagram"),
        (
            "model_card_cats",
            "cats-positive-control.png",
            ["a photo of a cat", "a photo of a dog"],
            "a photo of a cat",
        ),
    )
    result = []
    vision_encoder = trial.session(audit.parent / "vision.onnx")
    text_encoder = trial.session(audit.parent / "text.onnx")
    tokenizer = Tokenizer.from_file(str(audit.parent / "tokenizer.json"))
    tokenizer.enable_padding(length=77, pad_id=49407, pad_token="<|endoftext|>")
    for name, file, descriptions, expected in controls:
        with Image.open(audit / file) as image:
            inputs = preprocess(image).unsqueeze(0)
        visual = torch_features(original, inputs, "image")
        texts = torch_features(original, open_clip.tokenize(descriptions), "text")
        scores = (visual @ texts.T)[0]
        guess = descriptions[int(np.argmax(scores))]
        onnx_visual = vision_encoder.run(None, {"pixel_values": inputs.numpy()})[0]
        onnx_texts, _ = onnx_text(text_encoder, tokenizer, descriptions)
        onnx_guess = descriptions[int(np.argmax(onnx_visual @ onnx_texts.T))]
        result.append(
            {
                "name": name,
                "expected": expected,
                "prediction": guess,
                "onnx_prediction": onnx_guess,
                "passed": guess == onnx_guess == expected,
                "cosine_scores": dict(zip(descriptions, scores.tolist())),
            }
        )
    return result


def rendering_audit(original, preprocess, records, matrices, targets, original_count):
    results = {}
    for recipe, options in RENDER_RECIPES.items():
        options = dict(options)
        invert = options.pop("invert", False)
        images = [trial.render_image(record, **options) for record in records]
        if invert:
            images = [ImageOps.invert(image) for image in images]
        vectors = torch_features(
            original, torch.stack([preprocess(image) for image in images]), "image"
        )
        results[recipe] = {
            key: metrics(vectors, texts, targets, original_count) for key, texts in matrices.items()
        }
        print(recipe, results[recipe]["existing_ensemble"], flush=True)
    return results


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--work-dir", type=Path, default=trial.ROOT / "build/tinyclip")
    parser.add_argument(
        "--offline", action="store_true", help="Use previously downloaded reference artifacts only"
    )
    args = parser.parse_args()
    work, audit = args.work_dir, args.work_dir / "audit"
    audit.mkdir(parents=True, exist_ok=True)
    if not args.offline:
        prepare(audit)
    sys.path.insert(0, str(audit / "upstream/TinyCLIP/src"))
    import open_clip

    torch.set_num_threads(4)
    torch.set_num_interop_threads(1)
    original, _, preprocess = open_clip.create_model_and_transforms(
        "TinyCLIP-ViT-8M-16-Text-3M",
        pretrained=str(audit / "official.pt"),
    )
    original.eval()
    hf_model = CLIPModel.from_pretrained(
        audit / "hf", local_files_only=True, attn_implementation="eager"
    ).eval()
    names, original_count = trial.labels()
    records = json.loads(
        (
            trial.ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json"
        ).read_text()
    )
    targets = np.asarray([names.index(item["label"]) for item in records])
    processor = json.loads((work / "preprocessor_config.json").read_text())
    matrices, texts = text_audit(original, hf_model, open_clip, work, names)
    print("Text audit:", texts, flush=True)
    reference, converted, images = image_audit(
        original, hf_model, preprocess, work, records, processor
    )
    controls = positive_controls(original, open_clip, preprocess, audit)
    scores = matrices["existing_ensemble"]
    onnx_texts = np.load(work / "label_embeddings.npy")
    reference_ranking = np.argsort(-(reference @ scores.T), axis=1)
    converted_ranking = np.argsort(-(converted @ onnx_texts.T), axis=1)
    permutation = np.random.default_rng(42).permutation(len(names))
    permuted_ranking = permutation[np.argmax(converted @ onnx_texts[permutation].T, axis=1)]
    result = {
        "upstream_revision": UPSTREAM_REVISION,
        "hf_revision": HF_REVISION,
        "original_weights_sha256": hashlib.sha256((audit / "official.pt").read_bytes()).hexdigest(),
        "sample_file_sha256": hashlib.sha256(
            (
                trial.ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json"
            ).read_bytes()
        ).hexdigest(),
        "label_catalogue_sha256": hashlib.sha256(json.dumps(names).encode()).hexdigest(),
        "dependencies": {
            key: importlib.metadata.version(key)
            for key in (
                "torch",
                "torchvision",
                "transformers",
                "onnxruntime",
                "tokenizers",
                "Pillow",
            )
        },
        "input_contract": {
            "shape": [1, 3, 224, 224],
            "dtype": "float32",
            "channels": "RGB",
            "value_scaling": "RGB 0..255 -> 0..1 -> (pixel - CLIP mean) / CLIP std",
            "text_length": 77,
            "embedding_dimension": 512,
        },
        "text_audit": texts,
        "image_audit": images,
        "positive_controls": controls,
        "official_baseline": metrics(reference, scores, targets, original_count),
        "reference_top1_agreement": int(
            np.count_nonzero(reference_ranking[:, 0] == converted_ranking[:, 0])
        ),
        "reference_top3_agreement": int(
            np.count_nonzero(np.all(reference_ranking[:, :3] == converted_ranking[:, :3], axis=1))
        ),
        "permutation_top1_agreement": int(
            np.count_nonzero(permuted_ranking == converted_ranking[:, 0])
        ),
        "diagnostic_matrix": rendering_audit(
            original, preprocess, records, matrices, targets, original_count
        ),
        "limits": [
            "60 drawings from only 12 categories; the other 488 candidate categories are not assessed.",
            "Rendering and prompt variants are diagnostic, not independent validation or training.",
            "References are evaluated on a desktop CPU; no Android runtime or app changes are tested.",
        ],
    }
    (audit / "report.json").write_text(json.dumps(result, indent=2) + "\n")
    assert not texts["tokenization_mismatches"]
    assert texts["original_vs_onnx_maximum_embedding_error"] < 1e-5
    assert texts["original_vs_hf_maximum_embedding_error"] < 1e-5
    assert texts["existing_label_cache_maximum_error"] < 1e-5
    assert images["original_vs_custom_preprocess_maximum_error"] < 1e-5
    assert images["original_vs_onnx_maximum_embedding_error"] < 1e-5
    assert images["original_vs_hf_maximum_embedding_error"] < 1e-5
    assert all(item["passed"] for item in controls)
    assert result["reference_top1_agreement"] == result["reference_top3_agreement"] == len(records)
    assert result["permutation_top1_agreement"] == len(records)
    print("Audit passed; report:", audit / "report.json", flush=True)


if __name__ == "__main__":
    main()
