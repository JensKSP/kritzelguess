# Instructions for coding agents

## Project

- KritzelGuess is an Android app built with Kotlin, Jetpack Compose and ONNX Runtime. Its Gradle module is `:KritzelGuess`. Its application ID and namespace are `de.koehlerspeyer.games.kritzelguess`.
- Keep game logic, rendering, drawing input and model inference in their existing packages. Put player-facing text in Android string resources. Write code, comments and project documentation in English. Use the English app interface for repository screenshots.
- When changing the model, check the image encoder's input, preprocessing and output together with the text matrix. Each matrix row maps to the ID at the same position in `ids.txt`. Both game modes run the bundled ViTamin-S image encoder locally. [Model contract and provenance](KritzelGuess/src/main/assets/ml/README.md)

## File size

Keep hand-maintained source, configuration and documentation files within 500 lines and 64 KiB. Check the size before major edits. Split growing files by responsibility and keep new declarations close to their callers. The Gradle task `checkSourceFileSize` enforces these limits. Generated output, binaries, model files and datasets are exempt.

## Verification

- After editing source, configuration or documentation, run `bash gradlew checkSourceFileSize`. On Windows use `gradlew.bat checkSourceFileSize`.
- For behavior changes, run the affected tests and `bash gradlew check`. For changes to device behavior, touch input or real inference, run the relevant instrumentation tests with `:KritzelGuess:connectedDebugAndroidTest` on a device or emulator.
- Keep local signing data, including `keystore.properties` and private keystores, out of Git. Use `keystore.properties.example` as a template.
