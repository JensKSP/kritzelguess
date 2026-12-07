"""Frozen full reference revisions, development sketches and the untouched evaluation split."""

import csv
import gzip
import hashlib
import io
import json
import zipfile

import numpy as np
from adapt import render_image
from PIL import Image
from screen_950 import (
    OUT,
    ROOT,
    VISION_SHA,
    WORK,
    digest,
    pixels,
    session,
    text_features,
)

DEST = OUT / "top5"
CACHE = ROOT / "build/catalog-top5"


def read(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream, delimiter=";"))


def write(name, rows):
    with (DEST / name).open("w", encoding="utf-8-sig", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]), delimiter=";")
        writer.writeheader()
        writer.writerows(rows)


def artwork():
    with zipfile.ZipFile(DEST / "zeichnungen.zip") as archive:
        for row in json.loads(archive.read("index.json")):
            image = Image.open(
                io.BytesIO(archive.read("inputs/" + row["asset"] + ".png"))
            ).convert("RGB")
            assert hashlib.sha256(image.tobytes()).hexdigest() == row["input_sha256"]
            yield row, image


def encoder():
    assert digest(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx") == VISION_SHA
    return session(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx")


def embedding(model, image):
    rgb = hashlib.sha256(image.tobytes()).hexdigest()
    cached = WORK / "features" / VISION_SHA / (rgb + ".npy")
    if not cached.exists():
        np.save(cached, model.run(None, {"pixel_values": pixels(image)})[0][0])
    return np.load(cached)


def prepare():
    CACHE.mkdir(parents=True, exist_ok=True)
    rows = json.loads((WORK / "rows.json").read_text())
    base = len(rows)
    positions = {r["candidate_id"]: i for i, r in enumerate(rows)}
    model = encoder()
    images = [
        np.load(WORK / "features" / VISION_SHA / (r["sha"] + ".npy")) for r in rows
    ]
    for row, image in artwork():
        key = row["candidate_id"]
        feature = embedding(model, image)
        values = dict(row, sha=row["input_sha256"])
        if key in positions:
            i = positions[key]
            rows[i]["revision"] = values
            images[i] = feature
        else:
            assert row["origin"] == "Neu"
            positions[key] = len(rows)
            rows.append(values)
            images.append(feature)
    assert len({r["german_prompt"].casefold() for r in rows}) == len(rows)
    bank = np.concatenate((np.load(WORK / "texts.npy"), text_features(rows[base:])))
    np.save(CACHE / "bank.npy", bank)
    scores = np.stack(images) @ bank.T
    np.save(CACHE / "pool.npy", scores)
    (CACHE / "woerter.json").write_text(json.dumps(rows, ensure_ascii=False))


def sketches(split):
    records = json.loads(
        gzip.decompress((DEST / (split + "-skizzen.json.gz")).read_bytes())
    )
    for r in records:
        yield r, render_image(r)


def load():
    return (
        json.loads((CACHE / "woerter.json").read_text()),
        np.load(CACHE / "bank.npy"),
        np.load(CACHE / "pool.npy"),
    )


if __name__ == "__main__":
    prepare()
