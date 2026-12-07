# Historical Quick Draw models and early model evaluations

This archive describes earlier builds and experiments. The current game's encoder, vocabulary and drawing pipeline are documented in the [ViTamin-S model contract](../../../KritzelGuess/src/main/assets/ml/README.md).

The three game difficulties use three separate weight files and inference
pipelines. Easy uses a 100-output raster model, Medium uses a 345-output
SE-ResNet raster model restricted to a curated 200-label game catalogue, and
Difficult uses a 345-output continuous-stroke Sketchformer model.

`ml/sketchformer-345.tflite` is a classifier-only LiteRT conversion of the
official continuous Sketchformer `ckpt-12` checkpoint. It uses the exact
345-class order in `ml/quickdraw-345-labels.txt`. The source project and weights
are MIT licensed; the license is included under `ml/licenses/`. The converted
model SHA-256 is
`36b584cbeedc2b1e56073ef35c5d79c5889d9cb6d734e25135ebbb9c61a6b461`.

`ml/quickdraw-raster-345.tflite` is the Apache-2.0 SE-ResNet model published as
`zarqankhn/quickdraw-345-tflite`, pinned to revision
`b02fde8d8732aed32bc9d8176c3dc4efda0333fb`. Its SHA-256 is
`22bb3d3c131aeeee551a1880930910e2ebff8efad8d5cd0c942c97c2dee0993c`.
Its license is included at `ml/licenses/quickdraw-345-APACHE-2.0.txt`.
It consumes FLOAT32 `[1,28,28,1]`, with black background and light ink in the
range 0–1, and emits FLOAT32 `[1,345]` probabilities in
`ml/quickdraw-345-labels.txt` order. Medium restricts and renormalizes those
outputs to `ml/quickdraw-200-labels.txt`. Those prompts were selected from the
reproducible review cohort: every retained class scored at least 8/10, then ten
trivial, ambiguous, or unsuitable prompts were removed. The app crops to ink
bounds with 10% padding and renders a scale-aware inference brush. These choices
do not change the visible drawing. On the model review cohort, the exact weights
recognized 2,616/3,450 official bitmaps; the Android pipeline is covered by a
separate 60-recorded-doodle device regression test.

Sketchformer consumes FLOAT32 `[1,200,5]` continuous stroke sequences and emits
FLOAT32 `[1,345]` softmax probabilities. Preprocessing simplifies touch points,
preserves stroke order, converts positions to relative motion, scales both axes
by the drawing's longest dimension, and encodes pen-down, pen-up, and padding/end
states. Because it consumes vectors, screen position, display size, and visible
brush thickness do not change its input.

The Easy 100-class raster model follows below and retains its original preprocessing.

`ml/kritzelguess.tflite` and `ml/labels.txt` contain genuine 100-class sketch
classification weights and their exact output-index order. They come from the
Apache-2.0 `PikkaPikkachu/quick-draw-app` repository, commit
`5b0a03931d332b1e4a9a9fd44e4ca86ff3919917`. The model SHA-256 is
`3b360dd887c02f74a54752b409836ee306cc508b1687ab7bba5b63337076a590`.
The upstream license is included at
`ml/licenses/quick-draw-app-APACHE-2.0.txt`. The training data is Google's
Quick, Draw! dataset. These weights are third-party and their published source
does not include a calibration report for this exact app pipeline.

Labels are one class per line, exact
output index order; no header, interior blanks or duplicate lowercase canonical IDs.
BOM, surrounding whitespace and trailing newlines are accepted; display names retained.

Bundled ModelSpec: one FLOAT32 NHWC [1,28,28,1] input, black ink encoded in
the float range 0–255, and one FLOAT32 [1,100] probability output. N must equal
labels. Explicit 64x64 configuration remains supported for replacement models.
INT8/UINT8 quantization scale/zero-point encoding is intentionally not implemented.

Preprocessing finds luminance <250, centers the ink in a square with 10% padding
(minimum one pixel), keeps padding outside the source white, filters the resize,
and writes inverted grayscale (background 0, ink 255), row-major NHWC floats.
Configure polarity/range/padding/output interpretation in ModelSpec to match training.
Arbitrary Quick, Draw! models are not interchangeable. Shapes cannot reveal these choices.

