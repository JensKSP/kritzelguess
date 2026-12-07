"""Freeze six visually diverse held-out phone drawings per class before calling the model."""

import gzip
import hashlib
import json

import numpy as np
from handheld import PILOT, ROOT, WORK
from PIL import Image, ImageDraw, ImageOps
from skimage.measure import approximate_polygon
from skimage.morphology import skeletonize


def mask(path):
    colors = np.asarray(Image.open(path).convert("RGB"), dtype=float)
    background = np.median(
        np.concatenate([colors[0], colors[-1], colors[:, 0], colors[:, -1]]), axis=0
    )
    ink = np.max(np.abs(colors - background), axis=2) > 55
    ys, xs = np.where(ink)
    assert len(ys) > 10, path
    return ink[ys.min() : ys.max() + 1, xs.min() : xs.max() + 1]


def linework(ink):
    # Source files are completed rasters. Recover the whole centerline graph, including dots.
    # Junction traversal is deterministic; original pen order/timing cannot be recovered.
    nodes = set(zip(*np.nonzero(skeletonize(ink))))
    adjacent = {}
    for y, x in nodes:
        adjacent[(y, x)] = {
            p
            for dy in (-1, 0, 1)
            for dx in (-1, 0, 1)
            if (dx or dy)
            and (p := (y + dy, x + dx)) in nodes
            and not (dx and dy and ((y + dy, x) in nodes or (y, x + dx) in nodes))
        }
    isolated = sorted(p for p in adjacent if not adjacent[p])
    ends = sorted(p for p in adjacent if len(adjacent[p]) != 2)
    chains = [[p] for p in isolated]
    for start in ends + sorted(nodes):
        while adjacent[start]:
            path = [start]
            p = start
            while adjacent[p]:
                q = min(adjacent[p])
                adjacent[q].remove(p)
                adjacent[p].remove(q)
                path.append(q)
                p = q
                if len(adjacent[p]) != 1 or p == start:
                    break
            chains.append(path)
    return [
        [
            [int(x), int(y)]
            for y, x in (
                approximate_polygon(np.array(chain), tolerance=0.7)
                if len(chain) > 2
                else chain
            )
        ]
        for chain in chains
    ]


def diverse(rows):
    # Normalize aspect ratio only for selection, and compare both mirror orientations
    # to avoid choosing several resized/reflected versions of the same exemplar.
    thumbs = np.stack(
        [
            np.asarray(
                Image.fromarray((mask(WORK / r["file"]) * 255).astype("uint8")).resize(
                    (32, 32), Image.Resampling.BOX
                ),
                dtype=float,
            )
            / 255
            for r in rows
        ]
    )
    features = thumbs.reshape(len(rows), -1)
    features /= np.maximum(np.linalg.norm(features, axis=1, keepdims=True), 1e-8)
    other = features.reshape(-1, 32, 32)[:, :, ::-1].reshape(len(rows), -1)
    distances = 1 - np.maximum(features @ features.T, features @ other.T)
    selected = [int(distances.mean(0).argmin())]
    for _ in range(5):
        selected.append(int(distances[selected].min(0).argmax()))
    return [rows[i] for i in selected]


def main():
    src = json.loads((WORK / "samples.json").read_text())
    panel = Image.new("RGB", (640, 24 * 76), "white")
    draw = ImageDraw.Draw(panel)
    records = []
    for n, label in enumerate(PILOT):
        rows = diverse(
            sorted([r for r in src if r["label"] == label], key=lambda r: r["source"])
        )
        draw.text((0, n * 76 + 20), label, fill="black")
        for j, r in enumerate(rows):
            ink = mask(WORK / r["file"])
            strokes = linework(ink)
            im = ImageOps.invert(Image.fromarray((ink * 255).astype("uint8")))
            im.thumbnail((78, 72))
            panel.paste(im, (135 + 82 * j, n * 76))
            records.append(
                {
                    "label": label,
                    "source": r["source"],
                    "sha256": hashlib.sha256(
                        (WORK / r["file"]).read_bytes()
                    ).hexdigest(),
                    "strokes": strokes,
                }
            )
    panel.save(WORK / "heldout-contact.png")
    dest = ROOT / "datasets/expansion-pilot/archive"
    dest.mkdir(parents=True, exist_ok=True)
    (dest / "heldout.bin").write_bytes(
        gzip.compress(json.dumps(records, separators=(",", ":")).encode(), mtime=0)
    )
    print(len(records), flush=True)


if __name__ == "__main__":
    main()
