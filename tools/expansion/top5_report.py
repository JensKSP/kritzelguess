"""Publish paired sketch results and a reviewable workbook with exact model inputs."""

import hashlib
import json
from collections import Counter, defaultdict

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import xlsxwriter
from report_950 import illustrated
from screen_950 import GROUPS, OUT, VISION_SHA, references
from top5_data import DEST, read, write
from top5_verify import reference_images


def summary(label, group, version, rows, field):
    present = [r for r in rows if r[field] != ""]
    freq = Counter(min(6, int(r[field])) for r in present)
    return {
        "Bildsatz": label,
        "Stufe": group,
        "Katalog": version,
        "Begriffe": len({r["ID"] for r in present}),
        "Bilder": len(present),
        **{f"Tipp_{k}": freq[k] for k in range(1, 6)},
        "Bis_Tipp_5": len(present) - freq[6],
        "Verfehlt": freq[6],
        "Trefferquote_Prozent": round(100 * (len(present) - freq[6]) / len(present), 1)
        if present
        else "",
    }


def summarize(core, old, blind, extra):
    def subset(rows, group):
        return [r for r in rows if group == "Alle" or r["Stufe"] == group]

    result = []
    for group in ["Alle", *GROUPS]:
        for version, rows in [("Neu", core), ("Alt", old)]:
            result.append(
                summary(
                    "Referenzzeichnungen", group, version, subset(rows, group), "Rang"
                )
            )
        for source in [blind, extra]:
            for label in sorted({r["Bildsatz"] for r in source}):
                cohort = [r for r in subset(source, group) if r["Bildsatz"] == label]
                matched = [r for r in cohort if r["Rang_Alt"] and r["Rang_Neu"]]
                for version in ["Alt", "Neu"]:
                    result.append(
                        summary(label, group, version, cohort, "Rang_" + version)
                    )
                    result.append(
                        summary(
                            label + " · gemeinsame Begriffe",
                            group,
                            version,
                            matched,
                            "Rang_" + version,
                        )
                    )
    return result


def plot(stats):
    fig, axes = plt.subplots(3, 1, figsize=(8.6, 7.3), layout="constrained")
    fig.suptitle("When does the correct prompt appear?", fontweight="bold", fontsize=16)
    for ax, kind, color in zip(
        axes,
        ["Referenzzeichnungen", "Handy", "QuickDraw"],
        ["#24536b", "#ad6333", "#536b45"],
        strict=True,
    ):
        row = next(
            r
            for r in stats
            if r["Bildsatz"] == kind and r["Stufe"] == "Alle" and r["Katalog"] == "Neu"
        )
        counts = [row[f"Tipp_{k}"] for k in range(1, 6)] + [row["Verfehlt"]]
        bars = ax.bar(range(6), counts, width=0.65, color=[color] * 5 + ["#777778"])
        ax.bar_label(bars, padding=2)
        ax.set_ylim(0, 1.3 * max(counts))
        ax.set_axisbelow(True)
        ax.grid(axis="y", alpha=0.16)
        ax.set_xticks(range(6), ["1", "2", "3", "4", "5", "missed after 5"])
        title = {"Referenzzeichnungen": "References", "Handy": "Held-out phone drawings", "QuickDraw": "Held-out QuickDraw"}[kind]
        ax.set_title(
            f"{title} · {row['Bilder']} images · {row['Begriffe']} terms",
            loc="left",
            fontsize=11,
        )
        ax.set_ylabel("Images")
        ax.spines[["top", "right"]].set_visible(False)
    axes[-1].set_xlabel("Rank of the correct prompt among 950 answers")
    fig.savefig(DEST / "histogramm.png", dpi=145)
    plt.close(fig)


def examples_figure(chosen, images):
    keys = ["white_sausages_in_tureen", "alphorn", "beer_wagon"]
    originals = {
        row["candidate_id"]: img
        for row, img, *_ in references()
        if row["candidate_id"] in keys
    }
    fig, axes = plt.subplots(2, 3, figsize=(7.5, 4.3), layout="constrained")
    for j, key in enumerate(keys):
        row = chosen[key]
        for ax, img, version, rank in (
            (axes[0, j], originals[key], "Before", row["Vorher"]),
            (axes[1, j], images[key], "After", row["Rang"]),
        ):
            ax.imshow(img, cmap="gray", vmin=0, vmax=255)
            ax.set_xlabel(f"{version} · guess {rank}")
            ax.set_xticks([])
            ax.set_yticks([])
            ax.spines[:].set_visible(False)
        axes[0, j].set_title(row["Modellbegriff"], fontsize=11, fontweight="bold")
    fig.savefig(DEST / "zeichnungen-im-vergleich.png", dpi=145)
    plt.close(fig)


