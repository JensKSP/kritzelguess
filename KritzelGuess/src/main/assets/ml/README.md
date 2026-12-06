# Bundled Quick Draw models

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
