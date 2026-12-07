"""Rank every frozen full drawing on the development CPU using the shipped pilot weights."""

import csv
import gzip
import hashlib
import json
from collections import Counter

import numpy as np
from adapt import ASSETS, PROOF, ROOT, WORK, pixels, render_image, session
from PIL import Image

OUT = PROOF / "catalog-screen"
ART = ROOT / "datasets/reference-artwork/catalog.json.gz"
K = 10


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def read_csv(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def catalog_image(item):
    if item["candidate_id"] == "coral_reef":
        with Image.open(OUT / "korallenriff-eingabe.png") as original:
            image = original.convert("RGB")
        expected = "f06429d9668c80f5fc291276e49ab520402d5a36e510a991406d966511bfc89d"
        assert hashlib.sha256(image.tobytes()).hexdigest() == expected
        return image
    return render_image({"drawing": [list(zip(*stroke)) for stroke in item["strokes"]]})


def evaluate():
    core = read_csv(ROOT / "datasets/catalog-candidates.csv")
    ids = (ASSETS / "ids.txt").read_text().splitlines()
    assert ids == [row["candidate_id"] for row in core] and len(set(ids)) == 1050
    by_id = {row["candidate_id"]: row for row in core}
    reference = json.loads(gzip.decompress(ART.read_bytes()))["items"]
    assert Counter(row["candidate_id"] for row in reference).most_common(1)[0][1] == 1
    assert set(ids) <= {row["candidate_id"] for row in reference}
    development = json.loads((PROOF / "development.json").read_text())
    for name, checksum in development["hashes"].items():
        assert (
            digest(
                (ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx")
                if name == "vision.onnx"
                else ASSETS / name
            )
            == checksum
        ), name
    seen = {row["input_sha256"] for row in development["development_symbols"]}
    encoder = session(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx")
    weights = np.fromfile(ASSETS / "weights.bin", "<f4").reshape(len(ids), 384)
    bias = np.fromfile(ASSETS / "bias.bin", "<f4")
    assert json.loads((WORK / "order.json").read_text()) == ids
    baseline = np.load(WORK / "texts.npy")
    assert baseline.shape == weights.shape
    rows = []
    for item in reference:
        assert item["visually_complete"] and all(item["strokes"])
        label = item["candidate_id"]
        image = catalog_image(item)
        feature_input = {"pixel_values": pixels(image)}
        feature = encoder.run(None, feature_input)[0][0]
        scores = weights @ feature + bias
        assert np.isfinite(scores).all()
        ranking = np.argsort(-scores, kind="stable")
        base_order = np.argsort(-(baseline @ feature), kind="stable")
        # A repeat with identical pixels must not be treated as an independent drawing.
        # Also literally check ten fresh inference calls for each reference image.
        identical = 1
        for _ in range(K - 1):
            repeated = encoder.run(None, feature_input)[0][0]
            repeated_order = np.argsort(-(weights @ repeated + bias), kind="stable")
            identical += int(np.array_equal(ranking[:K], repeated_order[:K]))
        sha = hashlib.sha256(image.tobytes()).hexdigest()
        row = by_id.get(label)
        rank = int(np.where(ranking == ids.index(label))[0][0]) + 1 if row else None
        base_rank = (
            int(np.where(base_order == ids.index(label))[0][0]) + 1 if row else None
        )
        rows.append(
            {
                "Begriff": item["prompt_de"],
                "ID": label,
                "Menge": row["provisional_group"] if row else "Reserve",
                "Im_Antwortkatalog": "ja" if row else "nein",
                "Entwicklungsbild": "ja" if sha in seen else "nein",
                "QuickDraw_Anpassungsklasse": "ja"
                if row and row["quickdraw_label"]
                else "nein",
                "Bayern": row["bavarian_theme"] if row else "",
                "Kategorie": row["category"] if row else "",
                "Rang": rank,
                "Rang_ohne_Zeichnungsanpassung": base_rank,
                "Identische_Top10_von_10": identical,
                **{
                    f"Tipp_{j}": by_id[ids[int(i)]]["german_prompt"]
                    for j, i in enumerate(ranking[:K], 1)
                },
                "Tipp_IDs": "|".join(ids[int(i)] for i in ranking[:K]),
                "Textmodell_Tipps": " · ".join(
                    by_id[ids[int(i)]]["german_prompt"] for i in base_order[:K]
                ),
                "Textmodell_Tipp_IDs": "|".join(ids[int(i)] for i in base_order[:K]),
                "Bildquelle": "original/korallenriff"
                if label == "coral_reef"
                else item["variant"],
                "Lizenz": "MIT" if label == "coral_reef" else item["license"],
                "Linien_SHA256": digest(OUT / "korallenriff.svg")
                if label == "coral_reef"
                else item["strokes_sha256"],
                "RGB_SHA256": sha,
            }
        )
        if len(rows) % 100 == 0:
            print(f"{len(rows)} / {len(reference)}", flush=True)
    return rows, development["hashes"]


def stats(rows):
    n = len(rows)
    return {
        "Bilder": n,
        **{f"Top_{k}": sum(r["Rang"] <= k for r in rows) for k in (1, 3, 5, 10)},
        **{
            f"Text_Top_{k}": sum(r["Rang_ohne_Zeichnungsanpassung"] <= k for r in rows)
            for k in (1, 3, 5, 10)
        },
        "Rang_1_bis_10": [
            sum(r["Rang"] == rank for r in rows) for rank in range(1, 11)
        ],
    }


def write_results(rows, hashes):
    OUT.mkdir(exist_ok=True, parents=True)
    summary = {}
    groups = {
        "Alle": lambda r: True,
        "Ohne Entwicklungsbilder": lambda r: r["Entwicklungsbild"] == "nein",
        "Entwicklungsbilder": lambda r: r["Entwicklungsbild"] == "ja",
        "Neue Begriffe ohne Entwicklungsbild": lambda r: (
            r["Entwicklungsbild"] == "nein"
            and r["QuickDraw_Anpassungsklasse"] == "nein"
        ),
        "QuickDraw-Anpassungsklassen": lambda r: (
            r["QuickDraw_Anpassungsklasse"] == "ja"
        ),
        **{
            word: lambda r, word=word: r["Menge"] == word
            for word in ("leicht", "mittel", "schwer")
        },
        "Bayerische Motive": lambda r: r["Bayern"] == "yes",
    }
    core = [r for r in rows if r["Rang"] is not None]
    assert len({r["RGB_SHA256"] for r in core}) == len(core) == 1050
    for name, predicate in groups.items():
        summary[name] = stats([r for r in core if predicate(r)])
    for name, subset in [
        ("begriffsrangliste", core),
        ("reserve-ohne-zielklasse", [r for r in rows if r["Rang"] is None]),
    ]:
        with (OUT / (name + ".csv")).open("w", encoding="utf-8-sig", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=list(rows[0]), delimiter=";")
            writer.writeheader()
            writer.writerows(subset)
    metadata = {
        "Antworten": len(core),
        "Reserve": len(rows) - len(core),
        "Aufrufe_Hauptbegriffe": K * len(core),
        "Hash_Korallenriff_SVG": digest(OUT / "korallenriff.svg"),
        "Aufrufe": K * len(rows),
        "Stabile_Top10_in_allen_zehn_Aufrufen": sum(
            r["Identische_Top10_von_10"] == K for r in rows
        ),
        "Hash_Gewichte_und_Reihenfolge": hashes,
        "Hash_Referenzen": digest(ART),
        "Hash_Textbaseline": digest(WORK / "texts.npy"),
        "Gruppen": summary,
    }
    (OUT / "statistik.json").write_text(
        json.dumps(metadata, ensure_ascii=False, indent=2) + "\n"
    )
    print(json.dumps(metadata, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    write_results(*evaluate())
