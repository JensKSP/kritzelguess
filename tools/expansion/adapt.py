"""Fit the drawing adapter on QuickDraw and independent symbols. No handheld file is read."""

import csv
import gzip
import hashlib
import io
import json
import sys

import cairosvg
import numpy as np
from handheld import PILOT, ROOT, WORK
from PIL import Image, ImageOps

sys.path.insert(0, str(ROOT / "tools"))
from evaluate_tinyclip import render_image, session

MODEL = ROOT / "build/model-comparison/vitamin"
ASSETS = ROOT / "datasets/expansion-pilot/archive"
PROOF = ROOT / "datasets/expansion-pilot"
EXTRA = {
    "mirror": ["mirror-round", "mirror-rectangular", "mirror-mirror"],
    "volcano": ["smoking-volcano"],
    "cheese": ["cheese-wedge"],
    "corn_on_the_cob": ["ear-of-corn", "corn"],
    "refrigerator": ["fridge"],
    "pencil_sharpener": ["pencil_sharpener_2"],
    "thermometer": ["clinical-thermometer", "medical-thermometer"],
    "wheelchair": ["manual-wheelchair"],
    "pumpkin": ["jack-o-lantern"],
    "goose": ["canadian-goose"],
    "wrench": ["monkey-wrench"],
    "grasshopper": ["locust"],
    "eagle": ["eagle-head"],
}


def unit(x):
    return x / np.maximum(np.linalg.norm(x, axis=-1, keepdims=True), 1e-8)


def pixels(image):
    x = np.asarray(image.convert("RGB"), np.float32) / 255
    return (
        (x - np.float32([0.48145466, 0.4578275, 0.40821073]))
        / np.float32([0.26862954, 0.26130258, 0.27577711])
    ).transpose(2, 0, 1)[None]


