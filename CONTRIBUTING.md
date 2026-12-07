# Contributing to KritzelGuess

KritzelGuess is an offline Android drawing game written in Kotlin and Jetpack Compose. To report a bug, include the game mode, difficulty, app version and Android version. Use a nickname in screenshots and remove notifications and personal information. For questions about the drawing model, see the [model contract](KritzelGuess/src/main/assets/ml/README.md).

## Build and test

Install JDK 25, Android SDK Platform 37 and Android Build Tools 37.0.0. Set `ANDROID_HOME` to the SDK location or set `sdk.dir` in a local `local.properties`. From the project root run:

```sh
./gradlew checkSourceFileSize check :KritzelGuess:assembleDebug
```

For changes to drawing input, device behavior or inference, connect an Android 12+ device or emulator and run:

```sh
./gradlew -PisolatedGameTest=true :KritzelGuess:connectedDebugAndroidTest
```

The test app has a separate application ID. Keep player-facing text in resources for the six supported languages. Include the source, author and license with new artwork. Keep hand-maintained files under 500 lines and 64 KiB.

## Pull requests

Open a focused pull request against `main`, explain what changed and list the tests you ran. For UI changes, include a screenshot if it helps reviewers. Gitleaks scans the commit history and the current source tree. GitHub Actions also checks formatting, source size, static analysis, unit tests and the debug build. CodeRabbit is configured to review pull requests, including drafts. Maintainers handle security reports [privately](SECURITY.md).
