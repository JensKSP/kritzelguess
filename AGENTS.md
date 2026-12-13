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

- The agent who opens or takes over a PR must drive it until it is **ready to merge**.
- After every push, monitor GitHub Actions on the new head commit. Read failed job logs, fix the cause, run the relevant local checks, push and repeat.
- Astra reviews and approves every PR. Astra is a GPT-Astra model in the Codex CLI. Fetch `main` from the PR's base repository (`JensKSP/kritzelguess`), not from another remote such as a mirror. On a clean checkout of the PR head, run `codex review --base <remote>/main` with that freshly fetched ref and confirm that the `model:` line in its output header names a GPT-Astra model (currently `gpt-6.3-astra`). Fix each valid P0, P1 or P2 finding or explain a disagreement with evidence in the PR, push, and repeat until a round reports no P0, P1 or P2 findings. Fix P3 findings only when that is quick and safe; otherwise list them as open points in the PR. After three rounds, report the remaining findings to the maintainer instead of starting a fourth. Before posting the result, verify that the PR head on GitHub is still the reviewed SHA. The PR comment names that SHA and the model, and lists each round's findings with their fixing commits or as open points.
- As soon as the changes are complete and the applicable local checks pass, the agent marks the PR **Ready for review** on GitHub (`gh pr ready <number>`) and confirms there that it is no longer a draft. A PR that is ready for review must never stay in draft, not even while Astra reviews it or CI runs, unless the user explicitly asks to keep it in draft. Don't request a CodeRabbit review: the approval workflow auto-merges a trusted author's PR once it is out of draft and CodeRabbit has approved it. CodeRabbit currently reviews this repository only on request, because it has fewer than 10 stars. If CodeRabbit starts reviewing or approving PRs on its own, tell the maintainer at once, because an approval could then merge a PR before Astra has finished.
- Address feedback from human reviewers the same way and resolve each thread once addressed. Don't wait for CodeRabbit, and don't turn on its Auto-fix. If CodeRabbit still comments, treat its comments as ordinary reviewer feedback.
- After every update, verify readiness on GitHub against the current head SHA. The PR must be out of draft, free of merge conflicts and up to date with `main`: GitHub must not report its merge state as `BEHIND`. If `main` moved ahead, update the branch and repeat CI and Astra's review on the new head. Every CI check must pass. The one exception is the `PR approval policy` gate when its description reads exactly `Waiting for CodeRabbit`. If it names anyone else, such as JensKSP, the PR is not ready: report that missing approval. All review threads must be resolved. An Astra comment must report no P0, P1 or P2 findings on that commit. External contributions also need JensKSP’s approval on the same commit.
- Merging is the maintainer’s decision. Don't merge on your own or turn on auto-merge. Report the ready head SHA to the maintainer, and verify the merge result once the PR is merged. When only a maintainer decision or an external service can unblock the PR, report exactly what is pending and leave the protections in place.