def table(book, name, rows, header):
    sh = book.add_worksheet(name)
    sh.freeze_panes(1, 2)
    sh.write_row(0, 0, list(rows[0]), header)
    for i, r in enumerate(rows, 1):
        for j, (k, v) in enumerate(r.items()):
            if k in {"Rang_Alt", "Rang_Neu", "Rang_vorher", "Rang_Ersatz"} and v != "":
                v = int(v)
            sh.write(i, j, v)
    sh.autofilter(0, 0, len(rows), len(rows[0]) - 1)
    sh.set_row(0, 28)
    for j, k in enumerate(rows[0]):
        width = 24 if k in ("Begriff", "ID", "Bisher", "Ersatz") else 17
        if k in {"Quelldatei", "Top5_Neu", "Grund", "Bildsatz"}:
            width = 50
        sh.set_column(j, j, width)
    return sh


def main():
    core = read(DEST / "katalog.csv")
    old = read(OUT / "katalog.csv")
    blind = read(DEST / "blindprobe.csv")
    extra = read(DEST / "kontrollbilder.csv")
    oldmap = {r["ID"]: r for r in old}
    newmap = {r["ID"]: r for r in core}
    filtered = json.loads((DEST / "auswahl.json").read_text())
    assert set(filtered["ids"]) == set(newmap)
    # Guard against accidentally combining output from different selection runs.
    assert all(bool(r["Rang_Neu"]) == (r["ID"] in newmap) for r in blind + extra)
    stats = summarize(core, old, blind, extra)
    write("statistik.csv", stats)
    plot(stats)
    changes = [
        {
            "Stufe": oldmap[a]["Stufe"],
            "Bisher": oldmap[a]["Begriff"],
            "Rang_vorher": oldmap[a]["Rang"],
            "Ersatz": newmap[b]["Begriff"],
            "Rang_Ersatz": newmap[b]["Rang"],
            "Grund": reason,
        }
        for a, b, reason in filtered["changes"]
    ]
    write("austausch.csv", changes)
    book = xlsxwriter.Workbook(
        DEST / "KritzelGuess-950-Top5.xlsx", {"strings_to_urls": False}
    )
    header = book.add_format(
        {
            "bold": True,
            "font_color": "white",
            "bg_color": "#24536b",
            "valign": "vcenter",
        }
    )
    overview = table(
        book,
        "Overview",
        [
            r
            for r in stats
            if r["Stufe"] == "Alle" and "gemeinsame" not in r["Bildsatz"]
        ],
        header,
    )
    overview.insert_image(
        "A15", str(DEST / "histogramm.png"), {"x_scale": 0.55, "y_scale": 0.55}
    )
    table(book, "Replacements", changes, header)
    table(book, "Statistics", stats, header)
    examples = defaultdict(list)
    for r in blind:
        if r["Rang_Neu"]:
            examples[(r["ID"], r["Bildsatz"])].append(int(r["Rang_Neu"]) <= 5)
    images = {k: im.convert("L") for k, im in reference_images() if k in newmap}
    examples_figure(newmap, images)
    overview.insert_image(
        "G15",
        str(DEST / "zeichnungen-im-vergleich.png"),
        {"x_scale": 0.55, "y_scale": 0.55},
    )
    for group in GROUPS:
        chosen = [r for r in core if r["Stufe"] == group]
        for r in chosen:
            assert (
                hashlib.sha256(images[r["ID"]].convert("RGB").tobytes()).hexdigest()
                == r["RGB_SHA256"]
            )
            for medium in ["Handy", "QuickDraw"]:
                hits = examples[r["ID"], medium]
                r[medium + " blind"] = f"{sum(hits)}/{len(hits)}" if hits else ""
        illustrated(
            book,
            group.capitalize(),
            [
                "Rang",
                "Änderung",
                "Vorher",
                "Handy blind",
                "QuickDraw blind",
                *[f"Tipp_{k}" for k in range(1, 6)],
                "ID",
                "Modellbegriff",
                "Quelle",
                "Urheber",
                "Lizenz",
                "RGB_SHA256",
            ],
            chosen,
            [images[r["ID"]] for r in chosen],
            header,
        )
    table(book, "Held-out drawings", blind, header)
    table(book, "Previous controls", extra, header)
    book.close()
    print(
        "Verified selection",
        hashlib.sha256((DEST / "auswahl.json").read_bytes()).hexdigest(),
        VISION_SHA,
    )


if __name__ == "__main__":
    main()
