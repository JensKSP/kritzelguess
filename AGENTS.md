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

- The agent who opens or takes over a PR must drive it until it is **ready to merge**. As soon as the changes are complete and the applicable local checks pass, mark the draft **Ready for review** (`gh pr ready <number>`) unless the user explicitly asks to keep it in draft.
- After every push, monitor GitHub Actions on the new head commit. Read failed job logs, fix the cause, run the relevant local checks, push and repeat.
- Astra reviews and approves every PR. Astra is the GPT-Astra model of the Codex CLI; run `codex review --base <remote>/main` locally on the current head. Fix each valid finding or explain a disagreement with evidence in the PR, push, and run Astra again until it reports no findings. Then post the result as a PR comment that names the reviewed head SHA and lists each round's findings with their fixing commits.
- Address feedback from human reviewers the same way and resolve each thread once addressed. Don't wait for CodeRabbit, and don't turn on its Auto-fix. If CodeRabbit still comments, treat its comments as ordinary reviewer feedback.
- After every update, verify readiness on GitHub against the current head SHA. The PR must be out of draft and free of merge conflicts. Every CI check must pass, except the `PR approval policy` gate, which waits for CodeRabbit. All review threads must be resolved. An Astra comment must report no findings on that commit. External contributions also need JensKSP’s approval on the same commit.
- Merging is the maintainer’s decision. Don't rely on auto-merge: report the ready head SHA to the maintainer, and after they merge, verify the merge result. When only a maintainer decision or an external service can unblock the PR, report exactly what is pending and leave the protections in place.