PROBABILITIES requires finite nonnegative values, positive sum within 0.01 of 1;
only small numerical drift is renormalized. LOGITS explicitly applies stable softmax
over all classes. A 70% score does not establish calibrated real-world accuracy.

AUTO loads the bundled real model. It uses the non-predicting fallback only if
neither real asset exists. Partial/invalid assets produce
a visible error with explicit Continue in Demo. REAL requires both valid files.
MOCK never fabricates predictions. No runtime downloads occur.

## Playable expanded recognition trial

The separate ARM64 `expandedTrial` build (KritzelPilot, application suffix
`.zeichenpilot`) runs the FP32 ViTamin-S vision encoder and a drawing-adapted
1,050-way scoring head in the live drawing game. Its 24 new prompts are absent
from the bundled QuickDraw classes. All difficulty levels rank the same 1,050
ordered answers. App, development split, independent phone drawings, S25 results,
source rights and limitations are documented in the [pilot report](../README.md).

Its RGB input uses a square ink-bounds crop, 10% padding on each side and a
2%-of-output-side brush at 224 pixels. Three separately normalized gray planes
follow CLIP RGB statistics. The vision output is a normalized 384-float feature.
A drawing-trained residual linear map and per-label bias score every row of
`expansion/ids.txt`. A three-second visible timer commits the first-ranked label.
The worker can analyze changed ink every 500 ms. Raw ranking scores and their
display softmax have no calibrated probabilistic interpretation.

## Experimental TinyCLIP evaluation

TinyCLIP is evaluated separately with `tools/evaluate_tinyclip.py`; it is not an
Android game model. The optional `tools/audit_tinyclip.py` compares the prototype
against Microsoft's original implementation and checkpoint, the Hugging Face
PyTorch model, and the community ONNX conversion. Downloads and reports stay in
the ignored `build/tinyclip` directory. Run the evaluation first, then the audit;
`--offline` repeats an audit after its reference artifacts have been downloaded.
The audit additionally requires CPU PyTorch/Torchvision, `transformers==4.49.0`,
`timm`, `ftfy`, and `regex`. Revisions, hashes, dependency versions, and measured
errors are recorded in `build/tinyclip/audit/report.json`.

The tested variant is `TinyCLIP-ViT-8M-16-Text-3M-YFCC15M`. Its image input is
FLOAT32 NCHW `[1,3,224,224]`, RGB scaled to 0–1, then normalized by CLIP's mean
`[0.48145466,0.4578275,0.40821073]` and standard deviation
`[0.26862954,0.26130258,0.27577711]`. Text uses the CLIP BPE vocabulary and a
77-token context. Both encoders produce 512-dimensional vectors. Normalize each
vector before cosine comparison. Cached text rows must retain the exact order of
the accompanying label list; these scores are not calibrated game probabilities.

The independent audit on 60 existing drawings from 12 categories reproduces the
same top-three rankings for all 60 drawings. The baseline identifies 2/60 first
choices among 500 candidates. Eight rendering recipes and seven individual text
templates plus the baseline ensemble reach at most 6/60. Restricting the baseline
to the 12 tested labels gives 20/60, a diagnostic that does not represent a
500-category game. The two positive controls (a diagram and a cat photograph)
pass in both implementations. This small, reused cohort establishes pipeline
agreement, not general accuracy or performance on the 155 additional prompts.

## Experimental comparison with 500 candidate labels

The December 2026 comparison uses the same 60 recorded vector drawings from
12 categories, the 345 QuickDraw labels, and 155 additional labels from
`datasets/tinyclip-extra-labels.txt`. The additional labels have no positive test
examples in this cohort. These results do not establish recognition of 500
categories. Overlap with public training data cannot be excluded. At this comparison stage the models ran outside the game.

| Model and text method | First choice correct | Top three correct | FP16 vision + cached texts |
| --- | ---: | ---: | ---: |
| TinyCLIP 8M, drawing ensemble | 2/60 | 7/60 | 17.8 MB |
| SketchCLIP, author prompts | 38/60 | 43/60 | Not exported |
| ViTamin-S, drawing ensemble | 33/60 | 40/60 | 45.2 MB |
| SigLIP 2 base patch16 224, drawing ensemble | 43/60 | 50/60 | 187.6 MB |

