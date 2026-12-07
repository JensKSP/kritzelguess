"""Select disjoint difficulty groups and verify each against their complete union."""

import csv
import hashlib
import json
from collections import Counter

import numpy as np
from screen_950 import (
    GROUPS,
    MODEL,
    OUT,
    ROOT,
    VISION_SHA,
    WORK,
    digest,
    pixels,
    rank_against,
    references,
    session,
)

BAVARIAN_RESERVE = {
    "gamsbart",
    "bavarian_hat",
    "wheat_beer_glass",
    "haferl",
    "weather_house",
}
# Exclude redundant drawing prompts or source pictures depicting a different sense/object.
EDITORIAL_OMISSIONS = {
    "bavarian_hat_with_brush",
    "vcr",
    "dartboard",
    "top_hat",
    "pool_table",
    "punch_puppet",
    "fencing_mask",
    "hair_pick",
    "slime",
    "hatchet",
    "propeller",
}


def is_bavarian(row):
    return row.get("bavarian_theme") == "yes" or row["candidate_id"] in BAVARIAN_RESERVE


def select(rows, scores):
    pool = np.arange(len(rows))
    ranks = rank_against(scores, pool)
    selected, used_images = [], set()
    for group, target in GROUPS.items():
        choices = [
            i
            for i, r in enumerate(rows)
            if r["provisional_group"] == group
            and r["candidate_id"] not in EDITORIAL_OMISSIONS
            and ranks[i] <= 10
        ]
        # Prioritize the requested theme, then rank bands and continuity with the existing vocabulary.
        choices.sort(
            key=lambda i: (
                not is_bavarian(rows[i]),
                (ranks[i] - 1) // 3,
                rows[i]["origin"] == "Neu",
                ranks[i],
                i,
            )
        )
        picked = []
        for i in choices:
            if rows[i]["sha"] in used_images:
                continue
            used_images.add(rows[i]["sha"])
            picked.append(i)
            if len(picked) == target:
                break
        if len(picked) < target:
            raise ValueError(f"{group}: {len(picked)} / {target} verified")
        selected.extend(picked)
    return np.sort(selected), ranks


def write_csv(name, rows):
    with (OUT / name).open("w", encoding="utf-8-sig", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]), delimiter=";")
        writer.writeheader()
        writer.writerows(rows)


def verify():
    rows = json.loads((WORK / "rows.json").read_text())
    scores = np.load(WORK / "scores.npy")
    bank = np.load(WORK / "texts.npy")
    selected, full_ranks = select(rows, scores)
    assert len(selected) == len(set(selected)) == sum(GROUPS.values())
    ranks = rank_against(scores, selected)
    assert ranks[selected].max() <= 10
    assert digest(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx") == VISION_SHA
    model = session(ROOT / "KritzelGuess/src/main/assets/ml/vision.onnx")
    finalists = set(selected)
    results, audit = [], []
    names = [r["german_prompt"] for r in rows]
    text_vectors = bank[selected]
    for i, (row, image, source, author, license, origin) in enumerate(references()):
        assert rows[i]["candidate_id"] == row["candidate_id"]
        sha = hashlib.sha256(image.tobytes()).hexdigest()
        assert rows[i]["sha"] == sha
        rank = int(full_ranks[i])
        audit.append(
            {
                "ID": row["candidate_id"],
                "Begriff": names[i],
                "Stufe": row["provisional_group"],
                "Herkunft": origin,
                "Rang_im_Suchpool": rank,
                "Ausgewählt": "ja" if i in finalists else "nein",
            }
        )
        if i not in finalists:
            continue
        model_input = {"pixel_values": pixels(image)}
        feature_cache = WORK / "features" / VISION_SHA / (sha + ".npy")
        expected = np.argsort(-(text_vectors @ np.load(feature_cache)), kind="stable")[
            :10
        ]
        for repeat in range(10):
            # Fresh CPU model calls on the same finished image, no sampling or augmentation.
            feature = model.run(None, model_input)[0][0]
            ranking = np.argsort(-(text_vectors @ feature), kind="stable")[:10]
            if not np.array_equal(expected, ranking):
                raise ValueError(
                    f"Different top 10 for {names[i]}, repetition {repeat + 1}"
                )
        ids = selected[expected].tolist()
        assert ids[int(ranks[i]) - 1] == i
        results.append(
            {
                "Begriff": names[i],
                "Stufe": row["provisional_group"],
                "Rang": int(ranks[i]),
                "Herkunft": origin,
                "Englischer_Modellbegriff": row["english_concept"],
                **{f"Tipp_{k}": names[j] for k, j in enumerate(ids, 1)},
                "ID": row["candidate_id"],
                "Top10_IDs": "|".join(rows[j]["candidate_id"] for j in ids),
                "Rang_im_Suchpool": rank,
                "Identische_Top10_von_10": 10,
                "Bayern": "ja" if is_bavarian(row) else "nein",
                "Bildquelle": source,
                "Urheber": author,
                "Bildlizenz": license,
                "RGB_SHA256": sha,
            }
        )
        if len(results) % 100 == 0:
            print("Evaluated:", len(results), flush=True)
    results.sort(
        key=lambda row: (list(GROUPS).index(row["Stufe"]), row["Begriff"].casefold())
    )
    assert Counter(r["Stufe"] for r in results) == GROUPS
    write_csv("katalog.csv", results)
    write_csv("suchpool.csv", audit)
    stats = {}
    for group in [*GROUPS, "gesamt"]:
        sample = [r for r in results if group == "gesamt" or r["Stufe"] == group]
        stats[group] = {
            **{f"Top_{k}": sum(r["Rang"] <= k for r in sample) for k in (1, 3, 5, 10)},
            **dict(Counter(r["Herkunft"] for r in sample)),
        }
    proof = {
        "modell": "ViTamin-S Zero-Shot",
        "vision_onnx_sha256": VISION_SHA,
        "text_checkpoint_sha256": digest(MODEL / "pytorch_model.bin"),
        "antworten": len(selected),
        "suchpool": len(rows),
        "wiederholungen_pro_finalbild": 10,
        "gruppen": stats,
    }
    (OUT / "messung.json").write_text(
        json.dumps(proof, ensure_ascii=False, indent=2) + "\n"
    )
    print(stats, flush=True)


if __name__ == "__main__":
    verify()
