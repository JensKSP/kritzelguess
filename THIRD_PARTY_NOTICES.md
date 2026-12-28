# Third-party notices

KritzelGuess's own source code is Copyright (c) 2026 Jens Köhler
<kritzelguess@koehler-speyer.de> and licensed under [MIT](LICENSE).
The MIT license does not replace the terms of third-party libraries, models,
datasets, fonts, or generated Gradle wrapper code.

## Runtime libraries

AboutLibraries generates a separate dependency inventory for each Android build
variant, including transitive dependencies, versions, authors, license names,
source links, and available license texts. The APK includes this inventory in
`res/raw/aboutlibraries.json`, and About displays it offline.

`generateDebugDependencyNotices` and `generateReleaseDependencyNotices` also
extract original LICENSE, NOTICE, COPYING, and COPYRIGHT files from resolved
AARs/JARs, including nested JARs. They are packaged under
`assets/licenses/dependencies/` and displayed in About. ONNX Runtime for Android is distributed by Microsoft under MIT. AndroidX, Kotlin and coroutines carry their own notices.

After dependency updates, run `bash gradlew check :KritzelGuess:assembleDebug`
and the AboutScreen instrumentation tests. Review the generated inventory for
new terms and missing text; license metadata alone does not grant additional rights.

## Model and drawings

The bundled ViTamin-S vision encoder and the matching text encoder used to prepare the 950 label vectors are by Jieneng Chen, Qihang Yu, Xiaohui Shen, Alan Yuille and Liang-Chieh Chen. The checkpoint declares MIT. The Android package includes the [model notice](KritzelGuess/src/main/assets/ml/ViTamin-LICENSE.txt). [Model card](https://huggingface.co/jienengchen/ViTamin-S/blob/a33161305bb0c4154173fdb306de6a224440f616/README.md)

Each of the 950 reference drawings has a source, author and license in the [artwork credits](KritzelGuess/src/main/assets/licenses/artwork/credits.txt). The app includes the applicable license texts and attribution notices in the same folder and exposes them offline in About. Illustrations are rendered in black on white. Each derivative retains the individual artwork license. The separate development and evaluation datasets retain the terms recorded with the [word test](datasets/catalog-950/top5/README.md).

## Music

The four instrumental tracks were generated locally with ACE-Step 1.5 XL SFT
and selected on 2026-12-06 for the drawing, Bavaria and humor theme:

| App resource | Selected recording |
| --- | --- |
| `menu_music.ogg` | Fröhlicher Kritzelwalzer, revision 2; 26.71-second loop |
| `gameplay_music.ogg` | Noch fünf Striche!; 25.71-second loop |
| `round_success.mp3` | Die große bayerische Fanfare, revision 2 |
| `round_failure.mp3` | Oh weh, die Brezn!, original approved version |

Original renders, prompts and seeds are retained in `music-previews/2026-12-06/`.
Loop masters and edit metadata are in its `revision-2/` folder. The loops use
musically aligned excerpts with a 100 ms wrap crossfade; OGG exports preserve
their exact duration. Two-pass MP3 previews are for listening, not app playback.
The result cues use the approved MP3 files unchanged. All music is bundled and
played locally; ACE-Step is used only to create the audio assets.

`countdown_tick.ogg`, the soft tick in a round's last five seconds, contains no
recorded or third-party material. It was synthesized on 2026-12-12 by
[`tools/synthesize_countdown_tick.py`](tools/synthesize_countdown_tick.py) from
three decaying sine partials and a filtered noise click, and is covered by the
project's MIT license like the code. The script's docstring gives the exact
encoding command. The app raises the last three ticks by a minor third by
resampling the same sound.

The two badge ceremony cues were generated locally with ACE-Step 1.5 and
selected on 2026-12-13. Both come from one render, take `g_descending_1` (seed
261213041, F major, 120 BPM):

| App resource | Excerpt |
| --- | --- |
| `badge_ceremony.mp3` | The whole take, trimmed after its final note at 11.75 s |
| `badge_hit.mp3` | The answering phrase, cut at 9.0 s with a 5 ms fade-in |

Both have a 0.6-second fade-out and went through two-pass linear loudnorm aimed
at −13 LUFS with a −2 dBTP ceiling; both measure about −13 LUFS integrated.
They are MP3, 48 kHz, stereo, 192 kbps, like the result cues, and are used
unchanged. Captions, seeds, render settings and the cue points that the
ceremony's animation follows are in `music-previews/2026-12-13/badge-ceremony-melody/`.
The WAV renders, masters and the other candidates are not part of the
repository.

The six loops of the picture journey were generated locally with ACE-Step 1.5
XL SFT on 2026-12-19 (farm) and 2026-12-26 (the other places):

| App resource | Seed | Music | Loop |
| --- | --- | --- | --- |
| `journey_farm.ogg` | 261219012 | G major, 112 BPM, 4/4 | 16 bars, 34.28 s |
| `journey_village.ogg` | 261226101 | C major, 116 BPM, 4/4 | 12 bars, 24.82 s |
| `journey_clothes.ogg` | 261226201 | F major, 138 BPM, 3/4 | 24 bars, 30.96 s |
| `journey_forest.ogg` | 261226301 | D major, 100 BPM, 4/4 | 16 bars, 38.41 s |
| `journey_lake.ogg` | 261226401 | A major, 104 BPM, 4/4 | 16 bars, 36.92 s |
| `journey_castle.ogg` | 261226512 | B flat major, 132 BPM, 3/4 | 24 bars, 32.73 s |

Each loop is a whole number of bars with a 100 ms wrap crossfade and a linear
gain to about −17 LUFS, like the menu music. Captions, seeds and render settings
are in `music-previews/2026-12-26/journey/`. The WAV renders are not part of the
repository.

## Fonts and build tooling

Quicksand is Copyright 2011 The Quicksand Project Authors; Noto Sans is credited
to Google in the supplied notices. Both use SIL Open Font License 1.1. Their full
existing notices remain in `assets/fonts/` and are displayed in About.

Gradle's generated wrapper retains its original Apache-2.0 header. The app's
MIT source headers apply to hand-maintained Kotlin, Gradle scripts, Android XML,
and project configuration, not to third-party license texts, datasets, or binaries.
