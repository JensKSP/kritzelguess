"""Measure ViTamin-S zero-shot against one shared German game vocabulary."""

import csv
import gzip
import hashlib
import io
import json
import zipfile

import numpy as np
from adapt import MODEL, ROOT, pixels, session
from PIL import Image
from screen_catalog import ART, catalog_image, digest, read_csv

OUT = ROOT / "datasets/catalog-950"
WORK = ROOT / "build/catalog-950"
LABELS = ROOT / "datasets/catalog-candidates.csv"
RESERVE = ROOT / "datasets/catalog-review-reserve.csv"
ARCHIVE = OUT / "neue-referenzen.zip"
GROUPS = {"leicht": 150, "mittel": 300, "schwer": 500}
VISION_SHA = "8fa56cf03648b938a3b97006edf3d74d5d5725191333b7ee3910d80318d30fc0"


def references(original_only=False):
    terms = read_csv(LABELS) + read_csv(RESERVE)
    frozen = {
        r["candidate_id"]: r
        for r in json.loads(gzip.decompress(ART.read_bytes()))["items"]
    }
    for index, row in enumerate(terms):
        key = row["candidate_id"]
        art = frozen[key]
        img = catalog_image(art)
        source, author, license = art["source"], art["author"], art["license"]
        if key == "coral_reef":
            source, author, license = (
                "datasets/expansion-pilot/catalog-screen/korallenriff.svg",
                "KritzelGuess contributors",
                "MIT",
            )
        if art["variant"].startswith("mulberry/"):
            license = "CC-BY-SA-4.0"
        yield (
            row,
            img,
            source,
            author,
            license,
            ("Bestand" if index < 1050 else "Reserve"),
        )
    if original_only:
        return
    with zipfile.ZipFile(ARCHIVE) as archive:
        for row in json.loads(archive.read("index.json")):
            key = row["candidate_id"]
            img = Image.open(io.BytesIO(archive.read(f"inputs/{key}.png"))).convert(
                "RGB"
            )
            assert hashlib.sha256(img.tobytes()).hexdigest() == row["input_sha256"]
            yield row, img, row["source"], row["author"], row["license"], "Neu"


def embeddings(original_only=False):
    assert digest(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx") == VISION_SHA
    model = session(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx")
    rows, images = [], []
    for row, img, source, author, license, origin in references(original_only):
        sha = hashlib.sha256(img.tobytes()).hexdigest()
        cache = WORK / "features" / VISION_SHA / (sha + ".npy")
        if not cache.is_file():
            cache.parent.mkdir(parents=True, exist_ok=True)
            np.save(cache, model.run(None, {"pixel_values": pixels(img)})[0][0])
        images.append(np.load(cache))
        rows.append(
            dict(
                row,
                source=source,
                author=author,
                license=license,
                origin=origin,
                sha=sha,
            )
        )
    return rows, np.stack(images)


def text_features(rows):
    import torch
    from compare_drawing_models import text_matrix
    from drawing_model_adapters import ViTaminAdapter, unit
    from evaluate_tinyclip import PROMPTS

    torch.set_num_threads(6)
    with torch.inference_mode():
        adapter = ViTaminAdapter(MODEL)
        names = [row["english_concept"] for row in rows]
        return unit(
            torch.stack([text_matrix(adapter, names, p) for p in PROMPTS]).mean(0)
        ).numpy()


def measure_pool():
    rows, features = embeddings()
    bank = text_features(rows)
    assert np.isfinite(features).all() and np.isfinite(bank).all()
    ids = [row["candidate_id"] for row in rows]
    assert len(set(ids)) == len(ids)
    assert len({r["german_prompt"].casefold() for r in rows}) == len(rows)
    np.save(WORK / "texts.npy", bank)
    scores = features @ bank.T
    original = np.argsort(-scores[:1050, :1050], kind="stable")
    previous_file = (
        ROOT / "datasets/expansion-pilot/catalog-screen/begriffsrangliste.csv"
    )
    with previous_file.open(encoding="utf-8-sig") as file:
        previous = {r["ID"]: r for r in csv.DictReader(file, delimiter=";")}
    for i, key in enumerate(ids[:1050]):
        rank = int(np.where(original[i] == i)[0][0]) + 1
        assert rank == int(previous[key]["Rang_ohne_Zeichnungsanpassung"]), key
        assert rows[i]["sha"] == previous[key]["RGB_SHA256"], key
    np.save(WORK / "scores.npy", scores)
    (WORK / "rows.json").write_text(json.dumps(rows, ensure_ascii=False))
    return rows, scores


def rank_against(scores, competition):
    # Stable ties follow the vocabulary order from the original sources.
    competition = np.sort(competition)
    own = scores.diagonal()[:, None]
    tied_earlier = (scores[:, competition] == own) & (
        competition < np.arange(len(scores))[:, None]
    )
    return 1 + (scores[:, competition] > own).sum(axis=1) + tied_earlier.sum(axis=1)


if __name__ == "__main__":
    measure_pool()
