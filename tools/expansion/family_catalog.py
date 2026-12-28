"""Export and validate the frozen family catalog after the historical top-five export.

Run with --export to apply it, or without arguments to check the Android assets.
Only the selected text rows change; the image encoder and other 931 rows stay fixed.
"""

import argparse
import hashlib
import json
import re
import struct
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datasets/family-catalog"
CORRECTIONS = ROOT / "datasets/reference-artwork/corrections.zip"
MAIN = ROOT / "KritzelGuess/src/main"
MODEL = MAIN / "assets/ml"
CREDITS = MAIN / "assets/licenses/artwork/credits.txt"
STRIDE = 384 * 4
COUNTS = {"easy": 150, "medium": 300, "hard": 500}
BUNDLE_VERSION = "2.0.0"


def write_text(path, text):
    with path.open("w", encoding="utf-8", newline="\n") as stream:
        stream.write(text)


def model_manifest():
    files = ["vision.onnx", "text-vectors.bin", "ids.txt", "easy.txt", "medium.txt", "hard.txt"]
    return {
        "schema_version": 1,
        "bundle_version": BUNDLE_VERSION,
        "encoder": {
            "name": "ViTamin-S",
            "revision": "a33161305bb0c4154173fdb306de6a224440f616",
            "precision": "float32",
            "input": {"name": "pixel_values", "shape": [1, 3, 224, 224]},
            "output_features": 384,
        },
        "catalog_revision": "family-1",
        "preprocessing_revision": "sketch-ink-v1",
        "candidate_count": 950,
        "difficulty_counts": COUNTS,
        "sha256": {name: sha((MODEL / name).read_bytes()) for name in files},
    }


def sha(data):
    return hashlib.sha256(data).hexdigest()


def frozen():
    selection = json.loads((DATA / "selection.json").read_text(encoding="utf-8"))
    vectors = (DATA / "text-vectors.bin").read_bytes()
    assert sha(vectors) == selection["incoming_vectors_sha256"]
    assert sha((DATA / "artwork.zip").read_bytes()) == selection["artwork_sha256"]
    assert sha((MODEL / "vision.onnx").read_bytes()) == selection["encoder_sha256"]
    assert len(vectors) == len(selection["replacements"]) * STRIDE
    for offset in range(0, len(vectors), STRIDE):
        row = struct.unpack("<384f", vectors[offset:offset + STRIDE])
        assert abs(sum(v * v for v in row) - 1) < 1e-5
    return selection, vectors


def corrections():
    """Drawings that replaced a reference after the final selection, as PNG and credit without its title by ID."""
    with zipfile.ZipFile(CORRECTIONS) as archive:
        return {
            row["candidate_id"]: (
                archive.read(f"inputs/{row['candidate_id']}.png"),
                f"{row['author']} · {row['license']}\n{row['source']}",
            )
            for row in json.loads(archive.read("index.json"))
        }


def read_credits():
    prefix, entries = CREDITS.read_text(encoding="utf-8").split("\n\n", 1)
    blocks = entries.strip().split("\n\n")
    return prefix, {re.search(r"\[([^]]+)\]", block.splitlines()[0]).group(1): block for block in blocks}


def items(path):
    return [entry.text for entry in ET.parse(path).findall(".//item")]


def replace_items(path, replacements):
    index = -1

    def replace(match):
        nonlocal index
        index += 1
        if index not in replacements:
            return match.group(0)
        text = escape(replacements[index]).replace("'", "\\'")
        return f"<item>{text}</item>"

    write_text(path, re.sub(r"<item>.*?</item>", replace, path.read_text(encoding="utf-8")))


