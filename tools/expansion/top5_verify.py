"""Fresh reference inference and paired evaluation on disjoint freehand sketches."""

import argparse
import gzip
import hashlib
import json
from collections import Counter

import numpy as np
from handheld_950 import drawings, symbols
from screen_950 import GROUPS, OUT, pixels, references
from top5_data import DEST, artwork, embedding, encoder, load, read, sketches, write


def reference_images():
    updated = {r["candidate_id"]: img for r, img in artwork()}
    for r, img, *_ in references():
        key = r["candidate_id"]
        yield key, updated.pop(key, img)
    yield from updated.items()


def order(answers, feature):
    return np.argsort(-(answers @ feature), kind="stable")


def selected():
    rows, bank, _ = load()
    ids = [r["candidate_id"] for r in rows]
    frozen = json.loads((DEST / "auswahl.json").read_text())["ids"]
    picked = set(frozen)
    assert frozen == [k for k in ids if k in picked]
    assert len(set(frozen)) == len(frozen) == 950
    indices = np.array([ids.index(k) for k in frozen])
    return [rows[i] for i in indices], bank[indices]


def verify_refs():
    rows, answers = selected()
    ids = [r["candidate_id"] for r in rows]
    by_id = {k: i for i, k in enumerate(ids)}
    old = {r["ID"]: r for r in read(OUT / "katalog.csv")}
    model = encoder()
    results = []
    for key, image in reference_images():
        if key not in by_id:
            continue
        i = by_id[key]
        term = rows[i]
        art = term.get("revision", term)
        sha = hashlib.sha256(image.tobytes()).hexdigest()
        assert sha == art["sha"]
        args = {"pixel_values": pixels(image)}
        top = order(answers, model.run(None, args)[0][0])[:10]
        for _ in range(9):
            assert np.array_equal(top, order(answers, model.run(None, args)[0][0])[:10])
        if i not in top[:5]:
            raise ValueError(f"{key} missed top five after fresh inference")
        oldrow = old.get(key, {})
        results.append(
            {
                "ID": key,
                "Begriff": term["german_prompt"],
                "Stufe": term["provisional_group"],
                "Rang": top.tolist().index(i) + 1,
                "Vorher": oldrow.get("Rang", ""),
                "Änderung": "Aufgenommen"
                if key not in old
                else "Zeichnung ersetzt"
                if oldrow["RGB_SHA256"] != sha
                else "Beibehalten",
                **{f"Tipp_{k}": rows[j]["german_prompt"] for k, j in enumerate(top, 1)},
                "Modellbegriff": term["english_concept"],
                "Quelle": art["source"],
                "Urheber": art["author"],
                "Lizenz": art["license"],
                "RGB_SHA256": sha,
                "Gleiche_Rangfolge_von_10": 10,
            }
        )
        if len(results) % 200 == 0:
            print("References", len(results), flush=True)
    results.sort(
        key=lambda r: (list(GROUPS).index(r["Stufe"]), r["Begriff"].casefold())
    )
    assert (
        Counter(r["Stufe"] for r in results) == GROUPS
        and len({r["RGB_SHA256"] for r in results}) == 950
    )
    write("katalog.csv", results)
    print("Ranks", Counter(r["Rang"] for r in results), flush=True)


def comparison():
    all_rows, bank, _ = load()
    previous = {r["ID"] for r in read(OUT / "katalog.csv")}
    old_idx = [i for i, r in enumerate(all_rows) if r["candidate_id"] in previous]
    oldrows = [all_rows[i] for i in old_idx]
    rows, newbank = selected()
    models = [
        (name, slices, {r["candidate_id"]: i for i, r in enumerate(terms)}, terms)
        for name, slices, terms in [
            ("Alt", bank[old_idx], oldrows),
            ("Neu", newbank, rows),
        ]
    ]
    model = encoder()

    def historical():
        for name, provider in (
            ("Handy bisher", drawings),
            ("Zweitbilder bisher", symbols),
        ):
            for r, img in provider():
                yield {"id": r["label"], "collection": name, "source": r["source"]}, img

    dev_keys = {
        (r["collection"], r["source"])
        for r in json.loads(
            gzip.decompress((DEST / "dev-skizzen.json.gz").read_bytes())
        )
    }
    for dataset, name in [
        (sketches("blind"), "blindprobe"),
        (historical(), "kontrollbilder"),
    ]:
        result = []
        for r, image in dataset:
            if name == "blindprobe":
                assert (r["collection"], r["source"]) not in dev_keys
            if not any(r["id"] in pos for _, _, pos, _ in models):
                continue
            f = embedding(model, image)
            item = {
                "Bildsatz": r["collection"],
                "ID": r["id"],
                "Quelldatei": r["source"],
                "Begriff": "",
                "Stufe": "",
                "Rang_Alt": "",
                "Rang_Neu": "",
                "Erster_Tipp_Alt": "",
                "Erster_Tipp_Neu": "",
                "Top5_Neu": "",
            }
            for title, slices, pos, terms in models:
                if r["id"] not in pos:
                    continue
                i = pos[r["id"]]
                rank = order(slices, f)
                item["Begriff"] = terms[i]["german_prompt"]
                item["Stufe"] = terms[i]["provisional_group"]
                item["Rang_" + title] = int(np.flatnonzero(rank == i)[0]) + 1
                item["Erster_Tipp_" + title] = terms[rank[0]]["german_prompt"]
                if title == "Neu":
                    item["Top5_Neu"] = " | ".join(
                        terms[j]["german_prompt"] for j in rank[:5]
                    )
            result.append(item)
        assert len({(r["Bildsatz"], r["ID"], r["Quelldatei"]) for r in result}) == len(
            result
        )
        write(name + ".csv", result)
        print(name, len(result), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("evaluation", choices=["references", "held-out", "referenzen", "blindprobe"])
    if parser.parse_args().evaluation in ("references", "referenzen"):
        verify_refs()
    else:
        comparison()
