# KritzelPilot drawing recognition experiment

This report documents the experimental classifier head in the separate offline Android pilot as of December 7, 2026. The current game uses the original ViTamin-S encoder with 950 text vectors. [Current game model](../../KritzelGuess/src/main/assets/ml/README.md)

The pilot offered 24 new prompts split into six easy, 13 medium and five difficult tasks. Difficulty was provisional. Every inference ranked all 1,050 answers.

## Evidence before the pilot

| Candidate | Development computer | Android | In the playable game |
| --- | --- | --- | --- |
| TinyCLIP 8M | 2/60 top-1 against 500. Reference weights reproduced the ranking. | No measurement found | No |
| SketchCLIP | 38/60 against 500. The sketch-specific author implementation recomputed image-conditioned text features per drawing, taking about 4.8 s on the development CPU. The checkpoint lacked a random visual context. The comparison used seed 1. | No measurement found | No |
| ViTamin-S | 33/60 against 500, then 1,735/6,900 on the larger sketch sample against 500. | Separate S25 FP32 ONNX benchmark, 1,200 analyses, median 178.5 ms, p95 199.8 ms | No |
| SigLIP 2 B/16 | 43/60 against 500, best on this small sample. Verified ONNX export, 187.6 MB for FP16 vision encoder and 500 text vectors. | No measurement found | No |
| Sketchformer | Weights with 345 fixed outputs available | 5,400/6,900 top-1 on the original supported-class test | Yes, including the earlier 85-word prototype |

The 60 drawings came from twelve known categories. There were no positive examples for the 155 additional names in that study. Local weights, evaluation code and reference reports existed for SketchCLIP, ViTamin-S and SigLIP. ViTamin and SigLIP also had verified encoder exports. Literature research had not established recognition of the new prompts or S25 latency for SketchCLIP or SigLIP.

The pilot chose **ViTamin-S FP32** because its verified Android export fit the three-second guess interval. A sketch-specific head reused it while preserving competition among all 1,050 outputs. SketchCLIP and SigLIP remained candidates for later work. [Earlier model contracts and measurements](archive/model-history.md)

## Training and held-out evaluation

- The image encoder maps a finished or partial drawing to 384 features. The original 1,050 text vectors used three drawing descriptions per English term. A ridge-regression component adapted the image-to-text mapping to sketches. A second linear component with bias used labeled symbols and negative QuickDraw examples for the 24 new terms. Both were combined into one weight matrix. All rows, word order and weights were frozen and hashed.
- Development used 2,970 existing QuickDraw embeddings from 297 known categories and 80 depictions of the new terms from independent symbol sources. Some new prompts had only one development drawing. On a separate 2,970 known-class QuickDraw sample, the adapted head ranked the correct answer first 795 times, compared with 637 using text vectors alone. A pilot term displaced the correct known class 248 times. This control used the existing FP16 embeddings. [Development data, sources and hashes](development.json)
- The held-out source was the *Handheld Device Doodle Art Dataset*. For each prompt, 64 files were read from disjoint number ranges and six distinct drawings were selected for shape diversity before inference, accounting for reflections. No files from this source were used for adaptation. Some drawings are distorted or hard for people to interpret. Author counts are unknown, and six files do not estimate a population hit rate.
- Complete contact sheets were visually checked and frozen before scoring, including difficult examples. Centerlines reconstructed from the rasters were replayed through the drawing path. Original stroke order and timing were unavailable. [Sources and licenses](SOURCES.md)

## Results against 1,050 answers

On the development computer the original encoder with unmodified text vectors got **21/144** first guesses right. The adapted head reached **48/144**. The same frozen model on the S25 reached **49/144** top-1 and **66/144** top-3. Android Canvas and desktop Pillow rasterized the inputs. Winning a pilot round required a correct visible guess at the top of the ranking.

