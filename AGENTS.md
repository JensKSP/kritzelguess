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

## Pull request ownership

- The agent who opens or takes over a pull request owns it through review and verification. After each push, monitor GitHub Actions and CodeRabbit on the new head commit. Read failed job logs, fix the cause, run the relevant local checks, push and repeat. Retry an infrastructure failure after identifying it.
- Read every actionable review thread. Fix valid findings, or explain a disagreement with evidence in the PR. Resolve a thread when the concern is addressed. Request a fresh review when needed. If CodeRabbit skips an automatic review, use its documented on-demand review command.
- Before calling a PR ready, verify every required check and an actual **APPROVED** review from `coderabbitai[bot]` on the current head SHA. A comment, skipped review or green status alone does not count. A subsequent push requires verification again.
- Monitor eligible auto-merges through completion and check the merge result. Contributions from other authors also require JensKSP's approval on the current revision. Leave a PR pending and report the specific blocker if an independent reviewer, maintainer decision or external service prevents completion. Preserve branch protection and review requirements.
