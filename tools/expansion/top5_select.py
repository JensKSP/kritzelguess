"""Replace weak references and prefer evidence from freehand examples for exchanges."""

import json
from collections import Counter, defaultdict

import numpy as np
from screen_950 import GROUPS, OUT, rank_against
from select_950 import EDITORIAL_OMISSIONS, is_bavarian
from top5_data import DEST, embedding, encoder, load, read, sketches


def development(rows, bank):
    per_term = defaultdict(list)
    positions = {r["candidate_id"]: i for i, r in enumerate(rows)}
    model = encoder()
    for r, image in sketches("dev"):
        if r["id"] in positions:
            per_term[positions[r["id"]]].append(
                (r["collection"], embedding(model, image))
            )
    return {
        i: (np.stack([v for _, v in sample]) @ bank.T, [k for k, _ in sample])
        for i, sample in per_term.items()
    }


def dev_quality(index, competition, evidence):
    if index not in evidence:
        return None
    matrix, kinds = evidence[index]
    # The test vocabulary can contain prospective replacements that are not yet selected.
    ranks = 1 + (matrix[:, competition] > matrix[:, [index]]).sum(axis=1)
    rates = {k: float(np.mean(ranks[np.array(kinds) == k] <= 5)) for k in set(kinds)}
    return min(rates.values())


def select():
    rows, bank, scores = load()
    before = read(OUT / "katalog.csv")
    old = {r["ID"]: r for r in before}
    ids = [r["candidate_id"] for r in rows]
    original = np.array([i for i, k in enumerate(ids) if k in old])
    rank = rank_against(scores, original)
    evidence = development(rows, bank)
    historical = defaultdict(list)
    for name in ("gegenprobe-handy.csv", "gegenprobe-zweitbilder.csv"):
        for r in read(OUT / name):
            historical[r["ID"]].append(int(r["Rang"]) <= 5)
    # A previously demonstrated contradiction warrants a swap when a stronger freehand-backed
    # replacement fits the same difficulty group. Never look at the new blind samples here.
    quality = {i: dev_quality(i, original, evidence) for i in range(len(rows))}
    selected = set(original.tolist())
    changes = []

    def exchange(outgoing, incoming, reason):
        selected.remove(outgoing)
        selected.add(incoming)
        changes.append((ids[outgoing], ids[incoming], reason))

    def candidates(group):
        used = {rows[k].get("revision", rows[k])["sha"] for k in selected}
        return [
            i
            for i, r in enumerate(rows)
            if i not in selected
            and r["provisional_group"] == group
            and ids[i] not in (EDITORIAL_OMISSIONS | {"hexagon", "octagon"})
            and r.get("revision", r)["sha"] not in used
        ]

    for group in GROUPS:
        # Keep replacements with observed human mistakes out of the rotation.
        poor = sorted(
            [
                i
                for i in original
                if rows[i]["provisional_group"] == group
                and historical[ids[i]]
                and not all(historical[ids[i]])
            ],
            key=lambda i: (np.mean(historical[ids[i]]), -len(historical[ids[i]]), i),
        )
        for i in poor:
            options = [
                j
                for j in candidates(group)
                if j not in original
                and quality[j] is not None
                and quality[j] >= 0.75
                and quality[j] > np.mean(historical[ids[i]])
                and rank[j] <= 5
            ]
            if not options:
                continue
            j = min(
                options, key=lambda j: (-quality[j], -len(evidence[j][1]), rank[j], j)
            )
            exchange(
                i, j, "Ersatz mit stärkerer freier Zeichenerkennung in der Entwicklung"
            )

    # Keep strong existing terms and the three difficulty quotas. On every trial swap
    # recompute ranks across all 950. Accept only strict progress on violations.
    def cost(ranks, indices):
        excess = np.maximum(0, ranks[np.array(sorted(indices))] - 5)
        return (int((excess > 0).sum()), int(excess.sum()))

    while True:
        competition = np.array(sorted(selected))
        rank = rank_against(scores, competition)
        current = cost(rank, selected)
        if current == (0, 0):
            break
        # Every candidate rank changes by at most one on a single swap.
        offenders = sorted(
            (i for i in selected if rank[i] > 5),
            key=lambda i: (is_bavarian(rows[i]), -rank[i], i),
        )
        best = None
        for i in offenders:
            opts = sorted(
                (
                    j
                    for j in candidates(rows[i]["provisional_group"])
                    if rank[j] <= 5
                    and (quality[j] is None or quality[j] >= 0.75)
                    and ids[j] not in {a for a, _, _ in changes}
                ),
                key=lambda j: (
                    quality[j] != 1.0,
                    quality[j] is None,
                    -(quality[j] or 0),
                    rank[j],
                    j,
                ),
            )
            for j in opts:
                kept = np.array(sorted((selected - {i}) | {j}))
                changed = (
                    rank
                    - (scores[:, i] > scores.diagonal())
                    + (scores[:, j] > scores.diagonal())
                )
                # Stable tie order in the exact computation is authoritative.
                if (scores[:, i] == scores.diagonal()).sum() > 1 or (
                    scores[:, j] == scores.diagonal()
                ).sum() > 1:
                    changed = rank_against(scores, kept)
                progress = cost(changed, kept)
                if progress >= current:
                    continue
                preference = (
                    is_bavarian(rows[i]),
                    progress,
                    quality[j] != 1.0,
                    quality[j] is None,
                    -(quality[j] or 0),
                    rank[j],
                    i,
                    j,
                )
                if best is None or preference < best[0]:
                    best = (preference, i, j)
        if not best:
            raise ValueError(f"No improving swap for {current}")
        _, i, j = best
        exchange(i, j, "Referenz außerhalb der ersten fünf Tipps")
    assert Counter(rows[i]["provisional_group"] for i in selected) == GROUPS
    result = {"ids": [ids[i] for i in sorted(selected)], "changes": changes}
    (DEST / "auswahl.json").write_text(
        json.dumps(result, ensure_ascii=False, indent=2) + "\n"
    )
    print(
        "Wechsel",
        len(changes),
        "Revisionen",
        [(ids[i], int(rank[i])) for i in sorted(selected) if "revision" in rows[i]],
        flush=True,
    )
    print(
        "Entwicklungsbelege",
        Counter(
            quality[i]
            for i in selected - set(original.tolist())
            if quality[i] is not None
        ),
    )


if __name__ == "__main__":
    select()
