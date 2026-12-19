# Five-guess study with 950 possible answers

This is the historical study before the family-content update. Recognition bundle 2.0.0 replaces 19 entries while preserving the original image encoder and 931 text rows. The [current model contract](../../../KritzelGuess/src/main/assets/ml/README.md) and [family evidence](../../family-catalog/desktop-results.json) describe the shipped catalog. The measurements below remain evidence for the earlier, frozen selection.

The revised catalog contains 150 easy, 300 medium and 500 difficult prompts. Every drawing competes against all 950 answers. Difficulty is an editorial rating. The desktop experiment uses unmodified ViTamin-S. Guess number is the target's rank for the finished image. Timing during live drawing is measured separately.

## Android verification

The pre-family game shipped the same encoder, 950 text vectors and the 950 tested PNGs. On a Samsung Galaxy S25 (SM-S931B, Android 17), the instrumentation test loaded every packaged reference and evaluated it against all 950 IDs. Its histogram matched the desktop result.

| Rank of the target | 1 | 2 | 3 | 4 | 5 | Later |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Reference drawings | 627 | 166 | 93 | 34 | 30 | 0 |

After the study, the vulture reference was found to look like a crow, so it was redrawn. The new original vector drawing shows a hunched vulture with a bald head, hooked beak, long bare neck and feather ruff. It moved from rank four to rank one, and the table counts it at rank one. `BundledRecognitionTest` on an Android 17 emulator reproduced the updated histogram. It was rendered at four times the size with CairoSVG, cropped to the ink and fitted into 192 pixels on the 224-pixel canvas. The catalog, statistics, histogram and artwork archive include the new drawing. The domino reference was replaced on 19 December because it showed two tiles, both cut off at the side. The new original drawing shows one complete tile with five and three dots. It stays at rank one, so the table does not change. The workbook and the before-and-after image still show the frozen study. To rebuild them as published, use commit `b72fc89`, which added them, and the commands in its README.

The model and text matrix together occupy 89,825,447 bytes. After opening the debug game on the S25, one sample measured 241,185 KiB proportional set size (PSS) for the whole process. Run `BundledRecognitionTest` to repeat the reference check. The held-out phone study below measures transfer to other drawings.

## Selecting prompts and drawings

Of the previous 950 references, 28 ranked sixth to ninth. Ambiguous drawings were revised as complete vectors or replaced with a complete image from a different collection. For example, the container in the first white-sausage image stood out more than the sausages. Its replacement shows two separate sausages with tied ends. Both drawings were finished before evaluation. The term and its English model description stayed the same.

The search pool contained 1,351 terms. Four development sketches per available class helped identify replacements. If several collections covered a term, the lower hit rate determined eligibility. Replacements for terms with weak earlier control results had to beat the previous rate and rank within the top five for at least three of four development sketches in each available collection. Replacements for reference-only failures could include motifs without phone sketches. The checklist records that distinction. Prompt templates, model weights and the answer set for each difficulty were held constant during each comparison.

In total, 26 terms were replaced. Eleven retained terms received new reference drawings and seven more revised drawings accompanied new entries. The workbook includes phone and QuickDraw counts by tested term. Empty cells indicate missing test drawings. [Before and after](zeichnungen-im-vergleich.png) · [Frozen selection](auswahl.json) · [Replacements](austausch.csv) · [Illustrated workbook](KritzelGuess-950-Top5.xlsx) · [Terms and model answers](katalog.csv)

## Held-out evaluation

- Each frozen reference went through ten fresh model calls with identical pixels. RGB checksums, rankings and the source manifest identify each input. A hit means rank five or better.
- For each available class and collection, six further files were held out during selection. The same files were scored against both catalogs. These files cover 295 different terms in the revised catalog. A missing term has a blank rank in that catalog. The statistics also compare only terms shared by both catalogs. [Individual results](blindprobe.csv) · [Histogram](histogramm.png) · [Counts by difficulty and source](statistik.csv)
- **Phone drawings.** The revised catalog ranked 98 of 234 in its top five. The previous catalog ranked 96 of 270. On the same 216 drawings for the 36 shared terms, the figures were 86 and 87 respectively. The mix of prompts affects the overall hit rate.
- **QuickDraw.** The revised catalog ranked 711 of 1,608 in its top five, compared with 681 of 1,572 previously. On the same 1,566 drawings for 261 shared terms, the figures were 682 and 681. Some QuickDraw sketches ended as soon as the original game guessed correctly. They provide a freehand control separate from the complete in-game references.
- The earlier phone and symbol controls informed development in this round. Their repeated measurements are reported separately. Distinct files can contain similar variants. The metadata cannot establish independence by artist. [Earlier controls](kontrollbilder.csv)

## Sources and reproduction

Existing references and text vectors come from the [previous catalog study](../README.md). The [artwork archive](zeichnungen.zip) includes the complete SVG sources and exact tested PNGs for additions and revisions, plus author, license and checksums per work. Black-outline adaptations retain the corresponding artwork licenses. Original project drawings use the MIT license.

Phone drawings come from the *Handheld Device Doodle Art Dataset*, version 1, by Waqas Uzair, Sameen Naz and Muhammad Zubair, CC BY 4.0. After excluding previously sampled files, ten sorted JPG paths per source class were drawn using `random.Random("KritzelGuess-Top5-" + source_class).sample(files, 10)`. Four went to development and six to the held-out set. The black centerline was extracted from the complete raster. Each drawing records the source path and checksum. [Dataset and license](https://doi.org/10.17632/72s9tyc5z8.1)

QuickDraw strokes come from Google and Quick, Draw! participants, CC BY 4.0. The mapping follows the recorded model classes. Some source labels are broader than the target, such as “helmet” for bicycle helmet. Keys used in the earlier ViTamin comparison were excluded. The remaining drawings were sorted by `key_id`. The original seed string in `random.Random("KritzelGuess fünf " + quickdraw_label).sample(drawings, 10)` reproduces the four development and six held-out examples. The frozen files retain class mappings and full strokes from both collections. [Development sketches](dev-skizzen.json.gz) · [Held-out sketches](blind-skizzen.json.gz) · [QuickDraw dataset and license](https://github.com/googlecreativelab/quickdraw-dataset)

Run from the repository root in the local model evaluation environment. The commands rebuild the revised catalog, including the redrawn vulture. To rebuild the cache, first generate the earlier search pool with `tools/expansion/screen_950.py`.

```sh
export OPENBLAS_NUM_THREADS=1
python tools/expansion/top5_data.py
python tools/expansion/top5_select.py
python tools/expansion/top5_verify.py references
python tools/expansion/top5_verify.py held-out
python tools/expansion/top5_report.py
```
