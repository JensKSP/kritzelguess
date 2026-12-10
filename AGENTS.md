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
- For representative drawing tests and screenshots, wait for the prompt to disappear, measure the unobstructed canvas and keep the entire brush away from edges and UI panels. Center the drawing in the actual free area and scale it as large as possible while leaving 24 dp of clearance around the full brush. Measure visible overlays rather than reserving unused space for possible future UI. Use `LocalReferenceTrace.draw` and its shared `DrawingTraceArea` placement; apply the same spacing to manual touch or ADB drawing. Explicit edge and overlay hit-testing may exercise those boundaries.
- Keep local signing data, including `keystore.properties` and private keystores, out of Git. Use `keystore.properties.example` as a template.

## Pull request ownership

- The agent who opens or takes over a PR follows it through CI and review. After every push, monitor GitHub Actions on the new head commit. Read failed job logs, fix the cause, run the relevant local checks, push and repeat.
- Read each CodeRabbit finding. Fix valid issues or explain a disagreement with evidence in the PR. Resolve each thread once addressed. If CodeRabbit skips the review, request one with `@coderabbitai full review`. If it gives a retry time, wait until then and retry.
- The review work is complete when every required check passes and `coderabbitai[bot]` has submitted an **APPROVED** review on the current head commit. Verify the review state and commit SHA on GitHub after every update.
- Follow eligible auto-merges through completion and verify the merge result. External contributions also need JensKSP’s approval on the same commit. When only a maintainer decision or an external service can unblock the PR, report exactly what is pending and leave the protections in place.
