<p align="center"><img src="play-store/graphics/icon-512.png" width="128" height="128" alt="KritzelGuess game icon"></p>

# KritzelGuess

Draw with your finger and see whether KritzelGuess can name your sketch before time runs out. This offline Android game brings Bavarian music and humor to 950 drawing prompts. The model runs on your phone or tablet. If its first guess misses, keep drawing.

<img src="docs/images/drawing-round.png" width="300" alt="A quad bike drawn in round three. With 22.6 seconds left, the latest guess is Crab.">

## Points challenge

Play solo or pass one device between up to four players. Confirm your nicknames, then take turns drawing three prompts each. The clock starts when the next player taps **Start**. Faster correct guesses earn more points. Skipping a prompt or running out of time scores zero for that round.

<img src="docs/images/round-result.png" width="300" alt="The game recognizes the quad bike in 8.1 seconds and awards 1,463 points.">

With increasing difficulty, each round draws from a different set of prompts.

| Difficulty | Prompts | Default time | Starting points |
| --- | ---: | ---: | ---: |
| Easy | 150 | 60 seconds | 1,000 |
| Medium | 300 | 45 seconds | 1,500 |
| Difficult | 500 | 30 seconds | 2,000 |

If you change the timer, starting points are multiplied by `min(1, default time / selected time)`. A correct guess earns the fraction of those points corresponding to the time remaining, rounded to the nearest integer. Pauses stop the clock. Each player's three-round total competes for one local top ten across all difficulties. Qualifying scores and nicknames are saved on the device. Scores saved under the earlier rules appear under **Previous scores**.

## All you can draw

Choose one difficulty and see how long you can keep a solo streak going. Each correct guess earns one point and starts the next drawing. The streak ends when you skip or the timer runs out. Each difficulty has its own local top ten. **How to Play** on the home screen opens the instructions for the selected mode.

<img src="docs/images/game-mode.png" width="300" alt="All you can draw selected on the home screen, with Easy, Medium and Difficult options.">

## Play together nearby

Open **Play together** to create a lobby and discover nearby lobbies. Up to four Android devices can join after comparing and confirming their connection codes. Google Play services and nearby-device permissions are required. The game uses Bluetooth or Wi-Fi and needs no internet connection or online account.

The host chooses Points challenge or Survival, the difficulty and timing. Everyone draws the same object simultaneously and runs recognition on their own device. A round ends when everyone has been recognized or time expires. Players then see drawing replays; if nobody succeeds, the example appears instead. Points challenge has three rounds by default. In Survival, unsuccessful players become spectators. Eliminating the host ends the game with shared results.

A missing active player pauses the game for up to 20 seconds. Play resumes automatically when they reconnect or their reservation expires. A missing spectator does not pause the other players. The host stays fixed: losing its connection permanently ends a guest’s match, and a host with no connected players loses too. Nearby players receive nicknames, results and drawing replays; the privacy policy also explains Google Nearby diagnostics.

## How recognition works

ViTamin-S compares the sketch with all 950 possible answers, on every difficulty. Draw the object without writing its name. The first guess can appear after three, four or five seconds on Easy, Medium or Difficult. Each visible guess starts a new three-second interval. A new stroke updates the ranking. If the drawing stays the same, the game tries the next answer it has not already guessed. If a guess is due before an answer is ready, it appears as soon as one is available.

The app includes one complete example drawing per prompt and reveals it when time runs out. On the 950 selected references, the correct answer always appeared among the first five guesses. On a separate set of 234 phone drawings, it appeared among the first five in 98 cases. [Recognition results](datasets/catalog-950/top5/README.md) · [Model inputs, weights and licenses](KritzelGuess/src/main/assets/ml/README.md)

Menus, instructions, prompts, guesses and privacy information are available in English, German, Spanish, French, Japanese, Simplified Chinese, Korean, Filipino and Swedish. The app starts in the device language. Change it in **Options** or, on Android 13 and later, in Android's per-app language settings. All languages share the same model IDs and text vectors.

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

The original source code is copyright Jens Köhler and is available under the MIT license. Libraries, models, artwork, datasets and fonts retain their respective licenses. The app includes their credits under **About**. [MIT license](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)

The quad bike shown in the screenshots was drawn in the game from an original MIT-licensed KritzelGuess reference.
