#!/usr/bin/env python3
"""Export explicit QA drawing provenance for the current 950-answer catalog.

Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
SPDX-License-Identifier: MIT

Uses the existing frozen Pillow renderer; run with the model tooling's Python environment.
Only androidTest assets are written. No model or production assets are modified.
"""

import argparse
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path
import zipfile

from PIL import Image
from evaluate_tinyclip import render_image

ROOT = Path(__file__).resolve().parents[1]
BASE = "datasets/reference-artwork/catalog.json.gz"
EDITABLE = "datasets/reference-artwork/editable-sources.zip"
REVISIONS = ("datasets/catalog-950/neue-referenzen.zip", "datasets/catalog-950/top5/zeichnungen.zip")
CORAL = "datasets/expansion-pilot/catalog-screen/korallenriff.svg"
FAMILY = "datasets/family-catalog/artwork.zip"
CORRECTIONS = "datasets/reference-artwork/corrections.zip"
OUTPUT = ROOT / "KritzelGuess/src/androidTest/assets/reference-fixtures.json.gz"


def digest(value):
    return hashlib.sha256(value).hexdigest()


def build():
    ids = (ROOT / "KritzelGuess/src/main/assets/ml/ids.txt").read_text().splitlines()
    base = {r["candidate_id"]: r for r in json.loads(gzip.decompress((ROOT / BASE).read_bytes()))["items"]}
    revisions = {}
    for path in (*REVISIONS, FAMILY, CORRECTIONS):  # The newest drawing of an ID counts.
        with zipfile.ZipFile(ROOT / path) as archive:
            for row in json.loads(archive.read("index.json")):
                if path == FAMILY:
                    row = dict(row, candidate_id=row["id"], input_sha256=row["rgb_sha256"])
                key = row["candidate_id"]
                asset = row.get("asset", key)
                svg = archive.read(f"sources/{asset}.svg")
                image = Image.open(io.BytesIO(archive.read(f"inputs/{asset}.png"))).convert("RGB")
                assert digest(svg) == row["svg_sha256"], key
                assert digest(image.tobytes()) == row["input_sha256"], key
                revisions[key] = dict(row, archive=path, member=f"sources/{asset}.svg")
    with (ROOT / "datasets/catalog-950/top5/katalog.csv").open(encoding="utf-8-sig", newline="") as stream:
        frozen = {r["ID"]: r for r in csv.DictReader(stream, delimiter=";")}
    entries = {}
    with zipfile.ZipFile(ROOT / EDITABLE) as originals:
        for key in ids:
            image_path = ROOT / f"KritzelGuess/src/main/assets/references/{key}.png"
            image = Image.open(image_path).convert("RGB")
            rgb_sha = digest(image.tobytes())
            expected_sha = revisions[key]["input_sha256"] if key in revisions else frozen[key]["RGB_SHA256"]
            assert rgb_sha == expected_sha, key
            item = dict(referencePngSha256=digest(image_path.read_bytes()), referenceRgbSha256=rgb_sha)
            if key in revisions:
                row = revisions[key]
                assert rgb_sha == row["input_sha256"], key
                item.update(kind="source_raster", sourceArchive=row["archive"], sourceMember=row["member"],
                            sourceSha256=row["svg_sha256"], author=row["author"], license=row["license"])
            elif key == "coral_reef":
                item.update(kind="source_raster", sourceArchive=CORAL, sourceMember=CORAL,
                            sourceSha256=digest((ROOT / CORAL).read_bytes()), author="KritzelGuess contributors", license="MIT")
            else:
                row = base[key]
                serialized = json.dumps(row["strokes"], separators=(",", ":")).encode()
                assert digest(serialized) == row["strokes_sha256"], key
                assert digest(originals.read(row["editable_source"])) == row["complete_svg_sha256"], key
                rendered = render_image({"drawing": [list(zip(*stroke)) for stroke in row["strokes"]]})
                assert rendered.tobytes() == image.tobytes(), key
                item.update(kind="original_vectors", sourceArchive=EDITABLE, sourceMember=row["editable_source"], geometryCatalog=BASE,
                            sourceSha256=row["complete_svg_sha256"], strokesSha256=row["strokes_sha256"],
                            strokes=row["strokes"], author=row["author"], license=row["license"])
            entries[key] = item
    counts = {kind: sum(item["kind"] == kind for item in entries.values()) for kind in ("original_vectors", "source_raster")}
    assert len(entries) == 950 and set(entries) == set(ids)
    assert counts == {"original_vectors": 717, "source_raster": 233}, counts
    sources = {path: digest((ROOT / path).read_bytes()) for path in (BASE, EDITABLE, *REVISIONS, CORAL, FAMILY, CORRECTIONS)}
    result = dict(schema=1, counts=counts, sourceArchives=sources, entries=entries,
                  rasterReconstruction="Zhang-Suen thinning, nonredundant pixel graph and subpixel source-intensity ridges")
    payload = json.dumps(result, ensure_ascii=False, separators=(",", ":")).encode()
    return gzip.compress(payload, mtime=0), counts


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--check", action="store_true", help="Verify checked-in bytes without writing files")
    options = args.parse_args()
    data, counts = build()
    if options.check:
        assert OUTPUT.read_bytes() == data, "Regenerate QA reference fixtures"
    else:
        OUTPUT.parent.mkdir(parents=True, exist_ok=True)
        OUTPUT.write_bytes(data)
    print(json.dumps(dict(counts=counts, compressedBytes=len(data), sha256=digest(data), checked=options.check)))


if __name__ == "__main__":
    main()
