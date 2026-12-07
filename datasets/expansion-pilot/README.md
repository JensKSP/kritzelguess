# KritzelPilot – Erkennung neuer Zeichenbegriffe

Dieser Bericht dokumentiert den separaten Versuch mit einem angepassten Klassifikationskopf. Die Spielversion verwendet den ursprünglichen ViTamin-S-Bildencoder mit 950 Textvektoren. [Modell im Hauptspiel](../../KritzelGuess/src/main/assets/ml/README.md)

Stand 7. Dezember 2026. **KritzelPilot** ist eine separate, offline spielbare Android-Testversion. Sie gibt 24 neue Zeichenaufgaben in drei disjunkten Mengen aus. Die vorläufige Einteilung aus dem bestehenden Katalog ergibt 6 leichte, 13 mittlere und 5 schwere Aufgaben. Die unveränderte Antwortmenge für jede einzelne Analyse umfasst alle 1.050 Einträge des vorhandenen Katalogs.

## Bestandsaufnahme und Wahl

| Kandidat vor diesem Pilotversuch | Entwicklungsrechner | Android vor dem Pilotversuch | Im Spiel vor dem Pilotversuch |
| --- | --- | --- | --- |
| TinyCLIP 8M | 2/60 Top-1 gegen 500 Antworten. Abgleich mit Referenzgewichten reproduzierte die Rangfolge. | Keine Messung gefunden | Nein |
| SketchCLIP | 38/60 gegen 500, skizzenspezifisch. Der Autorencode berechnet bildabhängige Textmerkmale pro Zeichnung neu. Rund 4,8 s pro Zeichnung auf der Entwicklungs-CPU. Ein zufälliger visueller Kontext fehlt im Checkpoint, Seed 1 im Vergleich. | Keine Messung gefunden | Nein |
| ViTamin-S | 33/60 gegen 500. Auf der größeren Stichprobe 1.735/6.900 gegen 500. Das bisherige Modell allein zeigte eine deutliche Schwäche bei Skizzen. | FP32-ONNX auf S25, 1.200 Analysen, Median 178,5 ms, p95 199,8 ms. Separater Benchmark. | Nein |
| SigLIP 2 B/16 | 43/60 gegen 500, bestes Ergebnis dieser kleinen Stichprobe. Verifizierter ONNX-Export, 187,6 MB für FP16-Bildencoder und 500 Textvektoren. | Keine Messung gefunden | Nein |
| Sketchformer | Gewicht mit 345 festen Ausgaben vorhanden | 5.400/6.900 Top-1 im ursprünglichen Test der bekannten Klassen | Ja, auch im früheren 85-Wörter-Prototyp |

Die damaligen 60 Zeichnungen stammten aus zwölf bekannten Kategorien. Für die damaligen 155 zusätzlichen Bezeichnungen gab es keine positiven Beispiele. In der Bestandsaufnahme fanden sich zu allen drei angefragten Kandidaten lokale Gewichte, Auswertungscode und Referenzberichte. ViTamin und SigLIP hatten zusätzlich geprüfte Bildencoder-Exporte. Die Literatur zur Skizzenrekognition war recherchiert, die Erkennung der neuen Aufgaben blieb für alle drei offen. Zu SketchCLIP und SigLIP lässt sich keine Aussage über die Geschwindigkeit auf dem S25 aus einer Entwicklungsrechner-Messung ableiten.

Für diesen Versuch fiel die Wahl auf **ViTamin-S FP32**. Sein geprüfter Android-Export passte in den sichtbaren Drei-Sekunden-Takt. Ein skizzenspezifischer Klassifikationskopf nutzt diesen Export weiter und lässt alle 1.050 Ausgaben konkurrieren. Die früheren Messungen schließen SketchCLIP und SigLIP 2 für künftige Versuche nicht aus. [Vorherige Modellverträge und Messungen](archive/model-history.md)

## Modell, Anpassung und getrennte Prüfung