def normalize_icon(svg):
    image = Image.open(
        io.BytesIO(
            cairosvg.svg2png(bytestring=svg, output_width=384, output_height=384)
        )
    ).convert("RGBA")
    paper = Image.new("RGB", image.size, "white")
    paper.paste(image, mask=image.getchannel("A"))
    ink = ImageOps.invert(paper.convert("L")).point(lambda x: 255 if x > 28 else 0)
    if not ink.getbbox():
        raise ValueError("Empty symbol")
    glyph = paper.convert("L").crop(ink.getbbox())
    glyph.thumbnail((186, 186), Image.Resampling.LANCZOS)
    out = Image.new("L", (224, 224), 255)
    out.paste(glyph, ((224 - glyph.width) // 2, (224 - glyph.height) // 2))
    return out


def supports():
    source = ROOT / "build/catalog-artwork"
    packs = {
        p: json.loads((source / (p + ".json")).read_text())
        for p in ["tabler", "lucide", "game-icons", "openmoji"]
    }
    mulberry = {
        p.stem: p for p in (source / "mulberry").rglob("*.svg") if "EN" in p.parts
    }
    frozen = json.loads(
        gzip.decompress(
            (ROOT / "datasets/reference-artwork/catalog.json.gz").read_bytes()
        )
    )["items"]
    encoder = session(MODEL / "vision.onnx")
    result, metadata = [], []

    def add(label, name, image):
        result.append(encoder.run(None, {"pixel_values": pixels(image)})[0][0])
        metadata.append(
            {
                "id": label,
                "source": name,
                "input_sha256": hashlib.sha256(
                    image.convert("RGB").tobytes()
                ).hexdigest(),
            }
        )

    for item in frozen:
        lab = item["candidate_id"]
        if lab not in PILOT:
            continue
        add(
            lab,
            item["variant"],
            render_image({"drawing": [list(zip(*s)) for s in item["strokes"]]}),
        )
        for key in [lab.replace("_", "-"), *EXTRA.get(lab, [])]:
            for pack, data in packs.items():
                entry = data["icons"].get(key)
                if not entry or f"{pack}/{key}" == item["variant"]:
                    continue
                w, h = [entry.get(n, data.get(n, 16)) for n in ["width", "height"]]
                svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}">{entry["body"]}</svg>'.encode()
                add(lab, pack + "/" + key, normalize_icon(svg))
            key = key.replace("-", "_")
            if key in mulberry and "mulberry/" + key != item["variant"]:
                add(lab, "mulberry/" + key, normalize_icon(mulberry[key].read_bytes()))
    return np.stack(result), metadata


def main():
    rows = list(csv.DictReader((ROOT / "datasets/catalog-candidates.csv").open()))
    ids = json.loads((WORK / "order.json").read_text())
    assert ids == [row["candidate_id"] for row in rows] and not any(
        r["quickdraw_label"] for r in rows if r["candidate_id"] in PILOT
    )
    texts = np.load(WORK / "texts.npy")
    by_qd = {
        r["quickdraw_label"].lower().replace("_", " "): i
        for i, r in enumerate(rows)
        if r["quickdraw_label"]
    }
    ref = json.loads((MODEL / "report-reference.json").read_text())
    known = ref["candidate_labels"][:345]
    qd = np.load(MODEL / "catalog/image-embeddings.npy").reshape(345, 20, -1)
    assert qd.shape == (345, 20, 384)
    used = [i for i, k in enumerate(known) if k in by_qd]
    y = np.array([by_qd[known[i]] for i in used])
    # Residual ridge regression aligns finger-sketch features with text. All text rows remain active.
    train = qd[used, :10].reshape(-1, 384)
    expected = np.repeat(texts[y], 10, axis=0)
    alignment = np.eye(384) + np.linalg.solve(
        train.T @ train + 4 * np.eye(384), train.T @ (expected - train)
    )
    weights = (texts @ alignment.T).astype(np.float32)
    icons, meta = supports()
    # Learn a residual score per pilot concept from independent symbol designs with
    # a ridge least-squares classifier and negative QuickDraw examples. Keep a bias.
    ix = np.array([ids.index(m["id"]) for m in meta])
    neg = train[::3]
    X = np.concatenate([icons, neg])
    X = np.column_stack([X, np.ones(len(X))])
    target = np.zeros((len(X), len(PILOT)))
    pilot_indices = [ids.index(k) for k in PILOT]
    for i, index in enumerate(ix):
        target[i, pilot_indices.index(index)] = 1
    head = np.linalg.solve(X.T @ X + np.eye(X.shape[1]) * 0.35, X.T @ target)
    bias = np.zeros(len(ids), np.float32)
    weights[pilot_indices] += 0.35 * head[:-1].T
    bias[pilot_indices] = 0.35 * head[-1]
    ASSETS.mkdir(exist_ok=True, parents=True)
    PROOF.mkdir(exist_ok=True, parents=True)
    (ASSETS / "ids.txt").write_text("\n".join(ids) + "\n")
    weights.astype("<f4").tofile(ASSETS / "weights.bin")
    bias.tofile(ASSETS / "bias.bin")
    groups = {
        key: [
            r["candidate_id"]
            for r in rows
            if r["candidate_id"] in PILOT and r["provisional_group"] == group
        ]
        for key, group in zip(
            ["easy", "medium", "difficult"], ["leicht", "mittel", "schwer"]
        )
    }
    (ASSETS / "pools.json").write_text(json.dumps(groups, indent=2))
    control = qd[used, 10:].reshape(-1, 384)
    labels = np.repeat(y, 10)
    ranks = (control @ weights.T + bias).argmax(1)
    info = {
        "classes": len(ids),
        "pilot": list(PILOT),
        "groups": groups,
        "development_symbols": meta,
        "quickdraw_training": len(train),
        "control_n": len(labels),
        "control_top1": int((ranks == labels).sum()),
        "control_to_pilot": int(np.isin(ranks, pilot_indices).sum()),
        "control_text_only_top1": int(((control @ texts.T).argmax(1) == labels).sum()),
        "hashes": {
            f.name: hashlib.sha256(f.read_bytes()).hexdigest()
            for f in [
                MODEL / "vision.onnx",
                ASSETS / "ids.txt",
                ASSETS / "weights.bin",
                ASSETS / "bias.bin",
            ]
        },
    }
    (PROOF / "development.json").write_text(json.dumps(info, indent=2) + "\n")
    print({k: v for k, v in info.items() if k not in ["development_symbols", "hashes"]})


if __name__ == "__main__":
    main()