Sizes are decimal MB, excluding label files, inference libraries, and Android
packaging. ViTamin-S and SigLIP 2 use the same normalized mean of the three
TinyCLIP drawing templates. Their author photo templates score 29/60 and 35/60
first choices, respectively. SketchCLIP uses its learned, image-dependent prompts.
It requires around 4.8 seconds per drawing on the development CPU because text
features must be recomputed for the 500 candidates on each image. These timings
are not Android measurements. The later device tests and playable trial are described separately.

Model contracts and loading checks:

- SketchCLIP follows the author's thresholded RGB 0–1 image preprocessing and
  learned CLIP tokenizer/prompt pipeline. CUDA placement is adapted to CPU; class
  token buffers are rebuilt in candidate order. Chunking the 500 texts preserves
  the reference logits. The published shallow visual context is an unregistered
  random tensor absent from the checkpoint; this test fixes seed 1. Its result
  therefore remains provisional.
- ViTamin-S uses its native CLIP image processor and 77-token CLIP BPE. The
  published flat text parameter keys need a `text.` prefix for its HF wrapper;
  strict loading verifies every weight. A dataclass default factory makes the
  reference implementation compatible with Python 3.11+ without changing defaults.
- SigLIP 2 uses RGB 224x224, mean/std 0.5, and its declared Gemma tokenizer with
  256,000 entries and fixed 64-token padding. CLIP tokenization is incompatible.
  Full reference forward passes verify image features, text features, and logits.

FP32 vision-only ONNX exports reproduce all 60 first predictions for both models.
FP16 preserves the aggregate scores above; ViTamin-S changes one first prediction
(59/60 agree), while SigLIP 2 retains all 60. Maximum embedding differences are
0.000645 and 0.001022, respectively. Both exports retain FLOAT32 inputs/outputs,
NCHW `[batch,3,224,224]`, and normalized embedding outputs. Cached text rows must
match the exact candidate list in the reference report. ONNX is a desktop
prototype here; compatibility with the app's LiteRT pipeline is not established.

To reproduce, use a separate Python environment with CPU `torch==2.6.0`,
`torchvision==0.21.0`, `transformers==4.49.0`, `timm==0.9.16`,
`open_clip_torch==2.24.0`, NumPy, Pillow, ONNX, ONNX Runtime, and SentencePiece:

```sh
python tools/fetch_drawing_models.py
python tools/compare_drawing_models.py --model sketchclip
python tools/compare_drawing_models.py --model vitamin
python tools/compare_drawing_models.py --model siglip2
python tools/export_drawing_model.py --model vitamin
python tools/export_drawing_model.py --model siglip2
```

The downloader pins each model and source revision. Original sources and explicit
compatibility copies stay under ignored `build/model-comparison/`. Each model's
`report-reference.json` records checkpoint hashes, dependency versions, label
order, preprocessing, loading checks, predictions, and CPU timings.
`export-report.json` records actual file sizes and numerical export validation.

## Selection policy and published evidence

The intended devices are phones and tablets. Model selection now requires a
sketch-trained or sketch-adapted model, inference that fits the visible guess
interval (currently 3 seconds), and a reviewed game catalogue. The background
analysis interval may be lengthened to suit the model; 150 ms is not a selection
requirement. Size, memory use, and recognition quality remain relevant. Reaching
500 candidate strings is not an acceptance criterion.
The current catalogue target is three disjoint sets: 150 easy, 300 medium,
600 difficult (1,050 total). The fallback is 100/250/500 (850 total). Neither is
implemented or validated yet. The current 345-class model is a baseline and
cannot be the sole classifier for either target without additional training.
Unadapted TinyCLIP, ViTamin-S, and SigLIP 2 are research comparisons, not candidates
for replacing the game's drawing models. The catalogue should emphasize drawable
everyday objects, with Bavarian motifs added only after appropriate recognition
tests. A fixed-class classifier cannot acquire a new class by adding a label.

Published evaluations and their limits (reviewed December 2026):

