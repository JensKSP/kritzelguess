"""Publish the measured catalog ranks, exact input previews and a separate reef reference."""

import csv
import gzip
import hashlib
import io
import json

import xlsxwriter
from adapt import ASSETS
from screen_catalog import ART, OUT, ROOT, catalog_image


def screen_rows(name):
    with (OUT / name).open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream, delimiter=";"))


def pictures(book, title, rows, artworks):
    sheet = book.add_worksheet(title)
    sheet.freeze_panes(1, 2)
    headings = [
        "Term",
        "Tested image",
        "Difficulty",
        "Target rank",
        "Unadapted rank",
        "Development image",
        *[f"Guess {i}" for i in range(1, 11)],
        "ID",
        "Source",
        "Author",
        "License",
        "Identical top ten in ten runs",
        "Ten guesses without pilot adaptation",
    ]
    header = book.add_format(
        {
            "bold": True,
            "font_color": "white",
            "bg_color": "#24545F",
            "valign": "vcenter",
            "text_wrap": True,
        }
    )
    cell = book.add_format({"valign": "vcenter", "text_wrap": True})
    sheet.write_row(0, 0, headings, header)
    sheet.set_row(0, 32)
    sheet.set_column(0, 0, 28)
    sheet.set_column(1, 1, 13)
    sheet.set_column(2, 5, 16)
    sheet.set_column(6, 15, 22)
    sheet.set_column(16, 16, 24)
    sheet.set_column(17, 19, 32)
    sheet.set_column(20, 20, 16)
    sheet.set_column(21, 21, 65)
    for n, r in enumerate(rows, 1):
        art = artworks[r["ID"]]
        image = catalog_image(art)
        if r["ID"] == "coral_reef":
            source, author, license = (
                "KritzelGuess · korallenriff.svg",
                "KritzelGuess contributors",
                "MIT",
            )
        else:
            source, author, license = art["source"], art["author"], art["license"]
        assert hashlib.sha256(image.tobytes()).hexdigest() == r["RGB_SHA256"]
        data = io.BytesIO()
        image.convert("L").save(data, "PNG")
        sheet.set_row(n, 55)
        sheet.write(n, 0, r["Begriff"], cell)
        sheet.insert_image(
            n,
            1,
            r["ID"] + ".png",
            {
                "image_data": data,
                "x_scale": 0.31,
                "y_scale": 0.31,
                "x_offset": 4,
                "y_offset": 2,
                "object_position": 4,
                "description": r["Begriff"],
            },
        )
        sheet.write_row(
            n,
            2,
            [
                r["Menge"],
                int(r["Rang"]) if r["Rang"] else None,
                int(r["Rang_ohne_Zeichnungsanpassung"])
                if r["Rang_ohne_Zeichnungsanpassung"]
                else None,
                r["Entwicklungsbild"],
            ],
            cell,
        )
        sheet.write(n, 21, r["Textmodell_Tipps"], cell)
        sheet.write_row(n, 6, [r[f"Tipp_{i}"] for i in range(1, 11)], cell)
        sheet.write_row(
            n,
            16,
            [r["ID"], source, author, license, int(r["Identische_Top10_von_10"])],
            cell,
        )
    sheet.autofilter(0, 0, len(rows), len(headings) - 1)