| New prompt | Provisional level | S25 correct / 6 | Example wrong first guess |
| --- | --- | ---: | --- |
| Balloon | Easy | 2 | Car |
| Heart | Easy | 2 | Thermometer |
| Mirror | Easy | 0 | Cookie |
| Volcano | Easy | 0 | Mountain |
| Cheese | Easy | 3 | House |
| Corn on the cob | Easy | 0 | Fish |
| Microscope | Medium | 4 | Fish |
| Refrigerator | Medium | 0 | Book |
| Wardrobe | Medium | 1 | Sofa |
| Printer | Medium | 4 | Airplane |
| Pencil sharpener | Medium | 0 | Book |
| Thermometer | Medium | 0 | Water gun |
| Avocado | Medium | 3 | Pear |
| Wheelchair | Medium | 3 | Bicycle |
| Pumpkin | Medium | 6 | — |
| Grasshopper | Medium | 0 | Horse |
| Chicken | Medium | 3 | Goose |
| Goose | Medium | 5 | Foot |
| Ostrich | Medium | 0 | Goose |
| Wrench | Difficult | 4 | Car |
| Banjo | Difficult | 0 | Wrench |
| Eagle | Difficult | 4 | Deer |
| Forklift | Difficult | 5 | Truck |
| Tulip | Difficult | 0 | Whale |

Fourteen terms had at least one hit, thirteen at least two and ten none. The pilot demonstrated recognition of some new terms. Its error rate did not establish a playable catalog of 850 or 1,050. Similar silhouettes such as volcano/mountain and severely squashed drawings were apparent failure modes. The separate effects of drawing style, labels and model were not measured. [S25 predictions](heldout-s25.json) · [Desktop predictions and ranks](heldout-host.json)

## In-game measurements

The pilot used the game's UI and background worker for model loading, rasterization and inference, with thread checks for loading and inference. Changed drawings were analyzed every 500 ms. Visible guesses were separated by at least three seconds, with an initial wait of three, four or five seconds by difficulty. The prompt and difficulty selection code had no access to the rankings.

- **Samsung Galaxy S25 (SM-S931B).** ONNX Runtime Android 1.32.0, CPU, four threads. Model startup took 227 ms. Across 144 complete drawings, median latency was 145 ms, p95 189 ms and maximum 199 ms, including rendering, features and ranking.
- **Size and memory.** Encoder 88,366,247 bytes, head 1,617,000 bytes, total 89.98 MB plus text IDs, app and runtime. Device-test PSS was 104 MiB before model startup, 307 MiB just after and 379 MiB after 144 analyses. PSS apportions shared pages.
- A three-round touch replay went from player selection to the results screen. When available it used a drawing already recognized in the separate device test. For balloon, the game guessed fish after 3.04 s and balloon after 6.07 s. The last guesses were bench for wardrobe and tractor for forklift. Both rounds were skipped after scoring the complete input. This exercised a real in-game win. The input was automated.
- Across those rounds, 18 analyses took a median of 148 ms, maximum 179 ms. Three PSS samples including UI, test driver and model ranged from 524 to 534 MiB. Longer games were not measured. [In-game measurements and visible guesses](game-s25.json)

## Playtest and reproduction

The historical KritzelPilot build let players start a game, choose a player and draw the new prompt. After each round they could flag confusing terms, excessive drawing effort or wrong guesses and leave a comment. Reports recorded the target, strokes, model version and visible guesses. Meaningful human comparison requires several people drawing without a reference. Difficulty and playability remained provisional. Tablet measurements were pending.

The pilot variant used the bundled weights and did not need network access for Android classification. The following commands apply to the historical pilot checkout:

```sh
bash gradlew checkSourceFileSize check :KritzelGuess:assembleExpandedTrial
bash gradlew -PexpandedTrialTests=true -PexpandedTrialE2e=true :KritzelGuess:assembleExpandedTrial :KritzelGuess:assembleExpandedTrialAndroidTest
```

The QA package suffix was `.zeichenpilot.qa`. Run `PilotDeviceTest` on the complete cohort before `PilotGameTest`, which may select recognizable examples for its interaction test. Only the first test supplies the frozen cohort's hit count.

The [evaluation scripts](../../tools/expansion) use the previously checked model, symbol and QuickDraw caches. `text_features.py` builds the ordered text matrix, `adapt.py` freezes the classifier head, `handheld.py` reads the licensed subset and `handheld_test.py` freezes 144 model-independent test drawings. `evaluate.py` evaluates them on the development computer. Only Android instrumentation supplied the phone results.
