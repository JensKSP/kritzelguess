#!/usr/bin/env python3
"""Export vision-only comparison models and validate FP32/FP16 against reference logits.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import json
import time
from pathlib import Path

import evaluate_tinyclip as trial
import numpy as np
import onnx
import torch
from drawing_model_adapters import create_adapter
from onnxruntime.transformers.float16 import convert_float_to_float16


class ImageEncoder(torch.nn.Module):
    def __init__(self, adapter, siglip):
        super().__init__()
        self.siglip = siglip
        self.visual = adapter.model.vision_model if siglip else adapter.model.visual

    def forward(self, pixel_values):
        values = (
            self.visual(pixel_values, return_dict=False)[1]
            if self.siglip
            else self.visual(pixel_values)
        )
        return torch.nn.functional.normalize(values.float(), dim=-1)


def run(args):
    torch.set_num_threads(8)
    torch.set_num_interop_threads(1)
    torch.backends.mha.set_fastpath_enabled(False)
    folder = args.work_dir / args.model
    names, _ = trial.labels()
    reference_report = json.loads((folder / "report-reference.json").read_text())
    if not reference_report.get("complete") or reference_report["candidate_labels"] != names:
        raise ValueError("Run the complete reference comparison with the current labels first")
    records = json.loads(
        (
            trial.ROOT / "KritzelGuess/src/androidTest/assets/quickdraw-vector-samples.json"
        ).read_text()
    )
    targets = np.asarray([names.index(item["label"]) for item in records])
    adapter = create_adapter(args.model, folder, names, 1)
    wrapper = ImageEncoder(adapter, args.model == "siglip2").eval()
    pixels = adapter.images([trial.render_image(item) for item in records])
    baseline = []
    with torch.inference_mode():
        for image in pixels:
            baseline.append(adapter.encode_images(image[None]).numpy()[0])
        np.testing.assert_allclose(
            wrapper(pixels[:1]).numpy()[0], baseline[0], atol=1e-5, rtol=1e-5
        )
    baseline = np.asarray(baseline)
    destination = folder / "vision.onnx"
    if not destination.exists():
        torch.onnx.export(
            wrapper,
            pixels[:1],
            str(destination),
            opset_version=17,
            input_names=["pixel_values"],
            output_names=["image_embeds"],
            dynamic_axes={"pixel_values": {0: "batch"}, "image_embeds": {0: "batch"}},
            do_constant_folding=True,
            dynamo=False,
        )
    print(args.model, "FP32 export:", destination.stat().st_size, "bytes", flush=True)
    half = folder / "vision_fp16.onnx"
    onnx.save(convert_float_to_float16(onnx.load(destination), keep_io_types=True), half)
    print(args.model, "FP16 export:", half.stat().st_size, "bytes", flush=True)
    texts = np.load(folder / "text-drawing_ensemble.npy")
    if texts.shape != (len(names), baseline.shape[1]):
        raise ValueError("Text-cache rows and image-embedding dimensions must match the model")
    expected_ranks = np.argsort(-(baseline @ texts.T), axis=1)
    result = {
        "model": args.model,
        "samples": len(records),
        "candidate_categories": len(names),
        "source": json.loads((folder / "source.json").read_text()),
        "exports": {},
    }
    for precision, path in (("fp32", destination), ("fp16", half)):
        encoder = trial.session(path)
        embeddings, latencies = [], []
        encoder.run(None, {"pixel_values": pixels[:1].numpy()})
        for image in pixels:
            start = time.perf_counter()
            embeddings.append(encoder.run(None, {"pixel_values": image[None].numpy()})[0][0])
            latencies.append((time.perf_counter() - start) * 1000)
        values = np.asarray(embeddings)
        ranking = np.argsort(-(values @ texts.T), axis=1)
        maximum_error = float(np.max(np.abs(values - baseline)))
        assert maximum_error < (1e-5 if precision == "fp32" else 2e-3), maximum_error
        result["exports"][precision] = {
            "vision_bytes": path.stat().st_size,
            "text_cache_bytes": (folder / "text-drawing_ensemble.npy").stat().st_size,
            "combined_model_bytes": path.stat().st_size
            + (folder / "text-drawing_ensemble.npy").stat().st_size,
            "maximum_embedding_error": maximum_error,
            "top1_correct": int(np.count_nonzero(ranking[:, 0] == targets)),
            "top3_correct": int(
                np.count_nonzero(np.any(ranking[:, :3] == targets[:, None], axis=1))
            ),
            "top1_agreement": int(np.count_nonzero(ranking[:, 0] == expected_ranks[:, 0])),
            "median_host_cpu_latency_ms": float(np.median(latencies)),
        }
    result["limits"] = [
        "ONNX exports are validated on desktop CPU, not Android or LiteRT.",
        "Combined size excludes labels, runtime libraries and Android packaging overhead.",
        "Only 12 categories have positive test examples in this cohort.",
    ]
    (folder / "export-report.json").write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2), flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", choices=("vitamin", "siglip2"), required=True)
    parser.add_argument("--work-dir", type=Path, default=trial.ROOT / "build/model-comparison")
    run(parser.parse_args())


if __name__ == "__main__":
    main()
