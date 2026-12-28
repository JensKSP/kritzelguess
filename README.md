# KritzelGuess

[**Download the Android APK**](https://github.com/JensKSP/kritzelguess/releases/latest) ·
[**Try the drawing demo on Hugging Face**](https://huggingface.co/spaces/JensKSP/KritzelGuess) ·
[Player guide](docs/player-guide.md) ·
[Nearby play](docs/multiplayer.md) ·
[Build from source](#build-from-source) ·
[Roadmap](docs/roadmap.md)

![KritzelGuess — Draw. Let the AI guess. A sketch of a cat on Bavarian blue and white.](play-store/graphics/feature-1024x500.png)

Draw a pair of pointed ears. Add a nose. Will your phone guess **cat** before you
finish the whiskers? KritzelGuess is a drawing game for Android phones and tablets.
It comes with 950 prompts, Bavarian music and a sketch recognition model that runs
entirely on your device. You can play offline.

## Pick a game

| Players | Choose on Home | Goal |
| --- | --- | --- |
| 1 | Play → [Picture journey](docs/player-guide.md#picture-journey) | Fill six places, from the farm to the fairy-tale castle, with your own drawings. You choose how hard each drawing is. |
| 2–4 with separate devices | [Play together](docs/player-guide.md#play-together) | Race to draw the same object, then watch each other's replays. |
| 1 | Quick game → [Points challenge](docs/player-guide.md#points-challenge) | Draw three pictures. Faster guesses earn more points. |
| 2–4 sharing a device | Quick game → [Take turns](docs/player-guide.md#take-turns) | Pass the device around. Everyone plays the Points challenge. |
| 1 | Quick game → [All you can draw](docs/player-guide.md#all-you-can-draw) | Keep a streak going until you skip or run out of time. |

For a first game, install the APK ending in `-universal.apk` from the
[latest stable release](https://github.com/JensKSP/kritzelguess/releases/latest)
on **Android 12 or later**. Pick a nickname and a symbol, then tap **Play** to start the
journey at the farm. For a game for points, tap **Quick game** instead.

The game supports **11 languages** and can [read prompts aloud](docs/player-guide.md#language-and-speech).
Solo and shared-device games are for ages 4+. Nearby play is for ages 6+ with
people you know in the same place. Opening a nearby lobby makes your nickname
and symbol visible to other devices. [Connection and privacy details](docs/player-guide.md#play-together)

![The finished farm on a tablet: a cat on the barn, a pig in its sty, a chicken in the coop, and a pumpkin, a tractor and a horse in front, with 13 of 18 stars.](play-store/screenshots/tablet/01-journey-farm.png)

<p align="center">
  <img src="play-store/screenshots/phone/03-journey-map.png" width="30%" alt="The map of the picture journey. The farm is finished and the way to the village is open.">
  <img src="play-store/screenshots/phone/04-journey-choice.png" width="30%" alt="A card offers three drawings for the barn roof: a cat for one star, an owl for two and an eagle for three.">
  <img src="play-store/screenshots/phone/05-journey-recognized.png" width="30%" alt="The robot recognizes the drawing of a pig, which earns two stars.">
</p>

The screenshots show the English game running on Android emulators. The model
recognized reference drawings traced into the game.

[All phone screenshots](play-store/screenshots/phone/) ·
[Capture details](play-store/screenshots/README.md) ·
[Verify an APK](play-store/github-releases.md#verify-a-download) ·
[All releases and nightlies](https://github.com/JensKSP/kritzelguess/releases)

## How recognition works

The Kotlin app draws your strokes with Jetpack Compose. A
[background worker](KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ml/InferenceCoordinator.kt)
[prepares a 224 × 224 image](KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ml/SketchInk.kt)
and runs ViTamin-S with ONNX Runtime. The
[classifier](KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ml/ViTaminClassifier.kt)
compares the resulting 384-dimensional vector with the text vectors for all
950 objects. Difficulty changes which objects you draw. The model still considers
every answer. All languages share the same model and answer IDs.

How well does that work? The [current reference results](datasets/family-catalog/desktop-results.json)
put the right answer first for 641 of the 950 finished examples and in the top
five for all 950. Freehand sketches are harder. An
[earlier catalog study](datasets/catalog-950/top5/README.md#held-out-evaluation)
found a top-five match for 98 of 234 held-out phone drawings. Neither test
measures how often the game recognizes a sketch while someone is drawing it.

[Model files, evaluation and licenses](KritzelGuess/src/main/assets/ml/README.md) ·
[How the game schedules guesses](KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/game/RoundTransitions.kt)

## Build from source

[![Android build and device tests](https://github.com/JensKSP/kritzelguess/actions/workflows/nightly.yml/badge.svg?branch=main)](https://github.com/JensKSP/kritzelguess/actions/workflows/nightly.yml)
[![Pull request checks](https://github.com/JensKSP/kritzelguess/actions/workflows/pr.yml/badge.svg)](https://github.com/JensKSP/kritzelguess/actions/workflows/pr.yml)

Install **JDK 25**, **Android SDK Platform 37.1** and **Build Tools 37.0.0**.
Set `ANDROID_HOME` to your SDK directory or set `sdk.dir` in `local.properties`.
Open the project in Android Studio or run the Gradle wrapper from the repository
root (`gradlew.bat` on Windows).

```sh
bash gradlew :KritzelGuess:assembleDebug
adb install -r KritzelGuess/build/outputs/apk/debug/KritzelGuess-debug.apk
```

The second command needs Android SDK Platform-Tools and a connected device or
emulator. Debug and release builds use the same application ID,
`de.koehlerspeyer.games.kritzelguess`. If you already play the signed release,
use a separate emulator for development to keep your scores and settings.

[Development and tests](CONTRIBUTING.md) · [Report an issue](https://github.com/JensKSP/kritzelguess/issues) ·
[Security](SECURITY.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Google Play release kit](play-store/README.md)

## License and credits

Original source code © Jens Köhler, released under the [MIT license](LICENSE).
Libraries, models, artwork, datasets and fonts retain their
[respective licenses](THIRD_PARTY_NOTICES.md). Open **About** for credits and
the offline privacy policy. [Current privacy policy](https://koehler-speyer.de/fredsgames/kritzelguess/privacy/) ·
[Warranty and liability drafts](play-store/legal/release-review.md)

This game and its pages were created using OpenAI Codex and Anthropic Claude.
The same acknowledgement is available in the app's credits and on the web pages.
