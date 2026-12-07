"""Measure phone drawings that played no part in selecting the 950-word vocabulary."""

import gzip
import hashlib
import io
import json
import zipfile

import numpy as np
from adapt import render_image
from PIL import Image
from screen_950 import OUT, ROOT, WORK, pixels, session
from select_950 import select, write_csv

EARLIER = ROOT / "datasets/expansion-pilot/archive/heldout.bin"
NEW = OUT / "handyzeichnungen.json.gz"


def drawings():
    for path in (EARLIER, NEW):
        for row in json.loads(gzip.decompress(path.read_bytes())):
            image = render_image({"drawing": [list(zip(*s)) for s in row["strokes"]]})
            yield row, image


def symbols():
    with zipfile.ZipFile(OUT / "zweitbilder.zip") as archive:
        for record in json.loads(archive.read("index.json")):
            key = record["candidate_id"]
            image = Image.open(
                io.BytesIO(archive.read("inputs/" + key + ".png"))
            ).convert("RGB")
            assert hashlib.sha256(image.tobytes()).hexdigest() == record["input_sha256"]
            yield (
                {
                    "label": key,
                    "source": record["source"],
                    "sha256": record["svg_sha256"],
                },
                image,
            )


def main():
    rows = json.loads((WORK / "rows.json").read_text())
    indices, _ = select(rows, np.load(WORK / "scores.npy"))
    bank = np.load(WORK / "texts.npy")[indices]
    words = [rows[i] for i in indices]
    positions = {r["candidate_id"]: i for i, r in enumerate(words)}
    model = session(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx")
    for dataset, filename in (
        (drawings(), "gegenprobe-handy.csv"),
        (symbols(), "gegenprobe-zweitbilder.csv"),
    ):
        result = evaluate(dataset, positions, words, bank, model)
        write_csv(filename, result)
        print(filename, len(result), sum(r["Rang"] <= 10 for r in result), flush=True)


def evaluate(dataset, positions, words, bank, model):
    result = []
    for sample, image in dataset:
        key = sample["label"]
        if key not in positions:
            continue
        i = positions[key]
        feature = model.run(None, {"pixel_values": pixels(image)})[0][0]
        order = np.argsort(-(bank @ feature), kind="stable")
        for _ in range(9):
            again = model.run(None, {"pixel_values": pixels(image)})[0][0]
            assert np.array_equal(
                order[:10], np.argsort(-(bank @ again), kind="stable")[:10]
            )
        rank = int(np.where(order == i)[0][0]) + 1
        result.append(
            {
                "Begriff": words[i]["german_prompt"],
                "ID": key,
                "Herkunft": words[i]["origin"],
                "Stufe": words[i]["provisional_group"],
                "Rang": rank,
                **{
                    f"Tipp_{k}": words[j]["german_prompt"]
                    for k, j in enumerate(order[:10], 1)
                },
                "Quelldatei": sample["source"],
                "Original_SHA256": sample["sha256"],
            }
        )
    return result


if __name__ == "__main__":
    main()
