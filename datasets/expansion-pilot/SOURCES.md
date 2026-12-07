# Quellen des Zeichenpiloten

Der ViTamin-S-Bildencoder stammt von Jieneng Chen, Qihang Yu, Xiaohui Shen, Alan Yuille und Liang-Chieh Chen. Die Modellkarte der verwendeten Revision deklariert MIT. Die App verwendet den FP32-ONNX-Export des Bildencoders und eigene, mit Zeichnungen angepasste Koeffizienten. [Modellkarte](https://huggingface.co/jienengchen/ViTamin-S/blob/a33161305bb0c4154173fdb306de6a224440f616/README.md)

Für die Anpassung wurden vorhandene QuickDraw-Einbettungen von 297 Klassen verwendet. Die zugrunde liegenden Zeichnungen stammen von Google und den Teilnehmenden an Quick, Draw! und stehen unter CC BY 4.0. [Datensatz](https://github.com/googlecreativelab/quickdraw-dataset)

Die 80 Symbole für die 24 neuen Begriffe sind einzeln mit Motiv, Herkunft und Fingerabdruck des gerenderten Eingangs in [development.json](development.json) dokumentiert. Verwendet wurden die vorhandenen, in [catalog.json.gz](../reference-artwork/catalog.json.gz) festgelegten Linienzeichnungen und zusätzliche Symbole aus denselben Quellrevisionen. Sie wurden auf weißem Grund gerendert, zentriert und in Bildmerkmale umgewandelt.

| Quelle | Urheber und Lizenz |
| --- | --- |
| [Tabler](https://github.com/tabler/tabler-icons) | Paweł Kuna, MIT |
| [Lucide](https://github.com/lucide-icons/lucide) | Lucide Contributors und bei Feather-Motiven Cole Bemis, ISC bzw. MIT |
| [Game-icons](https://game-icons.net/) | Caro Asercion, Delapouite, Lorc, Lord Berandas und sbed, CC BY 3.0 |
| [OpenMoji](https://github.com/hfg-gmuend/openmoji) | HfG Schwäbisch Gmünd und OpenMoji Contributors, CC BY-SA 4.0 |
| [Mulberry Symbols](https://github.com/mulberrysymbols/mulberry-symbols) | Steve Lee, ursprünglicher Entwurf von Garry Paxton, CC BY-SA 4.0. [Lizenz der verwendeten Revision](https://github.com/mulberrysymbols/mulberry-symbols/blob/fa94a93ca1b5357c0b6e0d9f8a81c426a1dfefdf/docs/README.md) |
| Originalzeichnung | KritzelGuess, MIT |

Die unabhängigen Prüfbilder stammen von Waqas Uzair, Sameen Naz und Muhammad Zubair, *Handheld Device Doodle Art Dataset*, Version 1 (2023), CC BY 4.0. Die Bilder wurden von Personen auf Mobilgeräten gezeichnet. Nur das Instrumentierungstestpaket enthält die abgeleiteten Mittellinien. Die Quelldatei und deren SHA-256 stehen bei jeder Vorhersage. Farbkanäle, Hintergrund und Linienbreite wurden für den Schwarz-Weiß-Zeichenpfad vereinheitlicht. [Datensatz und Lizenz](https://doi.org/10.17632/72s9tyc5z8.1)

Die Quellen für die Anpassung und die Prüfquelle sind getrennt. Die Handyzeichnungen dienten ausschließlich der Auswertung.
