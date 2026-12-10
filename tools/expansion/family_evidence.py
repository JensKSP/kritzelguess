"""Measure the shipped family bundle and freeze matching Android test expectations.

Run in the existing desktop model-evaluation environment. The input archive is
frozen, licensed test data. Transformations and alternate icons are development
evidence, not independent drawings by children. Freehand samples are reused from
the previous catalog study; their filenames and individual failures are retained.
"""

import csv
import hashlib
import io
import json
import sys
import zipfile
from collections import Counter

import numpy as np
from PIL import Image

from family_catalog import DATA, MAIN, MODEL, check, write_text

sys.path.insert(0, str(MAIN.parents[2] / "tools"))
from evaluate_tinyclip import session

FIXTURES = DATA / "device-fixtures/family"


def rate(records, key, kind):
    cohort = [r for r in records if r["id"] == key and r["kind"] == kind]
    return f"{sum(r['rank'] <= 5 for r in cohort)}/{len(cohort)}" if cohort else "not evaluated"


def pixels(image):
    values = np.asarray(image.convert("RGB"), dtype=np.float32) / 255
    means = np.float32([0.48145466, 0.4578275, 0.40821073])
    deviations = np.float32([0.26862954, 0.26130258, 0.27577711])
    return ((values - means) / deviations).transpose(2, 0, 1)[None]


def write_csv(name, rows):
    with (DATA / name).open("w", encoding="utf-8-sig", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]), lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def main():
    check()
    selection = json.loads((DATA / "selection.json").read_text(encoding="utf-8"))
    ids = (MODEL / "ids.txt").read_text(encoding="utf-8").splitlines()
    positions = {key: i for i, key in enumerate(ids)}
    head = np.fromfile(MODEL / "text-vectors.bin", "<f4").reshape(950, 384)
    model = session(MODEL / "vision.onnx")
    assert model.get_inputs()[0].name == "pixel_values"
    assert model.get_inputs()[0].shape[1:] == [3, 224, 224]
    assert model.get_outputs()[0].shape[-1] == 384

    def rank(image):
        feature = model.run(None, {"pixel_values": pixels(image)})[0][0]
        assert feature.shape == (384,) and np.isfinite(feature).all()
        return np.argsort(-(head @ feature), kind="stable")

    incoming = {row["id"] for row in selection["replacements"]}
    references = []
    histogram = Counter()
    for key in ids:
        image = Image.open(MAIN / f"assets/references/{key}.png").convert("RGB")
        order = rank(image)
        repeats = 10 if key in incoming else 1
        for _ in range(repeats - 1):
            assert np.array_equal(order[:10], rank(image)[:10]), key
        place = int(np.flatnonzero(order == positions[key])[0]) + 1
        assert place <= 5, (key, place)
        histogram[place] += 1
        references.append({
            "id": key, "rank": place, "fresh_runs": repeats,
            "top10": " | ".join(ids[i] for i in order[:10]),
        })
        if len(references) % 100 == 0:
            print("Fresh references verified", len(references), flush=True)
    write_csv("reference-results.csv", references)
    results = []
    summaries = {}
    with zipfile.ZipFile(FIXTURES / "evaluation.zip") as archive:
        inputs = json.loads(archive.read("index.json"))
        for item in inputs:
            image = Image.open(io.BytesIO(archive.read(item["path"]))).convert("RGB")
            assert hashlib.sha256(image.tobytes()).hexdigest() == item["rgb_sha256"]
            order = rank(image)
            place = int(np.flatnonzero(order == positions[item["id"]])[0]) + 1
            if item["kind"] in ("reference", "variation"):
                assert place <= 5, (item["id"], item["name"], place)
            results.append({**item, "rank": place, "top5": " | ".join(ids[i] for i in order[:5])})
        for kind in sorted({item["kind"] for item in results}):
            cohort = [item for item in results if item["kind"] == kind]
            summaries[kind] = {"hits_top5": sum(item["rank"] <= 5 for item in cohort), "inputs": len(cohort)}
    write_csv("drawing-results.csv", results)
    write_csv("replacement-results.csv", [
        {
            "old_id": row["old_id"], "new_id": row["id"], "difficulty": row["difficulty"],
            "reference_rank": next(r["rank"] for r in references if r["id"] == row["id"]),
            **{
                kind: rate(results, row["id"], kind)
                for kind in ["variation", "alternate", "freehand"]
            },
        }
        for row in selection["replacements"]
    ])
    report = {
        "bundle": json.loads((MODEL / "manifest.json").read_text(encoding="utf-8")),
        "reference_histogram": dict(sorted(histogram.items())),
        "fresh_reference_inferences": 950 + 19 * 9,
        "drawing_summary": summaries,
        "evaluation_archive_sha256": hashlib.sha256((FIXTURES / "evaluation.zip").read_bytes()).hexdigest(),
        "limitations": [
            "Ten identical inputs test repeatability, not drawing diversity.",
            "Rotations and line-width changes of one image are correlated inputs.",
            "Alternate icon styles are development data and are not child freehand drawings.",
            "Freehand samples cover only tree and heart, with six previously frozen files each; they are not a new independent study.",
            "No age-specific recognition rate or timed child-play success rate has been established.",
        ],
    }
    write_text(DATA / "desktop-results.json", json.dumps(report, indent=2) + "\n")
    write_text(FIXTURES / "expected.json", json.dumps({
        "matrix_sha256": selection["matrix_sha256"],
        "encoder_sha256": selection["encoder_sha256"],
        "archive_sha256": report["evaluation_archive_sha256"],
        "inputs": results,
    }, indent=2) + "\n")
    print(json.dumps(report, indent=2), flush=True)


if __name__ == "__main__":
    main()
