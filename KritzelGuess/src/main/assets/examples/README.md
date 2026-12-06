# Timeout example doodles

`doodles.bin` contains compact examples for all 100 Easy, 200 Medium and 345
Difficult prompts. Each example must be recognized as the expected object by
that difficulty's actual bundled model and Android preprocessing pipeline.
Examples appear only after a timeout, with the caption "One way to draw it".

The source is Google's [Quick, Draw! simplified dataset](https://github.com/googlecreativelab/quickdraw-dataset),
under CC BY 4.0. Attribution and the license are available in the app's license
screen. Drawings are scaled and smoothed using the same geometry as the game.
These are illustrative examples, not a guarantee that every human rendition
will be recognized. Model weights and game recognition rules are unchanged.

## Storage

There are no stored bitmaps or runtime downloads. Android compresses the binary
asset inside the APK and transparently decompresses it on read. It contains `TDE1`,
an unsigned 16-bit record count, and records in this order:

- Java UTF label (ASCII, lowercase, spaces instead of underscores).
- One byte of model flags: 1 = Easy, 2 = Medium, 4 = Difficult.
- Unsigned 16-bit stroke count.
- For each stroke: unsigned 16-bit point count, then pairs of unsigned 8-bit x/y
  coordinates from the source's 0–255 grid.

Counts and lengths use big-endian byte order. Drawings shared by multiple models
are stored once with multiple flags. `DoodleExample.toSnapshot` defines the
exact scale, offset and brush used by both the popup renderer and device tests.
Even the uncompressed example asset has a test-enforced 200 KiB limit.
The current set has 433 unique drawings: 44,822 bytes before packaging and
42,270 bytes compressed in the debug APK (about 41 KiB). All 645 label/model
combinations passed the device regression on a Pixel Tablet on 2026-12-03.
Source IDs and selection confidence live in `datasets/doodle-examples-selection.json`
in the repository; candidate data and provenance are not packaged in the app.

## Rebuild and validate

Run from the repository root with an Android device connected:

```sh
python3 tools/doodle_examples.py fetch --count 80
bash gradlew :KritzelGuess:installDebug :KritzelGuess:installDebugAndroidTest
adb shell run-as de.koehlerspeyer.games.kritzelguess mkdir -p files
adb shell "run-as de.koehlerspeyer.games.kritzelguess sh -c 'cat > files/doodle-candidates.json.gz'" < build/doodle-examples/candidates.json.gz
adb shell am instrument -w -r -e class de.koehlerspeyer.games.kritzelguess.DoodleExampleCurationTest -e curateExamples true de.koehlerspeyer.games.kritzelguess.test/androidx.test.runner.AndroidJUnitRunner
adb exec-out run-as de.koehlerspeyer.games.kritzelguess cat files/doodle-selection.json > build/doodle-examples/selection.json
python3 tools/doodle_examples.py pack build/doodle-examples/selection.json
bash gradlew :KritzelGuess:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=de.koehlerspeyer.games.kritzelguess.DoodleExamplesTest,de.koehlerspeyer.games.kritzelguess.ui.RoundResultUiTest
```

The opt-in curator seeks a correctly recognized example with at least 80%
confidence; if none reaches that level, it selects the highest-confidence
correct top prediction, which satisfies the game's `RecognitionPolicy`.
It fails if any prompt has no recognized candidate. The permanent regression
test reopens the final packed asset and checks all 645 label/model combinations
through `ClassifierFactory` and `RecognitionPolicy` on the device. Rerun it
after changing examples, model weights, catalogs, preprocessing or recognition.

For a byte-for-byte rebuild of the existing asset, run `fetch` and then `pack`
with `datasets/doodle-examples-selection.json`, without rerunning the curator.
Candidate batches are kept only under the ignored `build/doodle-examples/` directory.
