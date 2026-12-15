# Screenshot provenance

The current captures show the development build with ViTamin-S, both local game
formats and the nearby lobby. They were recorded on 2026-12-10 from the isolated
debug package `de.koehlerspeyer.games.kritzelguess.qa`. `captures.json` records
each capture's exact source commit, working-tree state, app version, APK/image
hashes, paced touch input and actual recognition results. Use that record for
reproduction rather than assuming a later documentation commit is the source.

## Profiles and upload order

All images show the English app. The English and German store listings can use
these same captures. The previous German and three-model images are superseded.

| Folder | Emulator display | Density | Orientation |
| --- | --- | --- | --- |
| `phone/` | 1080 × 1920 | 420 dpi | Portrait |
| `tablet/` | 2560 × 1440 | 320 dpi | Landscape |
| `tablet-portrait/` | 1440 × 2560 | 320 dpi | Portrait |

The profiles use 9:16 portrait and 16:9 landscape framing, matching the
[Play preview-asset guidance](https://support.google.com/googleplay/android-developer/answer/9866151).
The captures use one Android 16/API 36 x86_64 emulator with display overrides.
They show the actual responsive app layouts, rather than photographs of physical
devices or evidence of tablet hardware performance.

Upload the numbered files from each selected folder in order:

1. Home with Points challenge selected.
2. Four-player pass-and-play setup on one device.
3. A real drawing round after the initial prompt overlay disappears.
4. The model's actual recognized result and score.
5. Home with All you can draw selected.
6. Nearby lobby profile and discovery.

The lobby image shows preparation before another player joins. It is not evidence
of a completed multi-device match. No participants or network results are fabricated.

`alt-text.json` provides English and German descriptions (at most 140 characters)
for each numbered image, suitable for the corresponding Play upload field on all
three profiles.

Play accepts at most eight screenshots for each device type. Choose one six-image
profile or combine portrait and landscape images within that limit.

## Reproduce

Build the isolated app and tests, then supply an unlocked emulator with working
Google Play services, such as a Google APIs or Google Play system image. A plain
AOSP image cannot show nearby discovery and will not complete the capture:

```bash
bash gradlew -PisolatedGameTest=true :KritzelGuess:assembleDebug :KritzelGuess:assembleDebugAndroidTest
python3 tools/capture_store_screenshots.py --adb /path/to/adb --serial emulator-5554
```

The runner checks both QA package IDs, installs them and resets only QA data.
Its opt-in instrumentation drives the real app UI and production drawing document.
It traces the original reference vectors where available, with the explicit QA
reconstruction for other bundled references, and waits for actual
ONNX recognition; targets, guesses, scores and game clocks are not substituted. The drawing capture
is accepted only while the real game remains in its drawing phase across image
acquisition; if recognition wins that race, the image is discarded and a new
round is tried.
The trace waits for the prompt to disappear, measures the visible canvas and control panels,
and centers the largest uniformly scaled drawing in the actual free area. The complete
brush keeps 24 dp of clearance from the edges and visible panels. `drawingPlacement`
in each capture record stores the canvas, controls, free area, viewport and ink bounds.
[Recognition comparisons for all 950 traces](../../datasets/drawing-placement/README.md)
verify the measured phone and tablet placements.
Reference tracing is synthetic input and does not establish human recognition
accuracy. Only PNG encoding is normalized to 24-bit RGB, without changing pixels.

SystemUI demo mode displays 12:00, a full battery and no notification icons. The
runner restores display, rotation and demo settings afterward. It refuses to
override a physical device's display. Evidence and instrumentation logs are saved
under `build/store-screenshots/<profile>/`. Recapturing chooses fresh random game
prompts, so exact pixels and scores will differ.

After recapturing all profiles, rebuild the tracked aggregate manifest from the
new per-profile records. Run this from the repository root before committing the
PNGs; it refreshes the date and verifies every image hash before writing:

```bash
PYTHONPATH=tools python3 - <<'PY'
from datetime import date
import hashlib
import json
from pathlib import Path
from capture_store_screenshots import IMAGES, PROFILES

root = Path("play-store/screenshots")
records = []
for profile in PROFILES:
    record = json.loads((Path("build/store-screenshots") / profile / "capture.json").read_text())
    assert record["profile"] == profile
    assert set(record["images"]) == {name + ".png" for name in IMAGES}
    for name, digest in record["images"].items():
        image = root / profile / name
        assert hashlib.sha256(image.read_bytes()).hexdigest() == digest, image
    records.append(record)
(root / "captures.json").write_text(json.dumps({"date": date.today().isoformat(), "captures": records}, indent=2) + "\n")
PY
```

Commit `captures.json` together with the images. Keep the recorded APK/source
provenance and recognition results from the actual capture; do not relabel an
older capture as a run on the current commit.

The reference artwork's authors and licenses are listed in
`KritzelGuess/src/main/assets/licenses/artwork/`. The app's About screen includes
these notices. App UI and the pretzel mark are covered by the repository's MIT
license. See the [third-party notices](../../THIRD_PARTY_NOTICES.md) for all credits.

## Drawing pace and future video captures

The separate PlayDeveloper workflow in `tools/media/` owns new artwork, shot
selection, review and exports. The historical captures above keep their original
provenance. For new recordings use the sibling checkout and run its
`python3 tools/media/make.py capture RUN --serial EMULATOR` command.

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
`artist` to the first seat and uses the first `playerCount` seats. The same
artist's saved symbol is checked in the Nearby picker. The capture fixture sets
`roundSeconds` directly (30 to 120 in steps of 15). `drawAtMs` is the earliest time in
the round to start drawing, always after the prompt disappears. The test
records the scene, actual playing order and difficulty in `capture.json`.

Authored takes fit the same measured canvas as reference traces. They interpolate
by timestamp and advance Compose rendering alongside the actual touch events.
After saving placement evidence the test rejects timed traces that deviate
by more than 3% of the longer drawing dimension in either direction. It also
rejects clipped ink, interrupted strokes and recognition during acquisition
of the drawing image. The recording includes actual guesses.
The separate result screenshot records the real score. PlayDeveloper checks
the trace digest before matching recordings to individual drawing approvals.
The distance-based playback below still applies to bundled references.

Live capture and acceptance journeys use `TouchReferencePlayer` through
`LocalReferenceTrace`. The helper injects real touchscreen down/move/up events,
paces movement by distance at 260 dp/s, emits frames about every 16 ms and pauses
180 ms between strokes. Strokes last 120–4000 ms. Source vector order is retained;
raster reconstructions have inferred paths, not a recorded human drawing order.

Inference stays active while ink is growing. The player stops when recognition,
timeout or a round change disables drawing, including in the middle of a stroke.
It does not finish the rest of the reference after recognition. The drawing
screenshot is taken during playback, after at least 650 ms, rather than after
injecting the complete picture. Result captures assert identical canvas and panel
bounds before and after recognition. Gameplay is immersive; system bars remain
available through an edge swipe and return when leaving the game.

`capture.json` includes `drawingCapture` (the visible stroke/frame at capture) and
`drawingPlacement.playback` (touch source, timing, delivered frames, completed and
interrupted strokes, and stop phase). The capture script rejects missing or
instant-drawing evidence. Future game recordings should record this same live
journey; speeding up document injection would change the recognition opportunity.
These paced reference traces are repeatable UI/inference checks, not measurements
of children's freehand accuracy. The historical 950-object placement comparison
uses complete snapshots and does not establish stroke-by-stroke recognition.
