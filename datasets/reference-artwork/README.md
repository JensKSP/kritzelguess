# Complete reference drawings for KritzelCheck

This archive documents the earlier KritzelCheck review app. The [five-guess study](../catalog-950/top5/README.md) records the final 950 reference drawings for the ViTamin-S game.

The archive contains **1,050 core terms and 26 reserve motifs**. Bavarian additions include a chamois-hair hat ornament (Gamsbart), traditional hat, wheat-beer glass, Haferl mug and weather house. The core already includes a one-liter beer stein, lederhosen, dirndl, pretzel, gingerbread heart, white sausage and beer mat. KritzelCheck lets reviewers change the provisional difficulty.

## Review sequence

1. Select a finished vector or draw the entire object.
2. Inspect the complete picture independently of the model. For example, check a hand for a thumb, four fingers and both wrist outlines. Check a front-facing cat for both eyes and facial features.
3. Freeze the reviewed geometry with SHA-256.
4. Evaluate the complete strokes on the device. Record missing classes, wrong guesses and inputs that exceed the model's complexity limit.
5. Ask people to judge clarity, drawing quality and difficulty.

The model never determines when a reference drawing is complete. Even a QuickDraw file containing all recorded strokes can be unfinished because the original game ended on recognition. The contact sheets received visual editorial review before inference. Human playtesting and measurement of general recognition accuracy are separate steps.

## Files and reproduction

- `catalog.json.gz` records complete geometry, source, author, license, modifications, checksums and completion review for each image.
- `editable-sources.zip` contains the selected editable SVG sources, manifest and notices. Editing them requires no model access.
- `corrections.zip` contains drawings that replaced a reference after the final selection, with their editable sources. The cow and the chicken were redrawn because the traced icons had open outlines and detached legs, the key because it lacked a hole and a clear bit, and the carriage because it looked like a covered wagon. The drawings for the picture journey followed because their traced double lines or loose parts were hard to copy with a finger. The horse, turkey, sheep and goat came with the levels of the farm: the model had taken three of them for a dog, a goose and a ram, and the sheep had loose parts. Twelve more followed with the levels of the other places. The model had taken the jacket for a life jacket, the hedgehog for a circular saw and the canoe for a vanilla pod. The apron showed a person and an oven as well. The easter egg, shorts, bathrobe, caterpillar, bee, dragonfly, starfish and snake had loose parts, double lines or too much detail for a finger. The bench had half a tree beside it. Ten more showed something besides the object: the yogurt a cow's head, the toothpaste a toothbrush, the egg cup an egg with a chicken, the curling iron a head with curlers, the inhaler a face, the plate a second plate with cutlery, the freezer a snowflake, the beanbag a person, the bird bath a bird and the surfboard a beach. A reference shows only the object itself.
- `licenses/` contains notices, license texts or links to the legal terms.
- `tools/prepare_catalog_review.py` exports the review app assets. `tools/check_finished_references.py` checks coverage and agreement between the geometry, source archive and shipped strokes.

```sh
python3 tools/check_catalog_candidates.py
python3 tools/prepare_catalog_review.py
python3 tools/check_finished_references.py
```

The review app renders the recorded strokes sent to the model, with coordinates 0–255, scale 3, margin offset 128 and stroke width 12. It uses the full geometry and the model's original preprocessing. If a full drawing exceeds 200 relative points, the app records it as unsupported and still displays the complete preview for review. It also checks the stroke endpoints in the native input tensor.

## Artwork sources

| Collection | License | Source |
| --- | --- | --- |
| Tabler, Paweł Kuna | MIT | [Tabler](https://github.com/tabler/tabler-icons/blob/main/LICENSE) |
| Lucide contributors and Feather authors | ISC/MIT | [Lucide](https://github.com/lucide-icons/lucide/blob/main/LICENSE) |
| Game-icons, credited per file | CC BY 3.0 | [Game-icons](https://game-icons.net/about.html) |
| OpenMoji | CC BY-SA 4.0 | [OpenMoji](https://github.com/hfg-gmuend/openmoji) |
| Mulberry Symbols, Steve Lee | CC BY-SA 4.0 | [Mulberry Symbols](https://github.com/mulberrysymbols/mulberry-symbols/blob/master/docs/README.md) |
| Font Awesome, Dave Gandy | CC BY 4.0 | [Font Awesome](https://fontawesome.com/license/free) |
| Original KritzelGuess vectors | MIT | [Project license](../../LICENSE) |

The dataset records exact source revisions and SVG checksums. Conversions to monochrome outlines, normalization and additions are recorded as modifications. Adapted CC BY-SA images and their stroke representations retain CC BY-SA 4.0. Other images retain their individual licenses. The review app credits the author and license below each image and includes the notices and editable source archive.

## Historical model verification

The Sketchformer tested in KritzelCheck had 345 fixed outputs. Of the 1,076 core and reserve motifs, 318 mapped to model classes and 758 did not. Among the 1,050 core terms, 297 mapped and 753 did not. An image for an unmapped term could not add a class to Sketchformer. A confident prediction for a different object counted as a failure.

`CatalogReviewVerificationTest` rendered each complete reference on the device, checked its content, frozen geometry and full model input, and wrote every result to `reference-verification.json`. Failed examples were retained. Device results are recorded as a separate dataset.
