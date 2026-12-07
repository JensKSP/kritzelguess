# ViTamin-S in KritzelGuess

Die Punktechallenge und All you can draw verwenden in jeder Schwierigkeit denselben FP32-Bildencoder. ONNX Runtime führt ihn lokal auf Android aus. Die 950 englischen Begriffsbeschreibungen wurden vor dem Build mit dem zugehörigen Textencoder eingebettet. Zur Laufzeit lädt die App nur den Bildencoder und die fertigen Textvektoren. Die Sprachwahl ändert die angezeigten Namen. Die getrennten Auftragslisten enthalten 150, 300 und 500 IDs. In jeder Stufe kommen alle 950 IDs als Antwort infrage.

| Datei | Vertrag |
| --- | --- |
| `vision.onnx` | ViTamin-S, Eingabe `pixel_values`, Float32, NCHW 1 × 3 × 224 × 224, Ausgabe 384 Bildmerkmale |
| `text-vectors.bin` | 950 normierte Float32-Zeilen zu je 384 Werten, Little Endian |
| `ids.txt` | ID der jeweiligen Zeile in der Textmatrix |
| `easy.txt`, `medium.txt`, `hard.txt` | Zeichenaufträge je Stufe |

Der Renderer zentriert die bisher gezeichneten Striche auf weißem Grund. Er skaliert ihre längste Ausdehnung auf 224 / 1,2 Pixel und erhält die Proportionen. Der schwarze Strich ist zwei Prozent der Bildbreite breit und hat runde Enden. RGB-Werte werden durch 255 geteilt. Mittelwerte sind 0,48145466 / 0,4578275 / 0,40821073, Standardabweichungen 0,26862954 / 0,26130258 / 0,27577711. Der Bildencoder läuft außerhalb des UI-Threads. Das Skalarprodukt mit allen 950 Textvektoren bestimmt die Rangfolge. Bei gleichem Wert hat die frühere ID in `ids.txt` Vorrang. Die angezeigten relativen Konfidenzen sind unkalibriert.

Der erste Tipp ist auf Einfach frühestens nach drei, auf Mittel nach vier und auf Schwierig nach fünf Sekunden möglich. Erst ein sichtbarer Tipp startet die nächste Wartezeit von drei Sekunden. Änderungen der Zeichnung erzeugen eine neue Rangfolge. Ohne Änderung wird die bisherige Rangfolge weiterverwendet. Bereits genannte Begriffe werden innerhalb der Runde übersprungen. Der Erkennungspfad wertet Objekte aus. Eine automatische Schriftprüfung ist im ausgelieferten Modellpfad nicht aktiv.

Die Gewichte stammen aus der [ViTamin-S-Revision a331613](https://huggingface.co/jienengchen/ViTamin-S/tree/a33161305bb0c4154173fdb306de6a224440f616). Die Modelllizenz liegt in `ViTamin-LICENSE.txt`. Die 950 PNG-Dateien unter `references/` haben die geprüften Bildpunkte aus dem [Worttest](../../../../../datasets/catalog-950/top5/README.md). Dort sind die Ergebnisse der ausgewählten Referenzen und der unabhängigen Handyzeichnungen getrennt ausgewiesen. Herkunft und Lizenzen stehen in `licenses/artwork/` und im Info-Bereich. Die vorbereitete Textmatrix, Wortlisten und Bilder können mit `tools/expansion/export_game.py` aus den Messdaten exportiert werden.

| Datei | SHA-256 |
| --- | --- |
| `vision.onnx` | `8fa56cf03648b938a3b97006edf3d74d5d5725191333b7ee3910d80318d30fc0` |
| `ids.txt` | `2899db8c33722721a329507ce2d1dd488f462fe746fdb1f4205dd3dfcf9bcc32` |
| `text-vectors.bin` | `4ae575163785b65c3095cd4afff1e43f6c25a652cda93f3513f43d19f061a4b3` |
