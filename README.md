<p align="center"><img src="play-store/graphics/icon-512.png" width="128" height="128" alt="KritzelGuess game icon"></p>

# KritzelGuess

[![Android build and device tests](https://github.com/JensKSP/kritzelguess/actions/workflows/nightly.yml/badge.svg?branch=main)](https://github.com/JensKSP/kritzelguess/actions/workflows/nightly.yml)
[![Pull request checks](https://github.com/JensKSP/kritzelguess/actions/workflows/pr.yml/badge.svg)](https://github.com/JensKSP/kritzelguess/actions/workflows/pr.yml)

[**Download APKs from GitHub Releases**](https://github.com/JensKSP/kritzelguess/releases) · [Roadmap](docs/roadmap.md)

Draw with your finger and see whether KritzelGuess can name your sketch before time runs out. Designed for ages 4 and up, this offline Android game brings Bavarian music and humor to 950 drawing prompts. The model runs on your phone or tablet. If its first guess misses, keep drawing.

<img src="docs/images/drawing-round.png" width="300" alt="A live Points challenge round with the drawing, remaining time and ViTamin-S guess panel.">

## Points challenge

On the first start, pick a nickname and a symbol. That profile is Player 1 in every game. Tap it on Home to see Player 1's badges, statistics and drawings, or to change the name and symbol. Play solo or pass one device between up to four players: add up to three guests and confirm their nicknames, then take turns drawing three prompts each. The clock starts when the next player taps **Start**. Faster correct guesses earn more points. Skipping a prompt or running out of time scores zero for that round.

<img src="docs/images/round-result.png" width="300" alt="The recognized drawing stays visible with the result and points in the existing controls area.">

The tablet layout gives the drawing and controls their own space in landscape:

<img src="docs/images/tablet-landscape.png" width="800" alt="A recognized drawing and its result in separate areas on a tablet-sized landscape display.">

With increasing difficulty, each round draws from a different set of prompts.

| Difficulty | Prompts | Default time | Starting points |
| --- | ---: | ---: | ---: |
| Easy | 150 | 60 seconds | 1,000 |
| Medium | 300 | 45 seconds | 1,500 |
| Difficult | 500 | 30 seconds | 2,000 |

If you change the timer, starting points are multiplied by `min(1, default time / selected time)`. A correct guess earns the fraction of those points corresponding to the time remaining, rounded to the nearest integer. Pauses stop the clock, including while the exit confirmation is open. An interrupted local game resumes with its drawing, remaining time and scores after Android restarts the app. Ending the game deletes its saved checkpoint. Each player's three-round total competes for one local top ten across all difficulties. Qualifying scores and nicknames are saved on the device. Scores saved under the earlier rules appear under **Previous scores**.

## All you can draw

Choose one difficulty and see how long you can keep a solo streak going. Each correct guess earns one point and starts the next drawing. The streak ends when you skip or the timer runs out. Each difficulty has its own local top ten. **How to Play** on the home screen opens the instructions for the selected mode.

<img src="docs/images/game-mode.png" width="300" alt="All you can draw selected on the home screen, with Easy, Medium and Difficult options.">

## Play together nearby

Two to four people can compete on separate Android phones or tablets nearby.
Everyone draws the same object at the same time, and each device recognizes its
own drawing with the bundled offline model.

1. Enable Bluetooth and Wi-Fi, then open **Play together** on each device. Use the
   same current app version; Google Play services must be available on every device.
2. One person hosts a lobby. The others select it under **Nearby lobbies** and tap
   **Join**. The host checks the guest’s nickname and taps **Let in**.
3. The host chooses the format, difficulty and round settings. Guests tap
   **I’m ready**, then the host starts the match.

In **Points challenge**, faster recognition earns more points; the highest total
wins after the selected rounds. In **All you can draw**, players whose drawings
are not recognized are eliminated and can watch the remaining rounds. The match
ends when one player remains, nobody survives a round or the host is eliminated.
Round results include drawing time-lapses so you can watch each other's sketches.

Keep the host’s app open and all devices nearby. A detected connection loss pauses
active play for a 20-second reconnection grace. A completely silent link can take
about 12 seconds to be detected before that grace starts. Missing spectators do
not pause active players. The host remains fixed throughout the match.
Nearby play is for families, friends and schoolmates in the same place, ages 6+.
Google Play Age Signals blocks only a confirmed age range entirely below six;
optional missing ages remain allowed unless an earlier Google restriction remains.
If Google requires verification or approval, an
explanation screen gives the reason and next steps before the lobby opens.
[Google Play signals and access](play-store/age-check.md)
Play only with people you know who are physically present. Pictures must be
suitable for children; inappropriate or upsetting content is prohibited.

Opening Play together advertises your nickname and symbol to nearby devices before
anyone joins. Nicknames, match results and drawing replays are shared with confirmed lobby
members. Recognition stays on each device.

The app chooses the connection automatically. You do not need internet, a router,
the same Wi-Fi network or manual Bluetooth pairing. Allow nearby-device access
when asked; Android 12 and 12L also need location access for discovery.
[Connection requirements and troubleshooting](docs/multiplayer.md) are also
available offline inside the app under **Connection & help**.

<img src="docs/images/nearby-lobby.png" width="300" alt="Play together profile, nearby discovery and connection help before another player joins.">

## How recognition works

ViTamin-S compares the sketch with all 950 possible answers, on every difficulty. Draw the object without writing its name. The first guess can appear after three, four or five seconds on Easy, Medium or Difficult. Each visible guess starts a new three-second interval. A new stroke updates the ranking. If the drawing stays the same, the game tries the next answer it has not already guessed. If a guess is due before an answer is ready, it appears as soon as one is available.

The app includes one complete example drawing per prompt and reveals it when time runs out. On the 950 selected references, the correct answer always appeared among the first five guesses. On a separate set of 234 phone drawings, it appeared among the first five in 98 cases. [Recognition results](datasets/catalog-950/top5/README.md) · [Model inputs, weights and licenses](KritzelGuess/src/main/assets/ml/README.md)

Menus, instructions, prompts, guesses and privacy information are available in English, German, Spanish, French, Japanese, Simplified Chinese, Korean, Filipino, Swedish, Brazilian Portuguese and Indonesian. The app starts in the device language. Change it in **Options** or, on Android 13 and later, in Android's per-app language settings. All languages share the same model IDs and text vectors.

As each round starts, the game reads the prompt aloud twice, slowly, in the app language, so children who cannot read yet can draw on their own. Tap the speaker next to the prompt to hear it again. The device's speech engine reads it with a voice installed on the device, never one that needs the internet. To turn reading off, tap the speaker next to the language in **Options**. If the language has no such voice, **Options** offers the engine's voice downloads.

**About → Privacy policy** shows the dated website text included with the app, even offline. The online button opens the current [KritzelGuess privacy policy](https://koehler-speyer.de/fredsgames/kritzelguess/privacy/).

## Download and build

Download signed APKs for Android 12 or later from GitHub Releases. Stable releases use version tags such as `v1.2.3` and include a changelog. Nightly prereleases are scheduled for 02:17 UTC. Their filenames include the build number and UTC timestamp. The release guide explains how to verify the APK's checksum and signing certificate. [Releases](https://github.com/JensKSP/kritzelguess/releases) · [Release guide](play-store/github-releases.md)

To build locally, open the repository in Android Studio or use JDK 25, Android SDK Platform 37.1 and the Gradle wrapper. On Windows, use `gradlew.bat`.

```sh
bash gradlew :KritzelGuess:assembleDebug
adb install -r KritzelGuess/build/outputs/apk/debug/KritzelGuess-debug.apk
```

The application ID is `de.koehlerspeyer.games.kritzelguess`. Android keeps scores and settings from development builds with the earlier application ID in their original installation.

## Development

Game logic, drawing input, recognition and the Compose UI live under `KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/`. Local unit tests are in `KritzelGuess/src/test/` and device tests in `KritzelGuess/src/androidTest/`.

```sh
bash gradlew spotlessCheck
bash gradlew checkSourceFileSize check
bash gradlew -PisolatedGameTest=true :KritzelGuess:connectedDebugAndroidTest
```

The last command needs a connected device or emulator. Spotless uses ktfmt's Kotlin style with four-space indentation and a 120-character line limit. Run `bash gradlew spotlessApply` to format sources, tests and Gradle Kotlin scripts and apply the MIT headers. Formatting checks also run during `check`, `assembleDebug` and `assembleRelease`.

Detekt enables all built-in rules and fails on findings and configuration warnings. Its type-resolved checks cover the app and tests. Debug and release builds check their respective main variants. Compose functions may use PascalCase. Local suppressions document lifecycle resources, inference-worker error handling and explicit ViewModel UI events. There is no Detekt baseline.

Pull requests and nightlies run Android checks, Gitleaks, CodeQL, translation completeness and spelling checks. The Play release kit covers store materials, privacy information, testing and upload signing. With local signing configured, `bash tools/prepare_play_release.sh` builds and verifies the signed upload package. [Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Security](SECURITY.md) · [Report an issue](https://github.com/JensKSP/kritzelguess/issues) · [Google Play release kit](play-store/README.md)

## License and credits

The original source code is copyright Jens Köhler and is available under the MIT license. Libraries, models, artwork, datasets and fonts retain their respective licenses. The app includes their credits under **About**. [MIT license](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md) · [Warranty/liability review drafts](play-store/legal/release-review.md)

The screenshots show the English app on phone and tablet emulator profiles.
Reference drawings are traced into the real game and recognized locally.
[Capture details and artwork credits](play-store/screenshots/README.md)

## Creation tools

This game and its pages were created using OpenAI Codex and Anthropic Claude.
The same acknowledgement is available in the app's credits and on the web pages.