- Der Bildencoder erzeugt aus vollständigen oder gerade entstehenden Linienzeichnungen einen Vektor mit 384 Merkmalen. Die ursprünglichen 1.050 Textvektoren beruhen auf drei Zeichenbeschreibungen pro englischem Begriff. Ein per Ridge-Regression gelernter linearer Anteil passt die Bild-Text-Zuordnung an Skizzen an. Ein weiterer linearer Anteil mit Bias lernt die 24 neuen Begriffe aus beschrifteten Symbolen und negativen QuickDraw-Beispielen. Beide Anteile sind in einer einzigen Gewichtsmatrix zusammengefasst. Alle 1.050 Zeilen, die Wortreihenfolge und die Gewichte sind eingefroren und gehasht.
- Zur Entwicklung dienten 2.970 bereits vorhandene QuickDraw-Einbettungen aus 297 bekannten Kategorien sowie 80 Darstellungen der neuen Begriffe aus unabhängigen Symbolquellen. Für manche neuen Aufgaben war nur eine Entwicklungszeichnung vorhanden. Bei weiteren 2.970 getrennten QuickDraw-Zeichnungen wurde die richtige bekannte Klasse in 795 Fällen zuerst geraten, gegenüber 637 mit Textvektoren allein. In 248 Fällen verdrängte ein Pilotbegriff die richtige bekannte Klasse. Diese Kontrolle nutzt die bereits vorhandenen FP16-Einbettungen. [Entwicklungsdaten, Quellen und Hashes](development.json)
- Die Abschlussprüfung verwendet ausschließlich den *Handheld Device Doodle Art Dataset*. Pro Begriff wurden 64 Dateien aus getrennten Nummernbereichen eingelesen. Für die Prüfung wurden vor der Inferenz sechs verschiedene Dateien anhand ihrer Form ausgewählt. Der Auswahlalgorithmus berücksichtigt auch Spiegelungen. Die komplette Quelle blieb aus der Anpassung ausgeschlossen. Einige Zeichnungen sind stark verzerrte Varianten, etliche sind auch für Menschen schwer zu deuten. Die Zahl der unabhängigen Urheber pro Begriff ist unbekannt. Die sechs Beispiele schätzen keine bevölkerungsweite Trefferquote.
- Die fertigen Bilder wurden als Kontaktbogen visuell geprüft und unverändert für die Auswertung festgelegt. Auch schwierige Beispiele blieben enthalten. Die Linien wurden zum Test über den Zeichenpfad als Mittellinien rekonstruiert. Die ursprüngliche Reihenfolge und der ursprüngliche Zeitverlauf der Striche liegen für diese Rasterquelle nicht vor. [Herkunft und Lizenzen](SOURCES.md)

## Ergebnisse gegen 1.050 Antworten

Auf dem Entwicklungsrechner traf der unveränderte Bildencoder mit den ursprünglichen Textvektoren **21/144** erste Antworten. Der angepasste Kopf erreichte **48/144**. Auf dem S25 traf dieselbe eingefrorene Modellversion **49/144** erste Antworten und **66/144** unter den ersten drei. Auf beiden Plattformen konkurrierten dieselben 1.050 Antworten. Die Rasterisierung verwendet auf Android Canvas und auf dem Rechner Pillow. Ein Gewinn im Spiel verlangt die richtige **erste** Antwort.

| Neue Zeichenaufgabe | Vorläufige Stufe | S25 richtig / 6 | Beispiel einer falschen ersten Antwort |
| --- | --- | ---: | --- |
| Luftballon | leicht | 2 | Auto |
| Herz | leicht | 2 | Thermometer |
| Spiegel | leicht | 0 | Keks |
| Vulkan | leicht | 0 | Berg |
| Käse | leicht | 3 | Haus |
| Maiskolben | leicht | 0 | Fisch |
| Mikroskop | mittel | 4 | Fisch |
| Kühlschrank | mittel | 0 | Buch |
| Kleiderschrank | mittel | 1 | Sofa |
| Drucker | mittel | 4 | Flugzeug |
| Spitzer | mittel | 0 | Buch |
| Thermometer | mittel | 0 | Wasserpistole |
| Avocado | mittel | 3 | Birne |
| Rollstuhl | mittel | 3 | Fahrrad |
| Kürbis | mittel | 6 | – |
| Heuschrecke | mittel | 0 | Pferd |
| Huhn | mittel | 3 | Gans |
| Gans | mittel | 5 | Fuß |
| Strauß | mittel | 0 | Gans |
| Schraubenschlüssel | schwer | 4 | Auto |
| Banjo | schwer | 0 | Schraubenschlüssel |
| Adler | schwer | 4 | Hirsch |
| Gabelstapler | schwer | 5 | Lastwagen |
| Tulpe | schwer | 0 | Wal |

Bei 14 Begriffen gab es mindestens einen Treffer, bei 13 mindestens zwei, bei zehn keinen. Damit ist eine tatsächlich größere Erkennung für einzelne neue Begriffe nachgewiesen. Die Fehlerrate begründet keine Erweiterung des spielbaren Katalogs auf 850 oder 1.050 geprüfte Begriffe. Ähnliche Silhouetten wie Vulkan/Berg und die extrem gestauchten Darstellungen im Prüfsatz sind erkennbare Fehlerquellen. Welchen Anteil daran Zeichenstil, Beschriftung und Modell haben, wurde nicht getrennt gemessen. [Alle S25-Vorhersagen](heldout-s25.json) · [Alle Rechner-Vorhersagen mit Rang](heldout-host.json)

## Messungen im Spiel

