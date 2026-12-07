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
        "Begriff",
        "Geprüftes Bild",
        "Stufe",
        "Zielrang",
        "Zielrang ohne Anpassung",
        "Entwicklungsbild",
        *[f"Tipp {i}" for i in range(1, 11)],
        "ID",
        "Quelle",
        "Urheber",
        "Lizenz",
        "Gleiche Top 10 von 10",
        "Zehn Tipps ohne Pilotanpassung",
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
        sheet = book.add_worksheet("Statistik")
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
        sheet.merge_range("A1:H1", "Zeichnungstest mit ViTamin-S", title)
        sheet.merge_range(
            "A2:H2",
            "Eine fertige Referenz pro Begriff · 1.050 mögliche Antworten · Entwicklungsrechner",
            wrap,
        )
        sheet.set_row(0, 31)
        sheet.set_row(1, 30)
        sheet.set_row(3, 29)
        sheet.write_row(
            3,
            0,
            [
                "Auswertung",
                "Bilder",
                "Rang 1",
                "Bis Rang 3",
                "Bis Rang 5",
                "Bis Rang 10",
                "Anteil bis 10",
                "Ohne Treffer bis 10",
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
            start, 0, start, 7, "Vergleich mit ViTamin-S ohne Pilotanpassung", head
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
                "Top 10 bedeutet, dass der Zielbegriff unter den zehn höchstbewerteten unterschiedlichen Antworten steht. Im Spiel zählt der erste sichtbare Tipp.",
                "24 Bilder dienten zur Anpassung des Modells. Die Zeile ohne Entwicklungsbilder ist die aussagekräftigere Referenzmessung. Eine Referenzzeichnung pro Begriff belegt keine allgemeine Spielerkennungsquote.",
                "Die 26 Reservebilder fehlen als Ziel im unveränderten Antwortkatalog. Ihre Tipps stehen im eigenen Tabellenblatt. Sie sind aus den Prozentwerten ausgenommen.",
                "Koralle und Korallenriff verwenden im Ausgangsbestand dieselben Linien. Für diese Auswertung hat das Korallenriff eine eigene vollständige Zeichnung erhalten. Alle 1.050 Hauptbilder sind verschieden.",
                "Die Bilder in dieser Arbeitsmappe sind die tatsächlich geprüften Eingaben. Die Rolle jedes Bilds und die Quellen sind in den Tabellen angegeben.",
            ],
            start,
        ):
            sheet.merge_range(n, 0, n, 7, note, wrap)
            sheet.set_row(n, 38)
        pictures(book, "Hauptbegriffe", core, artworks)
        pictures(book, "Reserve", reserve, artworks)
        sheet = book.add_worksheet("Quellen")
        sheet.set_column(0, 0, 33)
        sheet.set_column(1, 1, 120)
        sheet.write_row(0, 0, ["Lizenzhinweise", "Quelle und Text"], head)
        row = 1
        for p in sorted((ROOT / "datasets/reference-artwork/licenses").glob("*.txt")):
            sheet.write(row, 0, p.name)
            sheet.write(row, 1, p.read_text())
            row += 1
        sheet.write_row(
            row,
            0,
            [
                "Änderungen",
                "Vollständige SVG-Konturen als schwarze Linien auf Weiß gerendert, keine erkennungsabhängige Kürzung.",
            ],
        )
        sheet.write_row(
            row + 1,
            0,
            [
                "Modell",
                "ViTamin-S von Jieneng Chen, Qihang Yu, Xiaohui Shen, Alan Yuille und Liang-Chieh Chen; angepasster KritzelGuess-Klassifikationskopf.",
            ],
        )
    print(path, path.stat().st_size)


if __name__ == "__main__":
    main()
