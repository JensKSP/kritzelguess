# Vollständige Referenzzeichnungen für KritzelCheck

Dieser Bericht beschreibt die frühere Prüf-App KritzelCheck. Die endgültige Auswahl der 950 Referenzzeichnungen für das Spiel mit ViTamin-S ist im [Fünf-Tipp-Worttest](../catalog-950/top5/README.md) dokumentiert.

Der Bildsatz enthält **1.050 Kernbegriffe und 26 Reservemotive**. Die zusätzlichen
Bayern-Motive sind Gamsbart, Trachtenhut, Hefeweizenbier im Glas, Haferl und
Wetterhaus. Maß, Lederhose, Dirndl, Brezel/Brezen, Lebkuchenherz, Weißwurst und
Bierdeckel gehören bereits zum Kernkatalog. Die Schwierigkeit ist vorläufig und
kann in KritzelCheck geändert werden.

## Reihenfolge der Prüfung

1. Ein fertiges Vektorbild auswählen oder vollständig zeichnen.
2. Die gesamte Darstellung unabhängig vom Modell auf wesentliche Teile prüfen.
   Beispiele: eine Hand hat einen Daumen, vier Finger und zwei Handgelenkkonturen;
   ein frontales Katzengesicht hat beide Augen und seine Gesichtsdetails.
3. Die geprüfte Geometrie unveränderlich mit SHA-256 festhalten.
4. Erst danach die vollständigen Striche auf dem Gerät auswerten. Fehlende
   Modellklassen, falsche Treffer und zu komplexe Eingaben bleiben sichtbar.
5. Menschen beurteilen Eindeutigkeit, Qualität und angemessene Schwierigkeit.

Ein Modelltreffer beendet niemals die Zeichnung. Unfertige Trainingsskizzen
werden nicht als Ersatz eingeblendet. Auch eine Bilddatei mit allen gespeicherten
QuickDraw-Strichen kann unfertig sein: Das damalige Spiel endete beim Treffer.
Die Bildtafeln wurden vor der Modellauswertung redaktionell geprüft. Das ist
keine bestandene Nutzerstudie und keine allgemeine Erkennungsquote.

## Dateien und Reproduzierbarkeit

- `catalog.json.gz`: vollständige Geometrie, Quellen, Urheber, Lizenzen,
  Änderungen, Prüfsummen und Abschlussvermerk pro Bild.
- `editable-sources.zip`: ausgewählte editierbare SVG-Quellen, Quellenverzeichnis
  und Lizenzhinweise. Die SVG-Dateien lassen sich ohne Modellzugriff bearbeiten.
- `licenses/`: Hinweise und Lizenztexte beziehungsweise Links zum Rechtstext.
- `tools/prepare_catalog_review.py` im Projekt erstellt daraus die App-Assets.
- `tools/check_finished_references.py` prüft die lückenlose Zuordnung und dass
  Geometrie, Quellenarchiv und ausgelieferte Striche exakt zusammenpassen.

```bash
python3 tools/check_catalog_candidates.py
python3 tools/prepare_catalog_review.py
python3 tools/check_finished_references.py
```

Die App rendert genau die gespeicherten Striche, die anschließend an das Modell
gehen: Koordinaten 0–255, Skalierung 3, Randversatz 128 und Strichbreite 12.
Es gibt keinen Beschnitt und keine Auswahl eines schon erkannten Strichpräfixes.
Die Modellvorverarbeitung bleibt unverändert. Überschreitet die vollständige
Zeichnung deren Grenze von 200 relativen Punkten, wird sie nicht als verkürzte
Zeichnung ausgewertet. Zusätzlich prüft die App die enthaltenen Strichenden im
nativen Eingabetensor. Die vollständige Vorschau bleibt trotzdem bewertbar.

## Quellen und Nutzung

| Sammlung | Lizenz | Quelle |
| --- | --- | --- |
| Tabler, Paweł Kuna | MIT | <https://github.com/tabler/tabler-icons/blob/main/LICENSE> |
| Lucide Contributors und Feather-Autoren | ISC/MIT | <https://github.com/lucide-icons/lucide/blob/main/LICENSE> |
| Game-icons, Künstler je Datei | CC BY 3.0 | <https://game-icons.net/about.html> |
| OpenMoji | CC BY-SA 4.0 | <https://github.com/hfg-gmuend/openmoji> |
| Mulberry Symbols, Steve Lee | CC BY-SA 4.0 | <https://github.com/mulberrysymbols/mulberry-symbols/blob/master/docs/README.md> |
| Font Awesome, Dave Gandy | CC BY 4.0 | <https://fontawesome.com/license/free> |
| Eigene KritzelGuess-Vektoren | MIT | Projektlizenz |

Die konkret verwendeten Revisionen und SVG-Prüfsummen stehen im Datenbestand.
Umwandlung in monochrome Konturen, Normalisierung und Ergänzungen werden als
Änderungen ausgewiesen. Bearbeitete CC-BY-SA-Bilder und ihre Strichfassungen
bleiben unter CC BY-SA 4.0 verfügbar; die anderen Bilder behalten ihre jeweilige
Lizenz. Die App zeigt Urheber und Lizenz direkt unter dem Bild. Die vollständigen
Hinweise sowie das editierbare Quellenarchiv werden mit der Test-App ausgeliefert.

## Modellerkennung getrennt von Bildqualität

Der in KritzelCheck geprüfte Sketchformer hat 345 feste Ausgaben. Für **318** Motive existiert
eine zugeordnete Klasse, für **758** einschließlich der neuen Reserven keine.
Im Kernkatalog sind es 297 zugeordnete und 753 fehlende Klassen. Ein Bild für eine
fehlende Klasse erzeugt keine neue Modellklasse. Eine hohe Konfidenz für einen
anderen Gegenstand zählt nicht als Erfolg.

`CatalogReviewVerificationTest` rendert jede fertige Referenz auf dem Gerät,
prüft Bildinhalt, unveränderte Geometrie und die vollständige Modelleingabe und
schreibt alle Ergebnisse nach `reference-verification.json`. Ein Fehlversuch
wird protokolliert und darf nicht durch Weglassen des Bildes verschwinden.
Die aktuelle Geräteauswertung wird separat als Datensatz abgelegt.