def main():
    core = screen_rows("begriffsrangliste.csv")
    reserve = screen_rows("reserve-ohne-zielklasse.csv")
    ids = [r["ID"] for r in core]
    assert ids == (ASSETS / "ids.txt").read_text().splitlines()
    data = json.loads((OUT / "statistik.json").read_text())
    artwork = json.loads(gzip.decompress(ART.read_bytes()))["items"]
    artworks = {a["candidate_id"]: a for a in artwork}
    path = OUT / "KritzelGuess-Zeichnungstest.xlsx"
    with xlsxwriter.Workbook(path, {"strings_to_urls": False}) as book:
        sheet = book.add_worksheet("Statistics")
        title = book.add_format(
            {"font_size": 18, "font_color": "#154451", "bold": True}
        )
        head = book.add_format(
            {
                "bg_color": "#24545F",
                "bold": True,
                "font_color": "white",
                "text_wrap": True,
                "valign": "vcenter",
            }
        )
        wrap = book.add_format({"text_wrap": True, "valign": "vcenter"})
        percent = book.add_format({"num_format": "0.0%"})
        sheet.set_column(0, 0, 43)
        sheet.set_column(1, 7, 14)
        sheet.freeze_panes(4, 1)
        sheet.merge_range("A1:H1", "ViTamin-S drawing evaluation", title)
        sheet.merge_range(
            "A2:H2",
            "One complete reference per term · 1,050 possible answers · development computer",
            wrap,
        )
        sheet.set_row(0, 31)
        sheet.set_row(1, 30)
        sheet.set_row(3, 29)
        sheet.write_row(
            3,
            0,
            [
                "Evaluation",
                "Bilder",
                "Rank 1",
                "By rank 3",
                "By rank 5",
                "By rank 10",
                "Top-ten percentage",
                "Outside top ten",
            ],
            head,
        )
        for n, (name, g) in enumerate(data["Gruppen"].items(), 4):
            sheet.write_row(
                n, 0, [name, g["Bilder"], *[g[f"Top_{k}"] for k in (1, 3, 5, 10)]]
            )
            sheet.write_number(n, 6, g["Top_10"] / g["Bilder"], percent)
            sheet.write_number(n, 7, g["Bilder"] - g["Top_10"])
        start = 5 + len(data["Gruppen"])
        sheet.merge_range(
            start, 0, start, 7, "Comparison with unadapted ViTamin-S", head
        )
        for n, (name, g) in enumerate(data["Gruppen"].items(), start + 1):
            sheet.write_row(
                n, 0, [name, g["Bilder"], *[g[f"Text_Top_{k}"] for k in (1, 3, 5, 10)]]
            )
            sheet.write_number(n, 6, g["Text_Top_10"] / g["Bilder"], percent)
            sheet.write_number(n, 7, g["Bilder"] - g["Text_Top_10"])
        start += 2 + len(data["Gruppen"])
        for n, note in enumerate(
            [
                "Top ten means the target is among the ten highest-ranked distinct answers. The first visible guess counts in the pilot game.",
                "The pilot used 24 images for adaptation. The row excluding development images is the stronger reference measurement. One reference per term cannot establish general gameplay accuracy.",
                "The frozen vocabulary lacks the 26 reserve targets. Their guesses appear on a separate sheet and are excluded from the percentages.",
                "Coral and coral reef shared strokes in the initial set. Coral reef received its own complete drawing for this evaluation. All 1,050 primary images are distinct.",
                "The workbook shows the actual evaluation inputs. Each sheet identifies the role and source of each image.",
            ],
            start,
        ):
            sheet.merge_range(n, 0, n, 7, note, wrap)
            sheet.set_row(n, 38)
        pictures(book, "Core terms", core, artworks)
        pictures(book, "Reserve", reserve, artworks)
        sheet = book.add_worksheet("Sources")
        sheet.set_column(0, 0, 33)
        sheet.set_column(1, 1, 120)
        sheet.write_row(0, 0, ["License notices", "Source and text"], head)
        row = 1
        for p in sorted((ROOT / "datasets/reference-artwork/licenses").glob("*.txt")):
            sheet.write(row, 0, p.name)
            sheet.write(row, 1, p.read_text())
            row += 1
        sheet.write_row(
            row,
            0,
            [
                "Modifications",
                "Complete SVG outlines rendered as black lines on white. Recognition did not truncate any drawing.",
            ],
        )
        sheet.write_row(
            row + 1,
            0,
            [
                "Model",
                "ViTamin-S by Jieneng Chen, Qihang Yu, Xiaohui Shen, Alan Yuille and Liang-Chieh Chen, with an adapted KritzelGuess classifier head.",
            ],
        )
    print(path, path.stat().st_size)


if __name__ == "__main__":
    main()
