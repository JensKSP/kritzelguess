# Drawing pilot sources

The ViTamin-S image encoder is by Jieneng Chen, Qihang Yu, Xiaohui Shen, Alan Yuille and Liang-Chieh Chen. The pinned model card declares the MIT license. The pilot used the FP32 ONNX image encoder and its own coefficients fitted to drawings. [Model card](https://huggingface.co/jienengchen/ViTamin-S/blob/a33161305bb0c4154173fdb306de6a224440f616/README.md)

Development used existing QuickDraw embeddings from 297 classes. The underlying drawings are by Google and Quick, Draw! participants, CC BY 4.0. [Dataset](https://github.com/googlecreativelab/quickdraw-dataset)

The 80 symbols for the 24 new terms are individually identified by motif, source and rendered input fingerprint. The pilot used the frozen line drawings and additional symbols from the same upstream revisions. Each was centered, rendered on white and converted to image features. [Development manifest](development.json) · [Frozen catalog](../reference-artwork/catalog.json.gz)

| Source | Author and license |
| --- | --- |
| [Tabler](https://github.com/tabler/tabler-icons) | Paweł Kuna, MIT |
| [Lucide](https://github.com/lucide-icons/lucide) | Lucide Contributors and Cole Bemis for Feather artwork, ISC or MIT as applicable |
| [Game-icons](https://game-icons.net/) | Caro Asercion, Delapouite, Lorc, Lord Berandas and sbed, CC BY 3.0 |
| [OpenMoji](https://github.com/hfg-gmuend/openmoji) | HfG Schwäbisch Gmünd and OpenMoji Contributors, CC BY-SA 4.0 |
| [Mulberry Symbols](https://github.com/mulberrysymbols/mulberry-symbols) | Steve Lee, original design by Garry Paxton, CC BY-SA 4.0. [License at the pinned revision](https://github.com/mulberrysymbols/mulberry-symbols/blob/fa94a93ca1b5357c0b6e0d9f8a81c426a1dfefdf/docs/README.md) |
| Original drawing | KritzelGuess, MIT |

Independent evaluation used the *Handheld Device Doodle Art Dataset*, version 1 (2023), by Waqas Uzair, Sameen Naz and Muhammad Zubair, CC BY 4.0. People drew the originals on mobile devices. Only the instrumentation test package contains the derived centerlines. Each prediction records its source file and SHA-256. Color channels, background and stroke width were standardized for the black-and-white drawing pipeline. The phone drawings were used exclusively for evaluation. [Dataset and license](https://doi.org/10.17632/72s9tyc5z8.1)