Die Test-APK verwendet dieselbe Spieloberfläche und denselben Hintergrund-Worker wie die normale App. Der Worker lädt das Modell, rastert und klassifiziert. Ein Thread-Check schützt Laden und Inferenz. Der interne Takt beträgt bei veränderter Zeichnung 500 ms. Sichtbare neue Tipps liegen mindestens drei Sekunden auseinander. Die vorhandenen ersten Wartezeiten betragen je nach Stufe drei, vier oder fünf Sekunden. Der Vergabeprozess für die Aufgaben und die Schwierigkeit erhält keinen Zugriff auf die Modellrangfolge.

- Samsung Galaxy S25 (SM-S931B), ONNX Runtime Android 1.32.0, CPU, vier Threads. Modellstart 227 ms. In der Serie von 144 vollständigen Zeichnungen: Median 145 ms, p95 189 ms, Maximum 199 ms. Dies umfasst das Rendern, die Merkmalsberechnung und die Rangliste.
- Bildencoder 88.366.247 Bytes, Kopf 1.617.000 Bytes, zusammen **89,98 MB**. Dazu kommen Text-IDs, App und Laufzeitbibliothek. Prozessspeicher PSS im Gerätetest vor Modellstart 104 MiB, unmittelbar danach 307 MiB, nach 144 Analysen 379 MiB. PSS enthält anteilig mit anderen Prozessen geteilte Speicherseiten.
- Ein dreirundiger Touch-Test lief von der Spielerauswahl bis zur Ergebnisübersicht. Für diesen Funktionstest wurde, soweit vorhanden, eine schon im separaten Gerätetest richtig klassifizierte Zeichnung des gezogenen Begriffs abgespielt. Beim Luftballon erschien nach 3,04 s „Fisch“ und nach 6,07 s „Luftballon“. Beim Kleiderschrank blieb zuletzt „Bank“, beim Gabelstapler „Traktor“. Diese beiden Runden wurden nach Auswertung der fertigen Eingabe übersprungen. Dieser Ablauf erreichte die Ergebnisübersicht und belegt einen Sieg durch reale Modellinferenz im Spiel. Die automatisierten Touch-Gesten bilden keine menschliche Spielstudie.
- Während dieser drei Runden liefen 18 Analysen mit Median 148 ms und Maximum 179 ms. Die drei PSS-Messpunkte mit Oberfläche, Testtreiber und geladenem Modell lagen zwischen 524 und 534 MiB. Das sind Messpunkte eines kurzen Spiels, keine garantierte Obergrenze für unbegrenzte Spielzeit. [Spielmesswerte und sichtbare Tipps](game-s25.json)

## Benutzertest

Die App heißt **KritzelPilot**. Ein Spiel starten, einen Spieler wählen und den eingeblendeten neuen Begriff mit dem Finger zeichnen. Nach jeder Runde lassen sich unklare Wörter, zu hoher Zeichenaufwand und falsche Erkennung markieren und kommentieren. Der Bericht hält das Ziel, die Striche, die Modellversion und die tatsächlich sichtbaren Tipps fest. Zum Vergleichen sollten mehrere Personen ohne Vorlage zeichnen. Schwierigkeit und Spielbarkeit der drei Mengen bleiben vorläufig. Die Tablet-Messung ist offen.

## Reproduktion

Die separate Variante baut direkt aus den mitgelieferten Gewichten. Für die Klassifikationsprüfung auf Android ist kein neuer Modell-Download nötig.

```sh
bash gradlew checkSourceFileSize check :KritzelGuess:assembleExpandedTrial
bash gradlew -PexpandedTrialTests=true -PexpandedTrialE2e=true :KritzelGuess:assembleExpandedTrial :KritzelGuess:assembleExpandedTrialAndroidTest
```

Die QA-Variante verwendet die eigene Paketkennung `.zeichenpilot.qa`. Ihre beiden Instrumentierungstests heißen `PilotDeviceTest` und `PilotGameTest`. Zuerst den Gerätetest für die komplette Kohorte ausführen. Die Spielprobe kann danach bekannte Beispiele für den technischen Funktionstest wählen. Nur der Gerätetest liefert die Trefferzahl auf dem eingefrorenen Satz.

Die Skripte in [tools/expansion](../../tools/expansion) verwenden die bereits geprüften Modell-, Symbol- und QuickDraw-Caches dieses Arbeitsbereichs. `text_features.py` erzeugt die geordnete Textmatrix, `adapt.py` den eingefrorenen Klassifikationskopf. `handheld.py` liest den lizenzierten Ausschnitt, `handheld_test.py` fixiert davon 144 Prüflinienzeichnungen unabhängig vom Modell. `evaluate.py` wertet diesen Satz auf dem Rechner aus. Die Smartphone-Ergebnisse stammen ausschließlich aus der Android-Instrumentierung.
