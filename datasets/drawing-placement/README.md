# Recognition after screen placement

Recorded on 2026-12-10 with the bundled ViTamin-S recognition bundle 2.0.0.
The Android 16/API 36 x86 emulator ran real ONNX inference. Phone and tablet
viewports come from actual app screenshots at the three display profiles below.
These are emulator layouts, rather than measurements of physical tablet hardware.

Drawings are centered in the measured space between the visible panels. Uniform
scaling makes each complete drawing as large as possible with 24 dp of clearance,
including the brush radius. The encoder, text vectors and inference preprocessing
are unchanged. `reports.zip` preserves the three complete JSON reports byte for byte;
`manifest.json` records their hashes and summaries. Unzip it to inspect individual
objects. Each report includes the screenshot/APK hashes, model manifest,
measured canvas, controls, viewport, margins and per-object results.

| Profile | Display | Margin | Top-five recognition, before / after | Unchanged target ranks |
| --- | --- | --- | --- | --- |
| Phone | 1080 × 1920, 420 dpi | 63 px | 926 / 926 of 950 | 950 / 950 |
| Tablet landscape | 2560 × 1440, 320 dpi | 48 px | 926 / 926 of 950 | 950 / 950 |
| Tablet portrait | 1440 × 2560, 320 dpi | 48 px | 926 / 926 of 950 | 950 / 950 |

There are **zero placement regressions**. All 19 family-catalog replacements rank
within the first five guesses on all three profiles. The three live screenshot
rounds also finish with actual model recognition.

This suite reconstructs strokes from reference artwork: 764 original vector
fixtures and 186 raster reconstructions. The 24 existing trace misses remain at
exactly the same ranks after placement; their IDs and predictions are in each
report. The earlier reference-PNG benchmark evaluates images rather than these
reconstructed strokes. Neither benchmark establishes children's freehand accuracy.
Complete top-five lists match before/after for 946, 949 and 949 objects respectively;
the small ordering differences do not change any target's rank.

## Reproduce

The [December 10 capture record](https://github.com/JensKSP/kritzelguess/blob/9af2e3d3b34649613496e447a31149440406b519/play-store/screenshots/captures.json)
contains the original test geometry. For a new comparison, follow
[the standalone reference captures](../../play-store/screenshots/README.md#standalone-reference-captures)
and keep the QA app and test APKs installed until this check finishes. The runner
leaves the measured areas of each profile in `build/store-screenshots`. The journey
pictures in the store set have a different record that this test does not read.

```bash
manifest=build/store-screenshots/placement.json
package=de.koehlerspeyer.games.kritzelguess.qa
jq -s '{captures: .}' build/store-screenshots/{phone,tablet,tablet-portrait}/capture.json > "$manifest"
adb -s emulator-5554 push "$manifest" /data/local/tmp/kg-drawing-placement.json
adb -s emulator-5554 shell run-as "$package" cp /data/local/tmp/kg-drawing-placement.json files/drawing-placement-captures.json
adb -s emulator-5554 shell am instrument -w -r \
  -e class de.koehlerspeyer.games.kritzelguess.DrawingPlacementModelTest \
  -e placementRecognition 1 \
  "$package.test/de.koehlerspeyer.games.kritzelguess.KritzelGuessTestRunner"
```

The test compares every catalog entry before placement and at all three measured
placements, saves all reports, then fails if any formerly recognized trace leaves
the top five. Pull `files/drawing-placement/phone.json`, `tablet.json` and
`tablet-portrait.json` with `adb exec-out run-as` to preserve the results.
It evaluates all 950 fitted stroke snapshots through the model; the screenshot
rounds separately exercise live document updates, inference cadence and recognition UI.
