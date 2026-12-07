#!/usr/bin/env python3
"""Prepare unused QuickDraw examples, then summarize their on-device validation.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import gzip
import hashlib
import json
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build/model-comparison/android/sketchformer"


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def prepare():
    selection_file = ROOT / "datasets/sketchformer-catalog-review.json"
    selection = json.loads(selection_file.read_text())
    original = json.loads((WORK / "catalog-report.json").read_text())
    assert sha256(WORK / "catalog-report.json") == selection["source_report_sha256"]
    candidates_file = ROOT / "build/doodle-examples/candidates.json.gz"
    candidates = json.loads(gzip.decompress(candidates_file.read_bytes()))
    categories = {}
    for label, result in selection["categories"].items():
        if not result["provisionally_accepted"]:
            continue
        previous = {row["key_id"] for row in original["categories"][label]["samples"]}
        fresh = [row for row in candidates[label] if row["key_id"] not in previous][:20]
        assert len(fresh) == len({row["key_id"] for row in fresh}) == 20
        categories[label] = fresh
    assert len(categories) == 176
    metadata = {
        "model_sha256": selection["model_sha256"],
        "selection_sha256": sha256(selection_file),
        "candidate_data_sha256": sha256(candidates_file),
        "sample_count": 3520,
        "candidate_count": 345,
        "selected_category_count": len(categories),
        "selection_overlap": 0,
        "limits": [
            "Disjoint from catalogue-selection examples, not necessarily from model training.",
            "Source-recognized public drawings; authors are not separated.",
            "Partial drawings use 50%/75% of points in stroke order, not actual elapsed drawing time.",
            "Filtering this validation into a release proposal requires a further final test.",
        ],
    }
    output = WORK / "catalog-validation.json.gz"
    output.write_bytes(
        gzip.compress(
            json.dumps({"metadata": metadata, "categories": categories}).encode(), mtime=0
        )
    )
    print(output)


def summarize(path):
    report = json.loads(path.read_text())
    assert report["complete"]
    metadata = report["input"]
    selection = ROOT / "datasets/sketchformer-catalog-review.json"
    assert metadata["selection_sha256"] == sha256(selection)
    frozen = json.loads(selection.read_text())
    expected = {
        label for label, row in frozen["categories"].items() if row["provisionally_accepted"]
    }
    assert set(report["categories"]) == expected
    prepared = json.loads(gzip.decompress((WORK / "catalog-validation.json.gz").read_bytes()))
    assert prepared["metadata"] == metadata
    model = ROOT / "KritzelGuess/src/main/assets/ml/sketchformer-345.tflite"
    assert metadata["model_sha256"] == sha256(model)
    totals = {str(stage): {"top1_correct": 0, "top3_correct": 0} for stage in (50, 75, 100)}
    categories, times = {}, []
    for label, rows in report["categories"].items():
        scores = {str(stage): 0 for stage in (50, 75, 100)}
        assert len(rows) == 20
        assert {row["key_id"] for row in rows} == {
            row["key_id"] for row in prepared["categories"][label]
        }
        for row in rows:
            assert set(row["stages"]) == {"50", "75", "100"}
            for stage, result in row["stages"].items():
                correct = result["guesses"][0] == label
                scores[stage] += int(correct)
                totals[stage]["top1_correct"] += int(correct)
                totals[stage]["top3_correct"] += int(label in result["guesses"])
                times.append(result["analysis_ms"])
        categories[label] = {
            "correct_by_completion_percent": scores,
            "passes_18_of_20": scores["100"] >= 18,
        }
    ids = ET.parse(ROOT / "KritzelGuess/src/main/res/values/doodle_ids.xml").findall(
        "./string-array/item"
    )
    german = ET.parse(ROOT / "KritzelGuess/src/main/res/values-de/doodles.xml").findall(
        "./string-array/item"
    )
    names = {item.text.lower().replace("_", " "): name.text for item, name in zip(ids, german)}
    selected = sorted(label for label, row in categories.items() if row["passes_18_of_20"])
    for label, row in categories.items():
        row["display_de"] = names[label]
    times.sort()
    result = {
        "generated_by": "tools/validate_drawing_catalog.py",
        "status": "benchmark shortlist; not a complete release catalogue",
        "input": metadata,
        "device": report["device"],
        "source_report_sha256": sha256(path),
        "total_unique_drawings": sum(len(rows) for rows in report["categories"].values()),
        "stage_totals": totals,
        "selected_count": len(selected),
        "analysis_ms": {
            "median": times[len(times) // 2],
            "p95": times[int(len(times) * 0.95)],
            "maximum": times[-1],
        },
        "categories": categories,
    }
    (ROOT / "datasets/sketchformer-catalog-validation.json").write_text(
        json.dumps(result, indent=2, ensure_ascii=False) + "\n"
    )
    (ROOT / "datasets/sketchformer-validation-shortlist.tsv").write_text(
        "# Benchmark shortlist: at least 18/20 complete new drawings recognized.\n"
        "# Not the active game catalogue. ID\tGerman display name\t50%\t75%\t100% (correct/20)\n"
        + "\n".join(
            f"{label}\t{names[label]}\t"
            + "\t".join(
                str(categories[label]["correct_by_completion_percent"][stage])
                for stage in ("50", "75", "100")
            )
            for label in selected
        )
        + "\n"
    )
    print(
        json.dumps(
            {
                key: result[key]
                for key in (
                    "total_unique_drawings",
                    "stage_totals",
                    "selected_count",
                    "analysis_ms",
                )
            },
            indent=2,
        )
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    if args.report:
        summarize(args.report)
    else:
        prepare()


if __name__ == "__main__":
    main()
