# KritzelGuess Worttest mit fünf Tipps

Die korrigierte Wortliste enthält 150 leichte, 300 mittlere und 500 schwere Begriffe. Bei jeder Messung konkurrieren alle 950 Antworten miteinander. Die Stufen sind redaktionell eingeteilt. Der Test läuft auf dem Entwicklungsrechner mit dem unveränderten ViTamin-S. Ein Tipp bezeichnet die Position in der Rangliste für das fertige Bild. Der Test misst keine Sekunden während des Zeichnens.

## Im Android-Spiel geprüft

Das Hauptspiel liefert denselben ViTamin-S-Encoder, 950 Textvektoren und die 950 geprüften PNG-Dateien aus. Auf dem Samsung Galaxy S25 (SM-S931B, Android 17) hat der Instrumentierungstest jede verpackte Referenz geladen und gegen alle 950 IDs ausgewertet. Das Histogramm stimmte mit dem Entwicklungsrechner überein.

| Rang des Zielbegriffs | 1 | 2 | 3 | 4 | 5 | Später |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Referenzzeichnungen | 626 | 166 | 93 | 35 | 30 | 0 |

Modell und Wortmatrix belegen zusammen 89.825.447 Byte. Eine Stichprobe nach dem Öffnen des Debug-Hauptspiels auf dem S25 ergab 241.185 KiB PSS für den gesamten App-Prozess. Der Test lässt sich mit `BundledRecognitionTest` wiederholen. Die unten dokumentierte unabhängige Handy-Blindprobe misst, wie gut sich die Auswahl auf andere Zeichnungen überträgt.

## Auswahl und Zeichnungen

Von den 950 bisherigen Referenzen standen 28 auf Rang 6 bis 9. Für unklare Bilder wurden vollständige Vektorzeichnungen überarbeitet oder aus einer anderen Sammlung gewählt. Beispielsweise waren beim ersten Entwurf der Weißwurst die Gefäßkonturen prägnanter als die Würste. Für die nächste Fassung wurden zwei deutlich getrennte Würste mit abgebundenen Enden gezeichnet. Beide Fassungen waren vor ihrer jeweiligen Bewertung vollständig. Der Begriff und seine englische Modellbeschreibung blieben gleich.

Der Suchpool umfasste 1.351 Begriffe. Auch freie Skizzen flossen diesmal in die Auswahl ein. Vier vorab gezogene Beispiele pro verfügbarer Entwicklungsklasse lieferten Hinweise auf mögliche Ersatzwörter. Bei mehreren Sammlungen zählt die schwächere Trefferquote. Beim Austausch von Begriffen mit schwachen früheren Gegenproben mussten mindestens drei von vier Entwicklungsskizzen pro verfügbarer Sammlung unter die ersten fünf kommen und die frühere Quote übertreffen. Bei reinen Referenzfehlern kamen auch neue Motive ohne belegte Handyskizzen zum Einsatz. Die Prüfliste hält diesen Unterschied fest. Besonders gestaltete Eingabetexte, Training oder eine Klasseneinschränkung nach Schwierigkeit wurden für diesen Vergleich nicht verwendet.

Insgesamt wurden 26 Begriffe ausgetauscht. Elf beibehaltene Begriffe bekamen neue Referenzbilder, sieben weitere überarbeitete Bilder gehören zu neu aufgenommenen Begriffen. [Zeichnungen im Vorher-nachher-Vergleich](zeichnungen-im-vergleich.png). Die fertige Auswahl liegt in [auswahl.json](auswahl.json). [Austauschtabelle](austausch.csv) und [bebilderte Arbeitsmappe](KritzelGuess-950-Top5.xlsx) zeigen die Änderungen. Die Arbeitsmappe enthält auch die Hand- und QuickDraw-Treffer je geprüftem Begriff. Leere Felder bezeichnen fehlende Prüfbilder. [Wortliste und Modellantworten](katalog.csv)

## Welche Aussage die Zahlen tragen

