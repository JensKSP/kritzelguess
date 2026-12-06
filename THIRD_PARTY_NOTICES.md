# Third-party notices

KritzelGuess's own source code is Copyright (c) 2026 Jens Köhler
<jens+kritzelguess@koehler-speyer.de> and licensed under [MIT](LICENSE).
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
`assets/licenses/dependencies/` and displayed in About. In particular, LiteRT's
`THIRD_PARTY_NOTICE.txt` preserves its native components' individual terms and
attributions. These generated outputs must not be edited or committed.

Most AndroidX, Kotlin, coroutines, and LiteRT artifacts use Apache-2.0.
Google Play services and Play delivery dependencies have separate SDK terms.
Copies of those terms, retrieved from their official sources on 2026-11-30,
are included under `assets/licenses/`; the original AAR notices are preserved too.
Sources: [Android SDK terms](https://developer.android.com/studio/terms.html),
[Play Core terms](https://developer.android.com/guide/playcore#play-core-sdk-terms-of-service),
[Google APIs terms](https://developers.google.com/terms).

After dependency updates, run `bash gradlew check :KritzelGuess:assembleDebug`
and the AboutScreen instrumentation tests. Review the generated inventory for
new terms and missing text; license metadata alone does not grant additional rights.

## Models and training data

| Asset | Origin and attribution | Terms |
| --- | --- | --- |
| `ml/kritzelguess.tflite` | [PikkaPikkachu/quick-draw-app](https://github.com/PikkaPikkachu/quick-draw-app), commit `5b0a03931d332b1e4a9a9fd44e4ca86ff3919917` | Apache-2.0 |
| `ml/quickdraw-raster-345.tflite` | [Zarqan Khan / zarqankhn](https://huggingface.co/zarqankhn/quickdraw-345-tflite) | Apache-2.0 |
| `ml/sketchformer-345.tflite` | [Sketchformer](https://github.com/leosampaio/sketchformer), Leo Sampaio Ferraz Ribeiro, Tu Bui, John Collomosse, and Moacir Ponti | MIT |
| Quick, Draw! training data and instrumentation samples | [Google, Inc.](https://github.com/googlecreativelab/quickdraw-dataset) | CC BY 4.0 |

The original model notices are retained under `assets/ml/licenses/` and each is
available in About. The Easy model's Apache license and Sketchformer's MIT
notice were compared byte-for-byte with upstream on 2026-11-30.
The Medium model's current model card declares Apache-2.0; its published weight
SHA-256 matches the bundled model documented in `assets/ml/README.md`.

The raster model weights are unchanged. KritzelGuess supplies drawing
preprocessing and restricts Medium predictions to a selected 200-class catalogue.
The Sketchformer asset is a classifier-only LiteRT conversion of the upstream
continuous `ckpt-12` checkpoint. These adaptations are described in About and
the [model documentation](KritzelGuess/src/main/assets/ml/README.md).

The dataset attribution and full CC BY 4.0 text are packaged under
`assets/licenses/`. The attribution comes from Google's dataset LICENSE;
the legal text comes from the [SPDX license list](https://github.com/spdx/license-list-data/blob/main/text/CC-BY-4.0.txt).
The test fixtures are selected/processed Quick, Draw! samples, not MIT-licensed code.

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

## Fonts and build tooling

Quicksand is Copyright 2011 The Quicksand Project Authors; Noto Sans is credited
to Google in the supplied notices. Both use SIL Open Font License 1.1. Their full
existing notices remain in `assets/fonts/` and are displayed in About.

Gradle's generated wrapper retains its original Apache-2.0 header. The app's
MIT source headers apply to hand-maintained Kotlin, Gradle scripts, Android XML,
and project configuration, not to third-party license texts, datasets, or binaries.