def export():
    selection, vectors = frozen()
    changes = selection["replacements"]
    replacements = {r["old_id"]: r["id"] for r in changes}
    ids = (MODEL / "ids.txt").read_text(encoding="utf-8").splitlines()
    baseline = ids.copy()
    for row in changes:
        assert ids[row["position"]] in (row["id"], row["old_id"])
        baseline[row["position"]] = row["old_id"]
    assert sha(("\n".join(baseline) + "\n").encode()) == selection["base_ids_sha256"]
    ids = [replacements.get(key, key) for key in ids]
    head = bytearray((MODEL / "text-vectors.bin").read_bytes())
    for index, row in enumerate(changes):
        start = row["position"] * STRIDE
        head[start:start + STRIDE] = vectors[index * STRIDE:(index + 1) * STRIDE]
    assert sha(head) == selection["matrix_sha256"]
    (MODEL / "text-vectors.bin").write_bytes(head)
    write_text(MODEL / "ids.txt", "\n".join(ids) + "\n")
    for group in COUNTS:
        path = MODEL / f"{group}.txt"
        pool = [replacements.get(key, key) for key in path.read_text(encoding="utf-8").splitlines()]
        write_text(path, "\n".join(pool) + "\n")
    translations = json.loads((DATA / "translations.json").read_text(encoding="utf-8"))
    canonical = MAIN / "res/values/doodle_ids.xml"
    assert items(canonical) in (baseline, ids)
    replace_items(canonical, {r["position"]: r["id"] for r in changes})
    for locale in next(iter(translations.values())):
        path = MAIN / f"res/{locale}/doodles.xml"
        replace_items(path, {ids.index(key): names[locale] for key, names in translations.items() if locale in names})
    folder = MAIN / "assets/references"
    with zipfile.ZipFile(DATA / "artwork.zip") as archive:
        for row in changes:
            data = archive.read(f"inputs/{row['id']}.png")
            assert sha(data) == row["png_sha256"]
            (folder / f"{row['id']}.png").write_bytes(data)
            (folder / f"{row['old_id']}.png").unlink(missing_ok=True)
    prefix, notices = read_credits()
    for row in changes:
        notices.pop(row["old_id"], None)
        notices[row["id"]] = (
            f"{row['german_term']} / {row['model_term']} [{row['id']}]\n"
            f"{row['author']} · {row['license']}\n{row['source']}"
        )
    # The corrections come last, because they replace drawings of both exports.
    for key, (data, credit) in corrections().items():
        (folder / f"{key}.png").write_bytes(data)
        notices[key] = f"{notices[key].splitlines()[0]}\n{credit}"
    assert set(notices) == set(ids)
    write_text(CREDITS, prefix + "\n\n" + "\n\n".join(notices[k] for k in sorted(notices)) + "\n")
    write_text(MODEL / "manifest.json", json.dumps(model_manifest(), indent=2) + "\n")
    check()


def check():
    selection, vectors = frozen()
    changes = selection["replacements"]
    ids = (MODEL / "ids.txt").read_text(encoding="utf-8").splitlines()
    assert len(ids) == len(set(ids)) == 950
    assert not {r["old_id"] for r in changes}.intersection(ids)
    assert sha((MODEL / "ids.txt").read_bytes()) == selection["ids_sha256"]
    assert json.loads((MODEL / "manifest.json").read_text(encoding="utf-8")) == model_manifest()
    head = (MODEL / "text-vectors.bin").read_bytes()
    assert len(head) == len(ids) * STRIDE and sha(head) == selection["matrix_sha256"]
    for i, row in enumerate(changes):
        position = row["position"]
        assert ids[position] == row["id"]
        assert head[position * STRIDE:(position + 1) * STRIDE] == vectors[i * STRIDE:(i + 1) * STRIDE]
    changed = {r["position"] for r in changes}
    retained = b"".join(head[i * STRIDE:(i + 1) * STRIDE] for i in range(950) if i not in changed)
    assert sha(retained) == selection["retained_matrix_sha256"]
    pools = []
    for group, count in COUNTS.items():
        pool = (MODEL / f"{group}.txt").read_text(encoding="utf-8").splitlines()
        assert len(pool) == len(set(pool)) == count
        assert all(r["id"] in pool for r in changes if r["difficulty"] == group)
        pools += pool
    assert len(set(pools)) == len(pools) == 950 and set(pools) == set(ids)
    assert items(MAIN / "res/values/doodle_ids.xml") == ids
    translations = json.loads((DATA / "translations.json").read_text(encoding="utf-8"))
    for locale in next(iter(translations.values())):
        labels = items(MAIN / f"res/{locale}/doodles.xml")
        assert len(labels) == 950 and all(labels)
        for key, names in translations.items():
            if locale in names:
                assert labels[ids.index(key)] == names[locale]
    pictures = MAIN / "assets/references"
    assert {p.stem for p in pictures.glob("*.png")} == set(ids)
    redrawn = corrections()
    for row in changes:
        if row["id"] not in redrawn:
            assert sha((pictures / f"{row['id']}.png").read_bytes()) == row["png_sha256"], row["id"]
    _, notices = read_credits()
    assert set(notices) == set(ids)
    for key, (data, credit) in redrawn.items():
        assert (pictures / f"{key}.png").read_bytes() == data, key
        assert notices[key].split("\n", 1)[1] == credit, key
    print(f"Family catalog: 19 replacements, 931 unchanged text rows, 950 references with {len(redrawn)} corrections, "
          "nine locales verified")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--export", action="store_true")
    export() if parser.parse_args().export else check()
