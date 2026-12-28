# Contributing to KritzelGuess

KritzelGuess is an offline Android drawing game written in Kotlin and Jetpack Compose. To report a bug, include the game mode, difficulty, app version and Android version. Use a nickname in screenshots and remove notifications and personal information. For questions about the drawing model, see the [model contract](KritzelGuess/src/main/assets/ml/README.md).

## Where to start

- [App source](KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/) contains the Compose UI in `ui/`, stroke input in `drawing/`, game rules in `game/`, recognition in `ml/` and nearby connections in `multiplayer/`.
- [Local unit tests](KritzelGuess/src/test/) cover logic that runs without a device. [Android tests](KritzelGuess/src/androidTest/) exercise the installed app and its bundled model.
- [Player guide](docs/player-guide.md) describes the user-facing rules. Use the [game acceptance matrix](docs/game-acceptance-matrix.md) for whole-game tests across modes and player counts.

## Build and test

Install JDK 25, Android SDK Platform 37.1 and Android Build Tools 37.0.0. Set `ANDROID_HOME` to the SDK location or set `sdk.dir` in a local `local.properties`. From the project root run:

```sh
./gradlew checkSourceFileSize check :KritzelGuess:assembleDebug
```

For changes to drawing input, device behavior or inference, connect an Android 12+ device or emulator and run:

```sh
./gradlew -PisolatedGameTest=true :KritzelGuess:connectedDebugAndroidTest
```

The test app has a separate application ID. Keep player-facing text in resources for every supported language. Include the source, author and license with new artwork. Keep hand-maintained files under 500 lines and 64 KiB.

## Formatting and static analysis

Run `bash gradlew spotlessCheck` to check formatting or `bash gradlew spotlessApply` to apply ktfmt and the MIT headers to Kotlin sources, tests and Gradle Kotlin scripts. The Kotlin style uses four spaces and a 120-character line limit. Formatting checks also run during `check`, `assembleDebug` and `assembleRelease`.

Detekt enables all built-in rules and fails on findings and configuration warnings. Its type-resolved checks cover the app and tests. Debug and release builds check their respective main variants. Compose functions may use PascalCase. Local suppressions document lifecycle resources, inference-worker error handling and explicit ViewModel UI events. There is no Detekt baseline.

## Release builds

For signed APKs, nightly schedules and checksums, see [GitHub Android releases](play-store/github-releases.md). The [Google Play release kit](play-store/README.md) covers store materials, privacy information, testing and upload signing. With local signing configured, `bash tools/prepare_play_release.sh` builds and verifies the signed upload package. Keep local keystores and `keystore.properties` out of Git.

## Language and security checks

Run `python3 tools/check_translations.py` to check all supported Android locales, array lengths, model IDs and format arguments. It also rejects drawing names that mention Bavaria in any language. For spelling, run `python3 tools/check_spelling.py /path/to/LanguageTool-6.6/languagetool-commandline.jar`. This checks the app strings, all drawing names and both Play listings. Japanese and Chinese use LanguageTool’s common typo and word-confusion rules. LanguageTool 6.6 lacks Korean and Indonesian checkers. The spelling check skips Filipino because the Tagalog rules reject its English loanwords. Only reviewed names, vocabulary and contextual false positives belong in `config/spelling-allowlist.tsv`.

Both CI workflows explicitly run Detekt. CodeQL scans Java/Kotlin, Python and GitHub Actions. High and critical findings block pull requests and releases.

Pull requests and releases use the same stable CodeQL bundle linked to the pinned `github/codeql-action` version in [the shared workflow](.github/workflows/quality.yml). If a Kotlin upgrade needs a newer scanner, update the action to a version that includes it before merging the compiler upgrade.

## Pull requests

Open a focused pull request against `main`, explain what changed and list the tests you ran. For UI changes, include a screenshot if it helps reviewers. Gitleaks scans the commit history and the current source tree. GitHub Actions also checks formatting, source size, static analysis, unit tests and the debug build. Maintainers handle security reports [privately](SECURITY.md).

When an agent opens or takes over a PR, it must ask whether the user wants to merge it personally or have the agent merge it once the work is complete, the independent reviewer approves and all required checks pass. If the user chooses to merge personally or has not answered, the agent leaves the PR open and hands over the review evidence. For trusted authors, recording approval can trigger an automatic merge, so the agent leaves that step to the maintainer until explicitly authorized.

## Commit messages

Write PR titles and commit subjects in English using [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/). Use `type(scope): description` with an optional scope, for example `fix(game): keep guesses unique` or `feat: add a practice round`. Supported types are `feat`, `fix`, `perf`, `revert`, `docs`, `refactor`, `style`, `test`, `build`, `ci` and `chore`. For a breaking change, append `!` before the colon or explain the change in a `BREAKING CHANGE:` footer.

The **Commit messages** PR check validates the title and every new non-merge commit. Title edits run the check again. Squash merges use the PR title as the subject. Stable release notes group the merged commit messages by change type. [Release guide](play-store/github-releases.md)

## Approvals and merging

Every PR to `main` needs the Android, Gitleaks, language, CodeQL and commit checks plus `PR approval policy`. The policy requires a recorded independent AI approval of the current head commit. When Codex drives the PR, Claude reviews it. When Claude drives, Codex reviews. Other agents may ask a different AI to review.

### Recording a CLI review

GitHub cannot authenticate a local CLI session. The workflow trusts JensKSP to attest to the reviewer’s identity and decision. The maintainer or an authorized agent submits a **COMMENT** pull request review with the full reviewed commit ID. A normal conversation comment does not count. Use lowercase agent names such as `codex` and `claude`. The first line must follow the exact format below. Include review evidence on subsequent lines.

After verifying the independent approval and obtaining merge authorization, set `PR`, `REVIEWED_SHA`, `DRIVER`, `REVIEWER` and `REPORT` from the actual review. The report should name the model, summarize findings and test results, and disclose any limitations.

```bash
repo=JensKSP/kritzelguess
test -n "$REPORT" && test "$REVIEWED_SHA" = "$(gh pr view "$PR" --repo "$repo" --json headRefOid --jq .headRefOid)" &&
  gh api "repos/$repo/pulls/$PR/reviews" -f event=COMMENT -f commit_id="$REVIEWED_SHA" \
    -f body="AI-Review APPROVED $REVIEWED_SHA driver=$DRIVER reviewer=$REVIEWER

$REPORT"
```

The latest matching CLI record on that commit controls the decision. To withdraw an approval, submit a new review using `CHANGES_REQUESTED` in the first line and explain why. A push invalidates the previous approval. Address feedback and resolve review threads before merging.

External contributors also need JensKSP’s separate native **APPROVED** review on the same commit before manual merge. GitHub auto-merges eligible, up-to-date PRs authored by JensKSP, Dependabot or GitHub Actions when all requirements pass. Bot PRs must originate in this repository. Drafts remain drafts. Third-party bots follow the contributor path.

The approval workflow reads review metadata using the trusted base repository and never runs code from PR branches. It revisits open PRs after review events and CI runs, and periodically reconciles missed events. GitHub verifies branch protection at merge time. When PRs share a head commit, their combined approval requirements apply to the shared status.
