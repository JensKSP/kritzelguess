#!/usr/bin/env python3
"""Validate the authored word inventory; never equate a word count with model accuracy.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import argparse
import csv
import hashlib
import json
import re
import unicodedata
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "datasets/catalog-candidates.csv"
POOLS = {"leicht": 150, "mittel": 300, "schwer": 600}
FALLBACK = {"leicht": 100, "mittel": 250, "schwer": 500}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def normalized(value):
    value = unicodedata.normalize("NFKD", value.casefold().replace("ß", "ss"))
    return re.sub(r"[^a-z0-9]", "", value.encode("ascii", "ignore").decode())


def read_catalog():
    with CATALOG.open(encoding="utf-8", newline="") as source:
        rows = list(csv.DictReader(source))
    require(len(rows) == 1050, "Expected exactly 1,050 authored candidates")
    ids = set()
    names = {"german_prompt": {}, "english_concept": {}}
    aliases = {}
    labels = set(
        (ROOT / "datasets/expansion-pilot/archive/legacy-labels/quickdraw-345-labels.txt")
        .read_text(encoding="utf-8")
        .splitlines()
    )
    for row in rows:
        cid = row["candidate_id"]
        require(re.fullmatch(r"[a-z0-9]+(?:_[a-z0-9]+)*", cid), f"Invalid ID: {cid}")
        require(cid not in ids, f"Duplicate ID: {cid}")
        ids.add(cid)
        require(row["category"].strip(), f"Missing category: {cid}")
        require(row["provisional_group"] in POOLS, f"Unknown pool: {cid}")
        for field, seen in names.items():
            key = normalized(row[field])
            require(key and key not in seen, f"Duplicate/empty {field}: {row[field]}")
            seen[key] = cid
        for name in [row["german_prompt"], *row["aliases_de"].split(";")]:
            if not name:
                continue
            key = normalized(name)
            require(
                key not in aliases or aliases[key] == cid, f"Alias collision: {name}"
            )
            aliases[key] = cid
        require(row["fallback_850"] in {"yes", "no"}, f"Invalid fallback flag: {cid}")
        require(row["bavarian_theme"] in {"yes", "no"}, f"Invalid theme flag: {cid}")
        label = row["quickdraw_label"]
        require(not label or label in labels, f"Unknown QuickDraw class: {label}")
        expected_basis = (
            "exact_label_name"
            if label == row["english_concept"]
            else "semantic_name_mapping_needs_review"
        )
        expected_basis = expected_basis if label else "none"
        require(row["mapping_basis"] == expected_basis, f"Wrong mapping basis: {cid}")
        expected_coverage = (
            "existing_class_needs_gameplay_test"
            if label
            else "no_class_mapping_extended_model_needed"
        )
        require(row["model_coverage"] == expected_coverage, f"Wrong coverage: {cid}")
        require(
            row["human_status"] == "not_tested_in_catalog_study"
            and row["editorial_status"] == "candidate",
            f"Do not mix human results with the candidate inventory: {cid}",
        )
    validate_pools(rows)
    validate_benchmarks(rows)
    return rows


def validate_pools(rows):
    for group, count in POOLS.items():
        selected = [row for row in rows if row["provisional_group"] == group]
        require(len(selected) == count, f"Wrong pool size: {group}")
        ranks = {int(row["pool_priority"]) for row in selected}
        require(ranks == set(range(1, count + 1)), f"Invalid priorities: {group}")
        for row in selected:
            included = int(row["pool_priority"]) <= FALLBACK[group]
            require(
                (row["fallback_850"] == "yes") == included, "Wrong fallback selection"
            )
        fallback_count = sum(row["fallback_850"] == "yes" for row in selected)
        require(fallback_count == FALLBACK[group], f"Wrong fallback size: {group}")
    mapped = [row["quickdraw_label"] for row in rows if row["quickdraw_label"]]
    require(
        len(mapped) == len(set(mapped)),
        "Two candidates map to the same fixed model class",
    )


def validate_benchmarks(rows):
    validation = json.loads(
        (ROOT / "datasets/sketchformer-catalog-validation.json").read_text(
            encoding="utf-8"
        )
    )["categories"]
    for row in rows:
        result = validation.get(row["quickdraw_label"])
        expected = str(result["correct_by_completion_percent"]["100"]) if result else ""
        require(row["benchmark_top1_of_20"] == expected, "Benchmark evidence mismatch")


def summary(rows):
    mapped = [row for row in rows if row["quickdraw_label"]]
    return {
        "status": "authored candidate vocabulary; not an accepted or recognized game catalogue",
        "catalog_sha256": hashlib.sha256(CATALOG.read_bytes()).hexdigest(),
        "total": len(rows),
        "preferred_disjoint_pools": POOLS,
        "fallback_disjoint_pools": FALLBACK,
        "categories": dict(sorted(Counter(row["category"] for row in rows).items())),
        "bavarian_theme_candidates": sum(
            row["bavarian_theme"] == "yes" for row in rows
        ),
        "existing_class_name_mappings": len(mapped),
        "semantic_mappings_needing_review": sum(
            row["mapping_basis"] == "semantic_name_mapping_needs_review" for row in rows
        ),
        "without_class_mapping": len(rows) - len(mapped),
        "with_possible_visual_confusions": sum(
            bool(row["confusion_families"]) for row in rows
        ),
        "benchmark_at_least_18_of_20": sum(
            int(row["benchmark_top1_of_20"] or 0) >= 18 for row in rows
        ),
        "catalog_human_study_completed": False,
        "full_catalog_recognition_established": False,
        "limits": [
            "Uniqueness checks cover IDs, names, aliases and mapped model classes, not all semantic overlap.",
            "Visual confusion families are editorial warnings, not measured error rates or an exhaustive audit.",
            "Difficulty, fallback priority and Bavarian theme are editorial hypotheses for human testing.",
            "Existing class names and control-drawing results do not prove player-drawing recognition.",
            "The fixed 345-class model cannot represent the full 850/1050-candidate inventory.",
            "The candidate CSV is separate from the playable 85-word prototype and does not change it.",
        ],
    }


def review_template(rows, destination):
    fields = [
        "candidate_id",
        "german_prompt",
        "provisional_group",
        "fallback_850",
        "confusion_families",
        "model_coverage",
        "participant_id",
        "word_understood",
        "drawing_completed",
        "drawing_seconds",
        "blind_human_guess",
        "app_guess",
        "app_guess_seconds",
        "decision_keep_revise_drop",
        "comment",
    ]
    # Exclusive creation protects existing human results on reruns.
    with destination.open("x", encoding="utf-8", newline="") as output:
        writer = csv.DictWriter(output, fieldnames=fields)
        writer.writeheader()
        for row in rows:
            writer.writerow({field: row.get(field, "") for field in fields})


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write-summary", action="store_true")
    parser.add_argument("--review-template", type=Path)
    args = parser.parse_args()
    rows = read_catalog()
    report = summary(rows)
    if args.write_summary:
        (ROOT / "datasets/catalog-candidates-summary.json").write_text(
            json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
        )
    if args.review_template:
        review_template(rows, args.review_template)
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
