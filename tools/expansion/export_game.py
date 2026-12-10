"""Export the measured five-guess model head, word pools, images and offline artwork credits."""

import hashlib
import json
import shutil

import numpy as np
from family_catalog import export as export_family_catalog, write_text
from top5_data import DEST, ROOT, load, read
from top5_verify import reference_images

MAIN = ROOT / "KritzelGuess/src/main"
ASSETS = MAIN / "assets"
MODEL = ASSETS / "ml"
GROUP = {"leicht": "easy", "mittel": "medium", "schwer": "hard"}


def export():
    rows, bank, _ = load()
    positions = {r["candidate_id"]: i for i, r in enumerate(rows)}
    words = {r["ID"]: r for r in read(DEST / "katalog.csv")}
    ids = json.loads((DEST / "auswahl.json").read_text(encoding="utf-8"))["ids"]
    assert len(set(ids)) == 950 and set(ids) == set(words)
    head = bank[[positions[k] for k in ids]].astype("<f4")
    assert head.shape == (950, 384) and np.allclose(
        np.linalg.norm(head, axis=1), 1, atol=1e-5
    )
    head.tofile(MODEL / "text-vectors.bin")
    write_text(MODEL / "ids.txt", "\n".join(ids) + "\n")
    for group, filename in GROUP.items():
        labels = [k for k in ids if words[k]["Stufe"] == group]
        write_text(MODEL / (filename + ".txt"), "\n".join(labels) + "\n")
    folder = ASSETS / "references"
    folder.mkdir(exist_ok=True)
    for path in folder.glob("*.png"):
        if path.stem not in words:
            path.unlink()
    for k, img in reference_images():
        if k not in words:
            continue
        assert hashlib.sha256(img.tobytes()).hexdigest() == words[k]["RGB_SHA256"]
        img.convert("L").save(folder / (k + ".png"), optimize=True)
    assert {f.stem for f in folder.glob("*.png")} == set(ids)
    credits = []
    for r in sorted(words.values(), key=lambda x: x["ID"]):
        credits.append(
            f"{r['Begriff']} / {r['Modellbegriff']} [{r['ID']}]\n{r['Urheber']} · {r['Lizenz']}\n{r['Quelle']}"
        )
    prefix = "All reference illustrations are rendered as black lines on white. Each derivative is provided under the artwork license listed below. Lucide includes Feather icons by Cole Bemis (MIT). Mulberry Symbols were originally designed by Garry Paxton.\n\n"
    art = ASSETS / "licenses/artwork"
    art.mkdir(parents=True, exist_ok=True)
    for src in (ROOT / "datasets/reference-artwork/licenses").iterdir():
        shutil.copyfile(src, art / src.name)
    write_text(art / "credits.txt", prefix + "\n\n".join(credits) + "\n")
    export_family_catalog()
    print(len(ids), "labels and references, normalized text vectors", head.shape)


if __name__ == "__main__":
    export()
