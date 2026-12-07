"""Publish the hit distribution and an illustrated workbook for every measured guess."""

import csv
import io
from collections import Counter, defaultdict

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt
import xlsxwriter
from handheld_950 import drawings, symbols
from screen_950 import GROUPS, OUT, references
from select_950 import write_csv


def read(name):
    with (OUT / name).open(encoding="utf-8-sig", newline="") as file:
        return list(csv.DictReader(file, delimiter=";"))


def distribution(sample, field="Rang"):
    counts = Counter(min(11, int(row[field])) for row in sample)
    return [counts[i] for i in range(1, 12)]


def rank_table(sources):
    rows = []
    for label, (sample, field) in sources.items():
        groups = {
            "Alle": sample,
            **{g: [r for r in sample if r["Stufe"] == g] for g in GROUPS},
        }
        for group, subset in groups.items():
            total = len(subset)
            if not total:
                continue
            hits = 0
            for i, count in enumerate(distribution(subset, field), 1):
                if i <= 10:
                    hits += count
                rows.append(
                    {
                        "Bildsatz": label,
                        "Stufe": group,
                        "Bilder": total,
                        "Erster_richtiger_Tipp": str(i) if i <= 10 else ">10",
                        "Anzahl": count,
                        "Anteil_Prozent": round(100 * count / total, 2),
                        "Bis_dahin_erkannt": hits,
                        "Kumuliert_Prozent": round(100 * hits / total, 2),
                    }
                )
    return rows


def histogram(core, phone):
    fig, axes = plt.subplots(2, 1, figsize=(10, 6.1), layout="constrained")
    fig.suptitle(
        "Bei welchem Tipp erscheint der gesuchte Begriff?",
        fontsize=17,
        fontweight="bold",
    )
    for ax, data, title, hue in zip(
        axes,
        [core, phone],
        ["Ausgewählte Referenzzeichnungen", "Unabhängige Handyzeichnungen"],
        ["#24536b", "#aa6135"],
    ):
        counts = distribution(data)
        bars = ax.bar(range(11), counts, color=[hue] * 10 + ["#777778"], width=0.76)
        ax.bar_label(bars, fontsize=10, padding=3)
        ax.set_ylim(0, max(counts) * 1.24)
        ax.set_ylabel("Bilder")
        ax.set_title(
            f"{title} · {len(data)} Bilder · 950 mögliche Antworten",
            loc="left",
            fontsize=12,
        )
        ax.set_xticks(range(11), [*map(str, range(1, 11)), "verfehlt"])
        ax.spines[["top", "right"]].set_visible(False)
        ax.set_axisbelow(True)
        ax.grid(axis="y", alpha=0.17)
    axes[1].set_xlabel("Position des richtigen Begriffs in der Rangliste")
    fig.savefig(OUT / "treffer-nach-tipp.png", dpi=150)
    plt.close(fig)


def illustrated(book, title, names, records, images, header):
    sheet = book.add_worksheet(title)
    sheet.freeze_panes(1, 2)
    sheet.autofilter(0, 0, len(records), len(names) + 1)
    sheet.write_row(0, 0, ["Begriff", "Geprüfte Zeichnung", *names], header)
    sheet.set_row(0, 31)
    sheet.set_column(0, 0, 25)
    sheet.set_column(1, 1, 19)
    for j, key in enumerate(names, 2):
        width = 24
        if key in {
            "Rang",
            "Stufe",
            "Bayern",
            "Herkunft",
            "Handy Top 10",
            "Zweitbildrang",
        }:
            width = 15
        if key in {"Bildquelle", "Quelldatei", "RGB_SHA256", "Original_SHA256"}:
            width = 43
        sheet.set_column(j, j, width)
    center = book.add_format({"valign": "vcenter"})
    for n, (r, image) in enumerate(zip(records, images, strict=True), 1):
        sheet.set_row(n, 49)
        sheet.write(n, 0, r["Begriff"], center)
        content = io.BytesIO()
        image.convert("L").save(content, "PNG")
        sheet.insert_image(
            n,
            1,
            r["ID"] + ".png",
            {
                "image_data": content,
                "x_scale": 0.275,
                "y_scale": 0.275,
                "x_offset": 9,
                "y_offset": 1,
                "object_position": 4,
                "description": r["Begriff"],
            },
        )
        for j, key in enumerate(names, 2):
            val = r.get(key, "")
            if key in {"Rang", "Zweitbildrang", "Rang_im_Suchpool"} and val != "":
                val = int(val)
            sheet.write(n, j, val, center)


