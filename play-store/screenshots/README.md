# Play Store screenshots

These English screenshots show the [picture journey](../../docs/player-guide.md#picture-journey)
of KritzelGuess 1.4.0 on an Android 16 Google APIs emulator on December 28, 2026.
They use the isolated debug package `de.koehlerspeyer.games.kritzelguess.media.qa`
from [`9e13966`](https://github.com/JensKSP/kritzelguess/commit/9e1396682f2ab7da1cbb464eabc2e94855b0e295),
which still calls itself 1.3.0-dev (425). [Capture records](captures.json) include
the source revision, APK and image hashes, device settings, touch timings and stars.

## Profiles and upload order

| Folder | Emulator display | Density |
| --- | --- | --- |
| `phone/` | 1080 × 1920 | 350 dpi |
| `tablet/` | 2560 × 1440 | 256 dpi |
| `tablet-portrait/` | 1440 × 2560 | 320 dpi |

Each set fills the
[eight-image limit](https://support.google.com/googleplay/android-developer/answer/9866151).
Choose a set for each device type.
[English and German alt text](alt-text.json) covers all three profiles.

1. The finished farm with six drawings and 13 of 18 stars.
2. A recognized cat, finished with the pencil.
3. The map with the finished farm and the open village.
4. The choice of a cat, an owl or an eagle for the barn roof.
5. The robot recognizes a pig for two stars.
6. The hat with the pins earned on the farm.
7. The Quick game page with its three games and the high scores.
8. Setup for four players sharing one device.

The hidden drawings and surprises of the journey stay out of the pictures and texts.

## How the images were captured

`JourneyMediaTest` from the PlayDeveloper media project plays the whole farm in the
isolated app. It sets up a fictional profile, chooses a level for each spot and draws
the reference with touches paced at 260 dp/s and 180 ms between strokes. The app's
clock, guess timing and local ViTamin-S recognition run as in any game. When the robot
knows a drawing early, the test taps the pencil and finishes the remaining strokes. It
checks the number of strokes and the stars before it places the drawing.

`LocalReferenceTrace` measures the unobstructed canvas through `DrawingTraceArea`. It
centers the largest uniformly scaled sketch that leaves 24 dp around the entire brush,
including clearance from visible panels. These scripted drawings do not measure
freehand accuracy.

## Reproduce the store sets

Use a dedicated, unlocked Google APIs emulator and set `ANDROID_HOME` to the SDK
directory. The Gradle init script of the sibling PlayDeveloper checkout adds the test
to the isolated test APK without changing this checkout. Choose a fresh run name.
The command captures all three profiles in English and German.

```bash
python3 tools/media/journey.py capture store-journey --serial emulator-5554 --repo ../kritzelguess
```

The captures use SystemUI demo mode with a 12:00 clock, full battery and hidden
notifications. The runner restores display, rotation and demo settings. PNGs are saved
as 24-bit RGB without retouching.

After reviewing the English frames, run the following from the KritzelGuess root. It
checks the source hashes before copying the eight images per profile. Keep the manifest
and the images together.

```bash
python3 - ../PlayDeveloper/build/media/store-journey play-store/screenshots <<'PY'
import hashlib, json, shutil, sys
from pathlib import Path

run, root = map(Path, sys.argv[1:])
shots = ("farm", "drawing", "map", "choice", "recognized", "badges", "quick", "turns")
captures, copies = [], []
for profile in ("phone", "tablet", "tablet-portrait"):
    source = run / "en" / profile / "journey"
    record = json.loads((source / "capture.json").read_text())
    assert (record["profile"], record["language"]) == (profile, "en")
    images = {}
    for number, shot in enumerate(shots, 1):
        image = source / f"journey-{shot}.png"
        digest = hashlib.sha256(image.read_bytes()).hexdigest()
        assert digest == record["images"][image.name], image
        images[f"{number:02}-journey-{shot}.png"] = digest
        copies.append((image, root / profile / f"{number:02}-journey-{shot}.png"))
    captures.append(dict(record, images=images))
assert len({(r["gitCommit"], r["appSha256"], r["testSha256"]) for r in captures}) == 1
for image, destination in copies:
    shutil.copyfile(image, destination)
manifest = {"date": captures[0]["capturedAt"][:10], "captures": captures}
(root / "captures.json").write_text(json.dumps(manifest, indent=2) + "\n")
PY
```

## Standalone reference captures

The [standalone script](../../tools/capture_store_screenshots.py) remains available
for the quick game without PlayDeveloper: Home, the player setup, a random drawing before
and after its recognition, All you can draw and the nearby lobby. The round in the
[player guide](../../docs/player-guide.md#your-first-round) comes from it: a backpack, on
December 28, 2026, in the phone profile at 420 dpi. The script uses the `.qa` build and
different display densities. Write its images to a separate directory to preserve the
store set. The lobby needs an emulator with Bluetooth.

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
