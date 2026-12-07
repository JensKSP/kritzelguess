# ViTamin-S in KritzelGuess

Points challenge and All you can draw use the same FP32 image encoder at every difficulty. ONNX Runtime runs it locally on Android. The corresponding text encoder embedded the 950 English prompt descriptions before the build. The app loads only the image encoder and prepared text vectors. Changing the language changes the displayed names. The three disjoint prompt sets contain 150, 300 and 500 IDs. All 950 IDs compete as possible answers at every difficulty.

| File | Contract |
| --- | --- |
| `vision.onnx` | ViTamin-S input `pixel_values`, float32, NCHW 1 × 3 × 224 × 224. Output is a 384-dimensional image feature vector. |
| `text-vectors.bin` | 950 normalized rows of 384 little-endian float32 values each |
| `ids.txt` | One ID for each row in the text matrix, in matching order |
| `easy.txt`, `medium.txt`, `hard.txt` | Drawing prompts by difficulty |

The renderer centers the strokes drawn so far on white, preserves their aspect ratio and fits the longest dimension to 224 / 1.2 pixels. Black strokes have round caps and a width of 2% of the image width. RGB channels are divided by 255, then normalized using means (0.48145466, 0.4578275, 0.40821073) and standard deviations (0.26862954, 0.26130258, 0.27577711). The encoder runs off the UI thread. Dot products with all 950 text vectors determine the ranking. Ties favor the earlier ID in `ids.txt`. Displayed relative confidences are uncalibrated.

The first guess can appear after three seconds on Easy, four on Medium and five on Difficult. Each visible guess starts a three-second wait. Drawing changes update the ranking. Otherwise the game continues down the existing ranking, skipping guesses already shown this round. The shipped recognition pipeline classifies objects. It does not detect handwriting.

The weights come from [ViTamin-S revision a331613](https://huggingface.co/jienengchen/ViTamin-S/tree/a33161305bb0c4154173fdb306de6a224440f616). See `ViTamin-LICENSE.txt` for the model license. The 950 PNGs in `references/` contain the exact pixels evaluated in the [catalog study](../../../../../datasets/catalog-950/top5/README.md), which reports reference and held-out phone results separately. See `assets/licenses/artwork/` and the in-app About screen for attribution. Use `tools/expansion/export_game.py` to export the prepared text matrix, prompt lists and images from the study data.

| File | SHA-256 |
| --- | --- |
| `vision.onnx` | `8fa56cf03648b938a3b97006edf3d74d5d5725191333b7ee3910d80318d30fc0` |
| `ids.txt` | `2899db8c33722721a329507ce2d1dd488f462fe746fdb1f4205dd3dfcf9bcc32` |
| `text-vectors.bin` | `4ae575163785b65c3095cd4afff1e43f6c25a652cda93f3513f43d19f061a4b3` |
