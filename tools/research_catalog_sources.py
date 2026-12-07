#!/usr/bin/env python3
"""Audit object-concept vocabulary as candidates, without claiming drawing recognition.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import csv
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build/catalog-research"
SOURCE_URL = "https://osf.io/download/um6a9/"


def numeric(value):
    try:
        return float(value)
    except ValueError:
        return 0


def main():
    source = WORK / "things-concepts.tsv"
    rows = list(csv.DictReader(source.open(encoding="utf-8-sig"), delimiter="\t"))
    assert len(rows) == len({row["uniqueID"] for row in rows}) == 1854
    labels = {
        row.lower().replace("_", " ")
        for row in (ROOT / "datasets/expansion-pilot/archive/legacy-labels/quickdraw-345-labels.txt")
        .read_text()
        .splitlines()
    }
    inventory = []
    for row in rows:
        inventory.append(
            {
                "concept_id": row["uniqueID"],
                "english_name": row["Word"],
                "category": row["Top-down Category (manual selection)"],
                "known_fraction": row["Percent_known"],
                "concreteness": row["Concreteness (M)"],
                "quickdraw_exact_label_match": row["Word"].lower() in labels,
                "drawing_suitability": "unreviewed",
                "recognition": "unverified",
                "human_playtest": "not tested",
            }
        )
    with (WORK / "candidate-inventory.csv").open("w", encoding="utf-8", newline="") as output:
        writer = csv.DictWriter(output, fieldnames=list(inventory[0]))
        writer.writeheader()
        writer.writerows(inventory)
    summary = {
        "status": "vocabulary feasibility audit; not a validated game catalogue",
        "source": {
            "name": "THINGS concept metadata",
            "url": SOURCE_URL,
            "sha256": hashlib.sha256(source.read_bytes()).hexdigest(),
        },
        "preferred_disjoint_pools": {"easy": 150, "medium": 300, "hard": 600, "total": 1050},
        "fallback_disjoint_pools": {"easy": 100, "medium": 250, "hard": 500, "total": 850},
        "concepts": len(rows),
        "distinct_english_names": len({row["Word"].casefold() for row in rows}),
        "known_at_least_0_95_and_concreteness_at_least_4_75": sum(
            numeric(row["Percent_known"]) >= 0.95 and numeric(row["Concreteness (M)"]) >= 4.75
            for row in rows
        ),
        "quickdraw_exact_name_matches": sum(
            row["quickdraw_exact_label_match"] for row in inventory
        ),
        "human_playtesting_required": True,
        "limits": [
            "Concreteness and English familiarity are not sketchability or recognition scores.",
            "Some concepts have similar outlines or ambiguous names and need merging or removal.",
            "THINGS supplies vocabulary and photographs, not a sketch training corpus; no photographs were downloaded.",
            "Exact name matching does not resolve synonyms or establish model coverage.",
            "The current fixed 345-class model cannot represent all 850 or 1050 proposed classes.",
            "150/300/600 and 100/250/500 are targets, not counts proven suitable by this audit.",
        ],
    }
    (ROOT / "datasets/catalog-feasibility.json").write_text(json.dumps(summary, indent=2) + "\n")
    print(json.dumps({key: value for key, value in summary.items() if key != "limits"}, indent=2))


if __name__ == "__main__":
    main()
