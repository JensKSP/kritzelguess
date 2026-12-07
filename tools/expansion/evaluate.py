"""Score frozen held-out drawings with both heads, preserving every prediction and error."""

import gzip
import json

import numpy as np
from adapt import ASSETS, MODEL, PROOF, ROOT, WORK, pixels, render_image, session


def main():
    encoder = session(MODEL / "vision.onnx")
    ids = (ASSETS / "ids.txt").read_text().splitlines()
    w = np.fromfile(ASSETS / "weights.bin", dtype="<f4").reshape(len(ids), -1)
    b = np.fromfile(ASSETS / "bias.bin", dtype="<f4")
    texts = np.load(WORK / "texts.npy")
    rows = json.loads(
        gzip.decompress(
            (ROOT / "datasets/expansion-pilot/archive/heldout.bin").read_bytes()
        )
    )
    results = []
    for row in rows:
        image = render_image({"drawing": [list(zip(*s)) for s in row["strokes"]]})
        feature = encoder.run(None, {"pixel_values": pixels(image)})[0][0]
        scores = w @ feature + b
        ranks = np.argsort(-scores)
        results.append(
            {k: row[k] for k in ["label", "source", "sha256"]}
            | {
                "top3": [ids[i] for i in ranks[:3]],
                "rank": int(np.where(ranks == ids.index(row["label"]))[0][0]) + 1,
                "text_only_top1": ids[np.argmax(texts @ feature)],
            }
        )
    (PROOF / "heldout-host.json").write_text(json.dumps(results, indent=2) + "\n")
    print(
        len(results),
        sum(r["rank"] == 1 for r in results),
        sum(r["label"] == r["text_only_top1"] for r in results),
    )


if __name__ == "__main__":
    main()
