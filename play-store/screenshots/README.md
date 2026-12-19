# Play Store screenshots

These English screenshots show KritzelGuess **1.3.0-dev** (376) running on an
Android 16 Google APIs emulator on December 19, 2026. They use the isolated debug
package `de.koehlerspeyer.games.kritzelguess.media.qa` from
[`de15ff3`](https://github.com/JensKSP/kritzelguess/commit/de15ff3f5b10b6318a98ff37b2d4ce4e9015ddbc).
The checkout had documentation edits during capture. [Capture records](captures.json)
include the actual source revision, APK and image hashes, device settings, touch
timings, guesses and scores.

The examples in the main README and player guide retain their [December 10 capture record](https://github.com/JensKSP/kritzelguess/blob/9af2e3d3b34649613496e447a31149440406b519/play-store/screenshots/captures.json).

## Profiles and upload order

| Folder | Emulator display | Density | First guess → recognized sketch | Points |
| --- | --- | --- | --- | ---: |
| `phone/` | 1080 × 1920 | 350 dpi | Arrow → Cat | 897 |
| `tablet/` | 2560 × 1440 | 256 dpi | Fishhook → Dog | 896 |
| `tablet-portrait/` | 1440 × 2560 | 320 dpi | Coin → Cat | 873 |

The three profiles use one x86_64 emulator with display overrides. Choose a set
for each device type or combine tablet images within the
[eight-image limit](https://support.google.com/googleplay/android-developer/answer/9866151).
[English and German alt text](alt-text.json) covers all three profiles.

1. Home with Points challenge selected and the player's profile.
2. Setup for four players sharing one device at Easy difficulty.
3. Hans's drawing and the robot's first guess while the clock is running.
4. The same turn after recognition, with points and the robot's reaction.
5. Home with All you can draw selected and a new badge indicator.
6. Hans's nearby lobby searching for others. Nobody else has joined.
7. The drawing collection with recognized sketches, hints, search and filters.

## How the images were captured

The [capture test](../../KritzelGuess/src/androidTest/java/de/koehlerspeyer/games/kritzelguess/StoreScreenshotCaptureTest.kt)
sets up a fictional roster and profile, selects the prompt and plays a timed
drawing from the PlayDeveloper media project. The test runner silences speech
and badge ceremonies. A test age checker allows the lobby to open without a
Google account. The lobby screenshot shows discovery only.

After the prompt disappears, `LocalReferenceTrace.draw` measures the unobstructed
canvas through `DrawingTraceArea`. It centers the largest uniformly scaled
sketch that leaves 24 dp around the entire brush, including clearance from
visible panels. Timed touchscreen strokes drive the normal game clock and
local ViTamin-S recognition. The test rejects interrupted strokes, clipped ink,
deviation over 3% of the longer drawing dimension and recognition during the
drawing screenshot. It checks that panel bounds stay fixed at the result.
These scripted drawings do not measure freehand accuracy.

The seventh screenshot comes from separate solo games with twelve approved
sketches. `CollectionMediaTest` plays until all twelve complete drawings have
been recognized. The app keeps the same collection across the three display
sizes. The `collection` entry in the manifest records this fixture's separate
test APK, trace hashes and round results. Images 1–6 use the test APK recorded
in each profile.

## Reproduce the store sets

Use a dedicated, unlocked Google APIs emulator and set `ANDROID_HOME` to the SDK
directory. The sibling PlayDeveloper checkout provides the media plan,
approved drawing traces and collection fixture. From PlayDeveloper, choose
fresh run names and follow `tools/media/README.md` for dependencies and review.

```bash
python3 tools/media/make.py capture store-rounds --serial emulator-5554 --repo ../kritzelguess
python3 tools/media/collection.py store-collection --serial emulator-5554 --repo ../kritzelguess
```

The first command includes other media. For this refresh only the English
`screenshots` takes from `plan.json` were run through `android.take`, followed
by the English collection views. Each take uses its own drawing and result
pair. Retry a take if the model recognizes the drawing before capture finishes.
Scores and guesses vary. The captures use SystemUI demo mode with a 12:00
clock, full battery and hidden notifications. The runner restores display,
rotation and demo settings. PNGs are saved as 24-bit RGB without retouching.

After reviewing the English frames, run the following from the KritzelGuess
root. It checks the source hashes before copying the seven images per profile.
Keep the manifest and the images together.

```bash
PYTHONPATH=tools python3 - ../PlayDeveloper/build/media/{store-rounds,store-collection} <<'PY'
import hashlib, json, shutil, sys
from pathlib import Path
from capture_store_screenshots import IMAGES, PROFILES

rounds, collection_dir = map(Path, sys.argv[1:])
root = Path("play-store/screenshots")
collection = json.loads((collection_dir / "capture.json").read_text())
collection["rounds"] = json.loads((collection_dir / "report.json").read_text())
# Keep prompt IDs such as "key" as data and label every trace checksum explicitly.
collection["drawings"] = [
    {"target": target, "sha256": digest} for target, digest in collection["drawings"].items()
]
records, copies = [], []
for profile in PROFILES:
    folder = rounds / "raw/en" / profile
    record = json.loads((folder / "capture.json").read_text())
    assert record["profile"] == profile and record["language"] == "en"
    assert [record["size"], record["density"]] == collection["profiles"][profile]
    assert record["gitCommit"] == collection["gitCommit"]
    assert record["appSha256"] == collection["appSha256"]
    assert record["guesses"][-1] == record["target"]
    images = {name + ".png": record["images"][name + ".png"] for name in IMAGES}
    images["07-collection.png"] = collection["images"]["en/" + profile]
    for name, digest in images.items():
        source = collection_dir / "en" / profile / "10-collection.png" if name == "07-collection.png" else folder / name
        assert hashlib.sha256(source.read_bytes()).hexdigest() == digest, source
        copies.append((source, root / profile / name))
    records.append(dict(record, images=images))
collection["images"] = {p: h for p, h in collection["images"].items() if p.startswith("en/")}
for source, destination in copies:
    shutil.copyfile(source, destination)
manifest = {"date": collection["capturedAt"][:10], "captures": records, "collection": collection}
(root / "captures.json").write_text(json.dumps(manifest, indent=2) + "\n")
PY
```

## Standalone reference captures

The [standalone script](../../tools/capture_store_screenshots.py) remains available
for six random-prompt reference captures without PlayDeveloper. It uses the
`.qa` build and different display densities. Write those to a separate directory
to preserve the store set.

```bash
bash gradlew -PisolatedGameTest=true :KritzelGuess:assembleDebug :KritzelGuess:assembleDebugAndroidTest
python3 tools/capture_store_screenshots.py --adb "$ANDROID_HOME/platform-tools/adb" \
  --serial emulator-5554 --output build/store-screenshots/references
```

The standalone runner uses the original reference vectors or traced raster
artwork, with touches paced at 260 dp/s and 180 ms between strokes. It captures
the drawing during playback and stops drawing on recognition. The historical
[950-object placement study](../../datasets/drawing-placement/README.md)
evaluated complete references on its original profiles.

## Cleanup

After capture and any placement tests, remove the isolated test and app
packages used on the emulator. Substitute `.qa` for `.media.qa` if running the
standalone workflow.

```bash
adb -s emulator-5554 uninstall de.koehlerspeyer.games.kritzelguess.media.qa.test
adb -s emulator-5554 uninstall de.koehlerspeyer.games.kritzelguess.media.qa
adb -s emulator-5554 shell pm list packages | grep kritzel
```

## Media trace format

PlayDeveloper owns new artwork, shot selection, review and exports. The test
records the visible stroke and frame in `drawingCapture`, and the input type,
timing, completed strokes and stop phase in `drawingPlacement.playback`.
The trace digest links a recording to its drawing approval.

The isolated `.media.qa` instrumentation accepts `mediaTarget` and reads
`files/media.json` in the QA app's private directory. Version 1 contains a
matching `target` and `strokes`, each an array of `[x, y, elapsedMs]` positions
in a 0–1024 square. Times increase across all strokes, including at least 40 ms
between a lift and the next touch. The test selects the target's actual difficulty
and uses the game configuration's allowlist for prompt selection. The complete
classifier, sampling, clock and scoring remain active. Only the test APK reads
the trace or the host's optional video cues.

Store the scene separately in `files/scene.json`. Its four ordered `players`
each have a unique `name` and a unique `symbol` from the game's `PlayerSymbol`
enum. The setup shows the full roster. For each new game the test moves
`artist` to the first seat and uses the first `playerCount` seats. The lobby
checks the same artist's symbol. The capture fixture sets `roundSeconds`
directly (30 to 120 in steps of 15). `drawAtMs` is the earliest time in
the round to start drawing, always after the prompt disappears. The test
records the scene, actual playing order and difficulty in `capture.json`.

The reference artwork's authors and licenses are listed in
`KritzelGuess/src/main/assets/licenses/artwork/`. The app's About screen includes
these notices. App UI and the pretzel mark are covered by the repository's MIT
license. See the [third-party notices](../../THIRD_PARTY_NOTICES.md) for all credits.