- [Sketchformer paper](https://openaccess.thecvf.com/content_CVPR_2020/html/Ribeiro_Sketchformer_Transformer-Based_Representation_for_Sketched_Structure_CVPR_2020_paper.html)
  evaluates sketch classification across 345 QuickDraw classes. Its Table 1
  reports 77.68 for the continuous variant under a column labelled mAP%, versus
  78.34 for the dictionary-tokenized variant. These are different variants and
  are not a measured accuracy guarantee for our converted checkpoint.
- [SketchCLIP paper](https://www.ecva.net/papers/eccv_2024/papers_ECCV/papers/07293.pdf)
  specifically studies sketches of varying abstraction: QuickDraw, TU-Berlin,
  and edge maps. Its training protocol uses ten examples per class for 125 shared
  classes and evaluates additional unseen classes. The demo's candidate list
  does not establish that all those classes were trained or are reliable.
- [SE-ResNet metadata](https://huggingface.co/zarqankhn/quickdraw-345-tflite/blob/b02fde8d8732aed32bc9d8176c3dc4efda0333fb/model_metadata.json)
  reports 76.19% top-one and 89.51% top-three on its own split. These are author
  figures, not independent app measurements. The published polarity metadata
  says white background/black ink, which conflicts with our tested bitmap
  pipeline described above; do not reverse the app input based on that metadata
  alone. The author also publishes an INT8 model, requiring a separate contract.
- The [100-class app source](https://github.com/PikkaPikkachu/quick-draw-app)
  establishes its sketch-recognition purpose but provides no comparable accuracy
  report for our exact pipeline.
- [TinyCLIP](https://github.com/microsoft/Cream/tree/main/TinyCLIP) publishes
  41.1% ImageNet accuracy for the tested 8M variant;
  [ViTamin-S](https://huggingface.co/jienengchen/ViTamin-S) publishes 62.2% on
  ImageNet, while much higher family headlines describe larger models.
  [SigLIP 2](https://arxiv.org/html/2502.14786v1) reports 78.2% ImageNet validation
  accuracy for B/16 at 224. These photo benchmark scores are not doodle accuracy.

Input processing must follow the exact checkpoint, not a model family headline:

| Model | Required input processing | Stroke width and crop |
| --- | --- | --- |
| Sketchformer continuous | Up to 200 five-feature stroke steps; simplify, relative coordinates, scale normalization, pen states | No pixels, RGB, or visible brush width; preserve the stroke sequence |
| Bundled 100-class CNN | 28x28 grayscale, FLOAT32 NHWC, inverted 0–255 | App crops ink with 10% padding; keep its established rendering contract |
| Bundled SE-ResNet | 28x28 grayscale, FLOAT32 NHWC, tested inverted 0–1 | Scale-aware raster brush, ink crop with 10% padding; source polarity conflict noted above |
| SketchCLIP reference demo | RGB 224x224, threshold values above 10 to white, resize and scale to 0–1 | Demo specifies no ink-bounds crop or fixed stroke width; no CLIP mean/std normalization in app.py |
| TinyCLIP and ViTamin-S | RGB, shorter-edge resize to 224 with bicubic filtering, center crop 224, CLIP mean/std | No published optimal doodle brush width; center crop is not an ink-bounds crop |
| SigLIP 2 B/16 224 | RGB resize to 224x224 with bilinear filtering, rescale 1/255, mean/std 0.5 | Native processor has no center crop; it does not prescribe a doodle brush width |

References for the image contracts: pinned downloaded processor configurations,
[TinyCLIP processor](https://huggingface.co/wkcn/TinyCLIP-ViT-8M-16-Text-3M-YFCC15M/blob/main/preprocessor_config.json),
[SigLIP 2 processor](https://huggingface.co/google/siglip2-base-patch16-224/blob/main/preprocessor_config.json),
and [SketchCLIP demo source](https://github.com/hmrishavbandy/SketchCLIP/blob/3495bb91f9300ff488dd11ee24f6dec4a446bb4b/app.py).
The prototype's 10% ink padding and 2%-of-side brush are our rendering choices,
not published model requirements. `tools/probe_drawing_preprocessing.py` varies
padding, brush width, canvas crop, and polarity while preserving native processing.
On the reused 60-drawing ViTamin probe, the best tested recipe reaches 39/60
instead of 33/60; this diagnostic improvement does not validate a replacement.

## Device and catalogue review

The game currently offers fresh drawings to inference every 150 ms while ink
changes; visible guesses are committed every 3 seconds. The user's runtime
requirement concerns the visible guess interval. The analysis interval is
adjustable and may be lengthened; exceeding 150 ms does not disqualify a model.
The 150-ms benchmark below is a stress test of the existing configuration, not
an acceptance threshold. Inference must remain off the UI thread.

The S25 review uses 20 distinct, source-recognized QuickDraw vectors per known
category, split into the first ten for selection and the next ten for validation.
Both groups participate in the provisional acceptance rule (at least 8/10 first
choices in each), so a further independent final test is needed. Authors are not
separated, and overlap with public training data cannot be excluded. These are
complete drawings; performance on incomplete player sketches remains to be tested.

- Sketchformer, through the real Android engine on SM-S931B: 5,400/6,900 first
  choices and 6,406/6,900 top-three; 176 provisional labels. Median analysis time
  13.40 ms, p95 16.64 ms, maximum 21.96 ms, during a 96-second continuous test.
  This includes vector preprocessing, inference, and ranking, with no Compose UI
  or touch capture workload. Full report: ignored
  `build/model-comparison/android/sketchformer/catalog-report.json`.
  The generated, reviewable selection is
  [sketchformer-provisional-labels.txt](../../sketchformer-provisional-labels.txt);
  [per-category scores](../../sketchformer-catalog-review.json)
  retain source/model hashes and both split counts. This is a technical shortlist,
  still requiring editorial review for drawable everyday prompts and a further
  independent cohort before replacing a game catalogue.
- ViTamin-S FP16 on the host: 1,876/6,900 first choices against the 345 known
  labels and only 15 provisional labels. Against 500 labels: 1,735/6,900, with
  14 passing labels. This broader review supersedes the small cohort as evidence
  for catalogue suitability.
- The isolated S25 ViTamin FP32 test loops the 60 small-cohort images 20 times:
  1,200 iterations in 216.5 seconds, median 178.5 ms, p95 199.8 ms, and 1,157
  iterations exceeding the stress test's 150-ms interval. All 1,200 measured
  analyses fit within the 3-second guess interval (maximum 326.7 ms); the speed
  result therefore does not rule this model out for that interval. A sustained
  run spaced at 3 seconds was not measured. FP16 is slower in its 60-iteration CPU test
  (median 211.3 ms) and exceeds the numerical error tolerance, despite unchanged
  first predictions on that small cohort. This is a CPU-provider result, not a
  claim about every possible GPU/NPU configuration.

Tools and reproduction:

```sh
python tools/doodle_examples.py fetch --count 20
python tools/curate_drawing_catalog.py --candidate-set known
python tools/curate_drawing_catalog.py --candidate-set all --reuse-embeddings
python tools/curate_drawing_catalog.py --device-report build/model-comparison/android/sketchformer/catalog-report.json
python tools/prepare_android_model_benchmark.py --model vitamin
bash gradlew -p tools/model-benchmark assembleDebug lintDebug
```

The standalone benchmark has its own application ID and runtime dependency; it
does not add ONNX Runtime to the game. Install its debug APK, push the prepared
files and the named vision model into its external files directory, then run its
`BenchInstrumentation` with `model`, `precision`, `threads`, `samples`, and
`intervalMs` arguments. It records preprocessing parity, feature errors, first
choice agreement, latency, memory, battery state, and Android thermal status.
Use `intervalMs=3000` to evaluate the visible guess interval; `intervalMs=150`
reproduces the earlier stress test. Deadline misses refer to the supplied test
interval, not a fixed model acceptance criterion.
PNG decoding and ranking are timed; host vector rasterization is excluded.

For the real game engine, build/install the debug APK and its Android test APK.
Copy `build/doodle-examples/candidates.json.gz` into the app's private files as
`model-review-candidates.json.gz`. Run only `ModelCatalogReviewTest` with the
`reviewCatalog=true` instrumentation argument. It does not change player data,
preferences, or the game catalogue. Reports and generated lists remain research
artifacts; the app's three production models and catalogues are unchanged.

## Independent control and human pilot

`CatalogValidationTest` checks the frozen 176-label shortlist using twenty NEW
source-recognized drawings per label, with no example IDs overlapping the
selection cohort. It evaluates 50%, 75%, and 100% of each drawing's points in
stroke order; these fractions are a diagnostic, not measured drawing time.
On the S25, 3,012/3,520 complete drawings were recognized first, 2,019 at 75%,
and 535 at 50%. Of the 176 labels, 85 passed at least 18/20 complete controls.
The latter list is a benchmark shortlist, not a solution for the target of
850 or 1,050 classes. Public training overlap remains unknown, and selecting
these 85 from the control set requires a further final test.

Results are in `datasets/sketchformer-catalog-validation.json` and
`datasets/sketchformer-validation-shortlist.tsv`. To reproduce, fetch 40
examples per category, run `python tools/validate_drawing_catalog.py`, copy its
generated `catalog-validation.json.gz` into the app's private files, and run
only `CatalogValidationTest` with `validateCatalog=true`. Summarize the pulled
report using `python tools/validate_drawing_catalog.py --report REPORT_PATH`.

Vocabulary sources for a larger catalogue:

- [THINGS](https://things-initiative.org/) provides 1,854 object concepts.
  The downloaded concept table has 1,823 distinct English names; 1,183 concepts
  meet the exploratory filters `Percent_known >= .95` and `Concreteness >= 4.75`.
  These are familiarity/concreteness signals, NOT sketchability scores. THINGS
  uses photographs; here only its vocabulary metadata is used. It supplies no
  sketch training coverage or evidence of recognition by our model.
- [MultiPic](https://www.bcbl.eu/databases/multipic) provides 750 concrete-concept
  drawings with human name-agreement and visual-complexity ratings, including
  German. These ratings help curate prompts but do not replace timed gameplay
  tests; one professional drawing is not a varied training set.
- [ImageNet-Sketch](https://github.com/HaohanWang/ImageNet-Sketch) covers 1,000
  classes with web-collected black-and-white drawings. Fine-grained categories,
  rotated copies, and overlap with other sources require review before using
  it as a source of distinct, simple game motifs.

`tools/research_catalog_sources.py` audits the downloaded THINGS metadata;
`datasets/catalog-feasibility.json` records sources, hashes, targets and limits.
The generated `build/catalog-research/candidate-inventory.csv` is UNREVIEWED.
There is sufficient raw vocabulary to investigate the target seriously, but no
proven count of 850 or 1,050 suitable, recognized motifs yet. Synonyms, similar
silhouettes and language-specific ambiguities must be merged or excluded.

Human playtesting is a mandatory acceptance step. The first proposed pilot is
`datasets/human-catalog-pilot.csv`: 60 editorial candidates in three disjoint
provisional groups of twenty, including several Bavarian motifs. These groups
are hypotheses, not validated difficulty assignments or fixed-model classes.
`existing_quickdraw_label` denotes only an exact class-name match, not measured
recognition. A separate **KritzelTest** prototype is installed on the S25 with
20/30/35 disjoint playable targets, all using the same Sketchformer classifier.
The first player reported a positive impression and saved three local feedback
records. The structured 60-motif human pilot has not yet been conducted; this
initial feedback does not establish accuracy for the larger catalogue.

Suggested first round: five different people draw each motif, totalling 300
drawings; twelve people drawing 25 prompts each is one possible distribution.
Use the proposed 60/45/30-second limits and mix the groups between participants.
Record unfamiliar words and whether the drawing could be completed. Two other
people name each drawing without seeing its prompt. Separately record the app's
guess and latency. This separates confusing prompts, difficult drawing tasks,
and recognition failures. Use `datasets/human-catalog-pilot-results-template.csv`
for results. The pilot informs curation; it cannot establish final accuracy for
the entire future catalogue. Expand in reviewed batches rather than padding a
class count with unsuitable prompts. Inference must fit the 3-second guess
interval; background analysis frequency remains adjustable.
