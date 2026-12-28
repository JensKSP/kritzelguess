# ViTamin-S in KritzelGuess

Points challenge and All you can draw use the same FP32 image encoder at every difficulty. ONNX Runtime runs it locally on Android. The corresponding text encoder embedded the 950 English prompt descriptions before the build. The app loads only the image encoder and prepared text vectors. Changing the language changes the displayed names. The three disjoint prompt sets contain 150, 300 and 500 IDs. All 950 IDs compete as possible answers at every difficulty.

| File | Contract |
| --- | --- |
| `vision.onnx` | ViTamin-S input `pixel_values`, float32, NCHW 1 × 3 × 224 × 224. Output is a 384-dimensional image feature vector. |
| `text-vectors.bin` | 950 normalized rows of 384 little-endian float32 values each |
| `ids.txt` | One ID for each row in the text matrix, in matching order |
| `easy.txt`, `medium.txt`, `hard.txt` | Drawing prompts by difficulty |

The renderer centers the strokes drawn so far on white, preserves their aspect ratio and fits the longest dimension to 224 / 1.2 pixels. Black strokes have round caps and a width of 2% of the image width. RGB channels are divided by 255, then normalized using means (0.48145466, 0.4578275, 0.40821073) and standard deviations (0.26862954, 0.26130258, 0.27577711). The encoder runs off the UI thread. Dot products with all 950 text vectors determine the ranking. Ties favor the earlier ID in `ids.txt`. Displayed relative confidences are uncalibrated.

The first guess can appear after three seconds on Easy, four on Medium and five on Difficult. Each visible guess starts a three-second wait. Drawing changes update the ranking. The game guesses only answers with at least 2% of the relative confidence (`GameConfig.minimumGuessConfidence`), best match first, and skips guesses already shown this round. When none is left it waits until the drawing changes. The shipped recognition pipeline classifies objects. It does not detect handwriting.

The 2% limit comes from a desktop run of this bundle on 4,960 images. A finished freehand sketch leaves about five guesses and never more than 16 in this sample. The target is among them for 45% of these sketches, compared with 43% for the first five ranks. Of the 950 reference drawings, 943 keep their own answer. The others are `cave`, `can_opener`, `cookie_cutter`, `envelope`, `glacier`, `gong` and one borderline case, `harpoon`. A single dot matches nothing. Scribbles that resemble an object, such as a line or an arrow, still get a few guesses. Raw similarity does not separate scribbles from drawings.

The weights come from [ViTamin-S revision a331613](https://huggingface.co/jienengchen/ViTamin-S/tree/a33161305bb0c4154173fdb306de6a224440f616). See `ViTamin-LICENSE.txt` for the model license. The current bundle applies the frozen [family catalog](../../../../../datasets/family-catalog/selection.json) to the earlier [catalog study](../../../../../datasets/catalog-950/top5/README.md). Nineteen objects were replaced; the encoder and the other 931 text rows are unchanged. Weapon and religious subjects remain by editorial choice. See `assets/licenses/artwork/` and the in-app About screen for attribution.

## Recognition bundle version

`manifest.json` identifies **bundle 2.0.0**, catalog revision `family-1` and preprocessing revision `sketch-ink-v1`. This version describes the complete recognition bundle, independently of the Android app version. The upstream encoder revision still identifies the original, unchanged image encoder; this update is not a retrained encoder.

Bump `BUNDLE_VERSION` in `tools/expansion/family_catalog.py` when the encoder, text matrix, answer IDs, difficulty pools or preprocessing contract changes. Update the corresponding component revision and regenerate the manifest. Its SHA-256 entries bind the version to the exact shipped files. The nearby compatibility fingerprint includes both the manifest and those files, so mixed recognition bundles cannot start a match together.

## Export and verification

The frozen family dataset contains the 19 ordered text rows, complete PNG/SVG artwork with sources and licenses, translations, and expected file hashes. Incoming prompts inherit the outgoing difficulty slots. Turkey, sewing needle and microchip have an editorial Difficult rating in this bundle. The turkey was redrawn later. Its current picture is in `datasets/reference-artwork/corrections.zip`, which the family exporter and its check read too.

`tools/expansion/export_game.py` rebuilds the historical baseline and then applies `family_catalog.py`. The family exporter removes replaced references, updates all nine locales and credits, and checks that every retained text row is unchanged. To reapply or verify the frozen overlay without the earlier model-research caches:

```sh
python3 tools/expansion/family_catalog.py --export
python3 tools/expansion/family_catalog.py
python3 tools/check_translations.py
```

For fresh desktop CPU inference, use the existing evaluation environment with NumPy, ONNX Runtime, ONNX, Pillow and tokenizers:

```sh
OPENBLAS_NUM_THREADS=1 python tools/expansion/family_evidence.py
```

The script checks every shipped reference against all 950 answers, runs each new reference ten times, and evaluates the frozen 160 additional inputs: 19 references, 114 rotated or line-width variants, 15 alternative icon styles and 12 freehand examples. [Reference results](../../../../../datasets/family-catalog/reference-results.csv), [per-object evidence](../../../../../datasets/family-catalog/replacement-results.csv) and [every evaluated drawing, including misses](../../../../../datasets/family-catalog/drawing-results.csv) are separate reports.

Rotations and stroke changes are correlated copies, and repeated identical runs establish repeatability only. The alternative icons were used during development. Existing freehand evaluation samples cover only tree and heart, six drawings each; they are reused from the previous study, not a new independent study. This evidence does not establish a recognition rate for children's drawings or timed child play.

Run `BundledRecognitionTest`, `FamilyRecognitionTest`, `LocalizationTest` and `ui.SymbolPickerTest` with `:KritzelGuess:connectedDebugAndroidTest` to check the packaged Android bundle. `FamilyRecognitionTest` compares all 160 frozen inputs with the desktop ranks, records misses rather than dropping them, repeats the new reference rankings, and writes `family-recognition-report.json` to the app's external files directory. `datasets/family-catalog/device-fixtures` is included only in the instrumentation APK, not in the distributed game.

Connected tests may remove the QA app after completion. The test also writes the complete report as checksummed chunks to its captured log. Run `python3 tools/expansion/read_family_android.py --results <connected-test-results-directory>` afterward to preserve the verified device reports in the family dataset. Report filenames include the device model and Android API so runs on different API levels remain separate. Use an isolated QA package for local device tests when another debug signing key is already installed; no production app data needs to be removed.

For example, select one test device with `ANDROID_SERIAL=<test-device>` and pass `-PisolatedGameTest=true -PqaApplicationIdSuffix=.family.qa` to Gradle. The default isolated suffix remains `.qa`. Isolated results are written under `build/game-qa/KritzelGuess/outputs/androidTest-results/connected/debug`.

| File | SHA-256 |
| --- | --- |
| `vision.onnx` | `8fa56cf03648b938a3b97006edf3d74d5d5725191333b7ee3910d80318d30fc0` |
| `ids.txt` | `1205d838845e6b2900c6e741c28995e3feccea92b4fc29a6feebc90e4be4a380` |
| `text-vectors.bin` | `784e676c6fda0339ccd14b27746ff7722dcfed8910453a0818623c160d8e0d69` |