- Für jede der 950 festgelegten Referenzen wurden zehn frische Modellaufrufe mit identischen Pixeln ausgeführt. Anhand der RGB-Prüfsummen, der Rangfolge und des Quellenverzeichnisses lässt sich jede Referenz zuordnen. Das Kriterium ist höchstens Rang fünf.
- Die Blindprobe enthält sechs zusätzliche, bei der Auswahl unbenutzte Zeichnungsdateien je verfügbarer Klasse und Sammlung. Die gleichen Dateien wurden gegen den früheren und den neuen Katalog ausgewertet. Für 295 verschiedene Begriffe des neuen Katalogs liegen solche Bilder vor. Wo der Zielbegriff in einem der Kataloge fehlt, bleibt der dortige Rang leer. Die Statistik zeigt zusätzlich den direkten Vergleich nur auf gemeinsamen Begriffen. [Einzelergebnisse](blindprobe.csv) · [Histogramm](histogramm.png) · [Statistik nach Stufe und Bildsatz](statistik.csv)
- **Handyzeichnungen.** Der neue Katalog erreicht 98 von 234 innerhalb von fünf Tipps, der frühere 96 von 270. Für die unveränderten 36 gemeinsamen Begriffe sind es 86 beziehungsweise 87 von denselben 216 Bildern. Die Zusammensetzung der Begriffsmengen wirkt sich also auf die Gesamtquote aus.
- **QuickDraw.** Der neue Katalog erreicht 711 von 1.608, der frühere 681 von 1.572. Auf denselben 1.566 Zeichnungen zu 261 gemeinsamen Begriffen sind es 682 beziehungsweise 681 Treffer. QuickDraw enthält kurze, teilweise bereits beim früheren Spieltreffer beendete Skizzen. Sie zählen als freie Gegenprobe und werden nicht als fertige Spielvorlage verwendet.
- Frühere Handy- und Symbolgegenproben sind in dieser Runde Entwicklungshinweise. Ihre erneute Messung steht [getrennt von der Blindprobe](kontrollbilder.csv). Mehrere Dateien können optisch ähnliche Varianten sein. Eine Trennung nach zeichnender Person ist mit den vorliegenden Metadaten nicht belegt.

## Quellen und reproduzierbare Messung

Die bisherigen Referenzen und Textvektoren folgen dem [vorangegangenen Worttest](../README.md). Das [Bildarchiv](zeichnungen.zip) enthält für die zusätzlichen und überarbeiteten Kandidaten vollständige SVG-Quellen, exakt vorgelegte PNGs sowie ein Verzeichnis mit Urheber, Lizenz und Prüfsummen je Werk. Die Umzeichnung in schwarze Konturen übernimmt die jeweilige Bildlizenz. Eigene Zeichnungen sind unter der MIT-Lizenz freigegeben.

Die Mobilzeichnungen stammen aus dem *Handheld Device Doodle Art Dataset*, Version 1, Waqas Uzair, Sameen Naz und Muhammad Zubair, CC BY 4.0. Aus den sortierten JPG-Pfaden jeder Quellklasse wurden nach Ausschluss der früheren Stichprobe mit `random.Random("KritzelGuess-Top5-" + quellklasse).sample(dateien, 10)` vier Entwicklungs- und sechs Blinddateien gezogen. Die schwarze Mittellinie wurde aus dem vollständigen Raster gewonnen. Dateipfade und Prüfsummen liegen bei den Zeichnungen. [Datensatz und Lizenz](https://doi.org/10.17632/72s9tyc5z8.1)

Die QuickDraw-Linien stammen von Google und den Teilnehmenden an Quick, Draw!, CC BY 4.0. Die Zuordnung folgt den hinterlegten Modellklassen. Einzelne Quellbegriffe sind weiter gefasst, etwa „helmet“ für Fahrradhelm. Aus den lokal verfügbaren Kandidaten je zugeordneter Klasse wurden zuerst alle Schlüssel des früheren ViTamin-Modellvergleichs ausgeschlossen. Die verbleibenden Zeichnungen wurden nach `key_id` sortiert und mit `random.Random("KritzelGuess fünf " + quickdraw_label).sample(zeichnungen, 10)` auf vier Entwicklungs- und sechs Blindbeispiele verteilt. Die eingefrorenen [Entwicklungsbilder](dev-skizzen.json.gz) und [Blindbilder](blind-skizzen.json.gz) enthalten Zuordnung und vollständige Striche beider Sammlungen. [Datensatz und Lizenz](https://github.com/googlecreativelab/quickdraw-dataset)

Mit der lokalen Modelltestumgebung vom Projektverzeichnis aus ausführen. Für einen frischen Messcache zuerst den bestehenden 950er-Suchpool mit `tools/expansion/screen_950.py` erzeugen.

```bash
export OPENBLAS_NUM_THREADS=1
python tools/expansion/top5_data.py
python tools/expansion/top5_select.py
python tools/expansion/top5_verify.py referenzen
python tools/expansion/top5_verify.py blindprobe
python tools/expansion/top5_report.py
```
