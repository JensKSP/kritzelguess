#!/usr/bin/env python3
"""Check frozen artwork, source attribution and exact native preview/model geometry.

Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT
"""

import csv
import gzip
import hashlib
import json
import math
import zipfile
from collections import Counter
from pathlib import Path

from check_catalog_candidates import read_catalog

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "datasets/reference-artwork"
ASSETS = ROOT / "KritzelGuess/src/catalogReview/assets/review"


def digest(value):
    return hashlib.sha256(value).hexdigest()


def main():
    rows = read_catalog()
    with (ROOT / "datasets/catalog-review-reserve.csv").open(newline="") as source:
        reserve = list(csv.DictReader(source))
    rows += reserve
    frozen = json.loads(gzip.decompress((DATA / "catalog.json.gz").read_bytes()))
    drawings = {r["candidate_id"]: r for r in frozen["items"]}
    assert len(drawings) == len(rows) == len(frozen["items"])
    assert frozen["core_count"] == 1050 and frozen["reserve_count"] == len(reserve)
    assert set(drawings) == {r["candidate_id"] for r in rows}
    shipped = json.loads(
        gzip.decompress((ASSETS / "finished-drawings.bin").read_bytes())
    )
    shipped = {r["candidate_id"]: r for r in shipped["items"]}
    assert shipped.keys() == drawings.keys()
    with zipfile.ZipFile(DATA / "editable-sources.zip") as sources:
        for row in rows:
            artwork = drawings[row["candidate_id"]]
            assert artwork["visually_complete"] and artwork["completion_review"]
            assert artwork["label"] == row["quickdraw_label"]
            assert all(
                artwork.get(field)
                for field in ["source", "author", "license", "modifications"]
            )
            assert artwork["license"] in {
                "MIT",
                "ISC",
                "CC-BY-3.0",
                "CC-BY-4.0",
                "CC-BY-SA-4.0",
                "CC0-1.0",
            }
            assert (
                digest(sources.read(artwork["editable_source"]))
                == artwork["complete_svg_sha256"]
            )
            strokes = artwork["strokes"]
            assert strokes and all(strokes)
            points = [xy for stroke in strokes for xy in stroke]
            assert len(points) > 2 and all(len(xy) == 2 for xy in points)
            assert all(math.isfinite(v) and 0 <= v <= 255 for xy in points for v in xy)
            serialized = json.dumps(strokes, separators=(",", ":"))
            assert digest(serialized.encode()) == artwork["strokes_sha256"]
            native = shipped[row["candidate_id"]]
            assert native["visually_complete"] and native["label"] == artwork["label"]
            assert native["strokes_json"] == serialized
            assert native["strokes_sha256"] == artwork["strokes_sha256"]
            assert native["model_point_count"] == artwork["model_point_count"]
    assert digest((ASSETS / "editable-sources.zip").read_bytes()) == digest(
        (DATA / "editable-sources.zip").read_bytes()
    )
    catalog = json.loads((ASSETS / "catalog.json").read_text())
    assert len(catalog["items"]) == len(drawings)
    assert catalog["source_vectors_sha256"] == digest(
        (ASSETS / "finished-drawings.bin").read_bytes()
    )
    for card in catalog["items"]:
        assert card["image"] == "review/finished-drawings.bin"
        assert card["geometry_sha256"] == drawings[card["id"]]["strokes_sha256"]
    print(
        json.dumps(
            {
                "core_drawings": 1050,
                "reserve_drawings": len(reserve),
                "source_licenses": dict(
                    Counter(r["license"] for r in drawings.values())
                ),
                "known_model_classes": sum(bool(r["label"]) for r in drawings.values()),
                "unknown_model_classes": sum(not r["label"] for r in drawings.values()),
                "recognition_accuracy": "See separate real-device report; completeness is not recognition.",
            },
            indent=2,
        )
    )


if __name__ == "__main__":
    main()