def workbook(core, phone, second, ranks):
    book = xlsxwriter.Workbook(
        OUT / "KritzelGuess-950.xlsx", {"strings_to_urls": False}
    )
    header = book.add_format(
        {
            "bold": True,
            "font_color": "white",
            "bg_color": "#24536b",
            "valign": "vcenter",
            "text_wrap": True,
        }
    )
    cover = book.add_worksheet("Überblick")
    cover.set_column("A:A", 33)
    cover.set_column("B:F", 18)
    cover.write_row(
        "A1",
        [
            "Geprüfte Bilder",
            "Anzahl",
            "Tipp 1",
            "Bis Tipp 3",
            "Bis Tipp 10",
            "Verfehlt",
        ],
        header,
    )
    for n, (title, subset) in enumerate(
        [
            ("Auswahlreferenzen", core),
            ("Weitere Symbolzeichnungen", second),
            ("Handyzeichnungen", phone),
        ],
        1,
    ):
        freq = distribution(subset)
        cover.write_row(
            n, 0, [title, len(subset), freq[0], sum(freq[:3]), sum(freq[:10]), freq[-1]]
        )
    note = book.add_format({"text_wrap": True, "valign": "vcenter"})
    for row, text in enumerate(
        [
            "Alle drei Bildsätze wurden auf dem Entwicklungsrechner gegen dieselben 950 Antworten gemessen. Die drei Schwierigkeitsstufen sind vorläufig.",
            "Die Auswahl beruht auf einer Referenzzeichnung je Begriff. Ein Tipp entspricht einer Position in der Rangliste für das fertige Bild.",
            "Bei der Gegenprobe wurden Handyzeichnungen und Zweitbilder erst nach Festlegung der 950 Begriffe bewertet. Leere Felder bedeuten, dass für den Begriff kein solches Bild getestet wurde.",
            "Bilder stammen aus den in den Detailblättern angegebenen Quellen. Lizenzhinweise und Urheber sind im zugehörigen Datensatz dokumentiert.",
        ],
        5,
    ):
        cover.merge_range(row, 0, row, 5, text, note)
        cover.set_row(row, 33)
    cover.insert_image(
        "A11", str(OUT / "treffer-nach-tipp.png"), {"x_scale": 0.52, "y_scale": 0.52}
    )
    tab = book.add_worksheet("Häufigkeiten")
    tab.write_row(0, 0, list(ranks[0]), header)
    tab.set_row(0, 28)
    tab.set_column(0, 0, 31)
    tab.set_column(1, 7, 23)
    for i, r in enumerate(ranks, 1):
        tab.write_row(i, 0, list(r.values()))
    tab.autofilter(0, 0, len(ranks), len(ranks[0]) - 1)
    tab.freeze_panes(1, 2)
    phone_hits = defaultdict(list)
    for r in phone:
        phone_hits[r["ID"]].append(int(r["Rang"]) <= 10)
    alt_ranks = {r["ID"]: int(r["Rang"]) for r in second}
    images = {r["candidate_id"]: img.convert("L") for r, img, *_ in references()}
    tips = [f"Tipp_{k}" for k in range(1, 11)]
    for group in GROUPS:
        subset = [r for r in core if r["Stufe"] == group]
        for r in subset:
            hits = phone_hits[r["ID"]]
            r["Handy Top 10"] = f"{sum(hits)}/{len(hits)}" if hits else ""
            r["Zweitbildrang"] = alt_ranks.get(r["ID"], "")
        illustrated(
            book,
            group.capitalize(),
            [
                "Rang",
                "Herkunft",
                "Handy Top 10",
                "Zweitbildrang",
                *tips,
                "ID",
                "Englischer_Modellbegriff",
                "Bayern",
                "Rang_im_Suchpool",
                "Bildquelle",
                "Urheber",
                "Bildlizenz",
                "RGB_SHA256",
            ],
            subset,
            [images[r["ID"]] for r in subset],
            header,
        )
    for title, results, provider in [
        ("Gegenprobe Handy", phone, drawings),
        ("Gegenprobe Zweitbilder", second, symbols),
    ]:
        pictures = {r["sha256"]: img for r, img in provider()}
        illustrated(
            book,
            title,
            ["Rang", "Stufe", *tips, "ID", "Quelldatei", "Original_SHA256"],
            results,
            [pictures[r["Original_SHA256"]] for r in results],
            header,
        )
    book.close()


def main():
    core = read("katalog.csv")
    phone = read("gegenprobe-handy.csv")
    second = read("gegenprobe-zweitbilder.csv")
    ranks = rank_table(
        {
            "Auswahlreferenzen": (core, "Rang"),
            "Handyzeichnungen": (phone, "Rang"),
            "Handyzeichnungen neuer Begriffe": (
                [x for x in phone if x["Herkunft"] == "Neu"],
                "Rang",
            ),
            "Zweitbilder neuer Begriffe": (second, "Rang"),
            "Gesamter Suchpool": (read("suchpool.csv"), "Rang_im_Suchpool"),
        }
    )
    write_csv("treffer-nach-tipp.csv", ranks)
    histogram(core, phone)
    workbook(core, phone, second, ranks)


if __name__ == "__main__":
    main()
