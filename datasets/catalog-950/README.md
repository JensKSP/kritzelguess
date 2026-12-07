# KritzelGuess Worttest mit 950 Antworten

Die weiterentwickelte Auswahl mit fünf Tipps, überarbeiteten Zeichnungen und freier Blindprobe steht im [Fünf-Tipp-Worttest](top5/README.md).

150 leichte, 300 mittlere und 500 schwere Zeichenbegriffe bilden drei getrennte Mengen. Die Schwierigkeit ist eine redaktionelle Einstufung für den Spieltest. Gemessen wurde auf dem Entwicklungsrechner. Der neue Katalog ist ein Mess- und Testdatensatz.

## Ergebnisse lesen

- [Excel-Arbeitsmappe](KritzelGuess-950.xlsx) mit den vorgelegten Zeichnungen, allen zehn Tipps, Gegenproben und Häufigkeiten.
- [Histogramm](treffer-nach-tipp.png) und [Zahlentabelle](treffer-nach-tipp.csv). Je Bild zählt die erste Position seines Zielbegriffs genau einmal. „>10“ fasst alle späteren Positionen zusammen. Die Tabelle enthält zusätzlich kumulierte Treffer, Prozentwerte und die einzelnen Stufen.
- [Wortliste](katalog.csv) mit dem exakten englischen Modellbegriff, beiden Rängen, den zehn deutschen Vorhersagen gegen die 950, Bildquelle und Prüfsumme.
- [Suchpool](suchpool.csv) mit allen 1.287 geprüften Begriffen einschließlich ausgeschiedener Motive. Der dortige Rang bezieht sich auf alle 1.287 Antwortmöglichkeiten. [Messprotokoll](messung.json).

## Auswahl und Messverfahren

Ausgangspunkt waren die 1.050 vorhandenen Referenzbilder, 26 fertige Reservebilder und 211 zusätzliche, vor der Modellauswertung visuell geprüfte Motive. Für die neuen Motive wurden vollständige Vektorgrafiken gewählt. Unklare Motive wurden bei der Sichtprüfung aussortiert, etwa eine Wade beim mehrdeutigen englischen Begriff „calf“. Die Originaldatei und das vollständige gerenderte Modellbild sind eingefroren.

ViTamin-S verwendet seinen ursprünglichen Bild- und Textencoder. Jedes Bild wird zentriert mit schwarzer Linie auf weißem Grund gerendert, mit Seitenverhältnis, zehn Prozent Rand pro Seite und 224 × 224 Pixeln. Die drei bestehenden Textschablonen sind für alle Begriffe identisch. Sie lauten „a sketch of a {}“, „a drawing of a {}“ und „a doodle of a {}“. Die normierten Textvektoren werden gemittelt und erneut normiert. Das Skalarprodukt mit dem Bildvektor bestimmt die Rangfolge. Bei exaktem Gleichstand gilt die ursprüngliche Reihenfolge. Die 1.050 bisherigen Zielränge wurden zunächst gegen die alte Antwortmenge reproduziert.

1. Alle Begriffe mit allen 1.287 Antworten vergleichen. Bei 1.042 Referenzbildern liegt das Ziel unter den ersten zehn.
2. Nur unter diesen Treffern die Stufen füllen. Überlappende oder ungeeignete Motive und gleiche Bilder entfallen. Die Auswahl bevorzugt bayerische Motive, danach gute Rangbereiche und darin den Bestand.
3. Die 950 festgelegten Antworten gemeinsam gegen jedes ausgewählte Referenzbild testen. Je Bild wurden zehn frische Modellaufrufe mit denselben Pixeln verglichen. Jeder Aufruf lieferte dieselben zehn Tipps in derselben Reihenfolge.
4. Die Referenzen wurden zur Auswahl verwendet. Die zusätzlichen Gegenproben wurden erst gegen den festgelegten Katalog bewertet. Ein Tipprang für eine fertige Zeichnung misst keine Erkennungszeit während des Zeichnens.

## Gegenproben

- [Weitere Symbolzeichnungen](gegenprobe-zweitbilder.csv). Für 41 neue Begriffe lag ein visuell verschiedenes, passendes Bild einer anderen Sammlung vor. Die Geometrie wurde vor der Auswertung geprüft. 37 von 41 erreichen die Top 10.
- [Handyzeichnungen](gegenprobe-handy.csv). Für alle sieben neuen Begriffe mit direkter Namensentsprechung im Mobil-Datensatz wurden vorab je sechs Dateien reproduzierbar gezogen. Hinzu kommen die bereits eingefrorenen sechs Handyzeichnungen für jeden der 15 im Katalog verbliebenen Begriffe aus dem früheren Pilotversuch. Alle 132 Dateien zählen, einschließlich aller Fehlschläge. Im Datensatz gibt es optisch ähnliche Varianten. Die Zahl der Dateien erlaubt keinen Rückschluss auf die Zahl verschiedener zeichnender Personen.
- Von den 42 Handyzeichnungen zu neuen Begriffen erreichen 19 die Top 10. Bei den 90 Handyzeichnungen zum Bestand sind es 43. Diese Stichproben decken 22 der 950 Begriffe ab.

## Bildnachweise und Wiederholung

Die ursprünglichen Referenzen samt Urhebern und Lizenzen liegen im [Referenzarchiv](../reference-artwork/README.md). Für das Korallenriff gilt die [separat eingefrorene Originalzeichnung](../expansion-pilot/catalog-screen/korallenriff.svg). Die Archive [neue Referenzen](neue-referenzen.zip) und [weitere Symbolzeichnungen](zweitbilder.zip) enthalten jeweils Original-SVGs, unveränderte Prüfeingaben, Einzelnachweise, Quellrevisionen und Lizenzhinweise. Die Umzeichnung in schwarze Konturen ist eine Bearbeitung unter der jeweiligen Bildlizenz.

Die Handyzeichnungen stammen von Waqas Uzair, Sameen Naz und Muhammad Zubair, *Handheld Device Doodle Art Dataset*, Version 1, CC BY 4.0. Die Mittellinien und SHA-256 der Originaldateien der 42 neuen Prüfbilder liegen in [handyzeichnungen.json.gz](handyzeichnungen.json.gz), die früheren im eingefrorenen Instrumentierungstest-Asset. Die Originaldaten wurden in schwarze Linien auf Weiß umgewandelt. Die neuen sechs Dateien pro Klasse wurden aus den nach Pfad sortierten JPGs mit Python `random.Random("KritzelGuess-950-" + klassenname).sample(dateien, 6)` gewählt. [Quelle und Lizenz](https://doi.org/10.17632/72s9tyc5z8.1)

Mit der lokalen Modelltestumgebung, den eingefrorenen Referenzen und den vorhandenen ViTamin-S-Gewichten lassen sich die Ergebnisse im Projektverzeichnis wiederholen. Die Grafik benötigt Matplotlib, die Arbeitsmappe XlsxWriter. Die Modellrevision und Herkunft sind im [Quellennachweis](../expansion-pilot/SOURCES.md) dokumentiert.

```bash
export OPENBLAS_NUM_THREADS=1
python tools/expansion/screen_950.py
python tools/expansion/select_950.py
python tools/expansion/handheld_950.py
python tools/expansion/report_950.py
```
