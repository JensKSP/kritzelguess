# Contributing to KritzelGuess

KritzelGuess is an offline Android drawing game written in Kotlin and Jetpack Compose. To report a bug, include the game mode, difficulty, app version and Android version. Use a nickname in screenshots and remove notifications and personal information. For questions about the drawing model, see the [model contract](KritzelGuess/src/main/assets/ml/README.md).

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

## Language and security checks

Run `python3 tools/check_translations.py` to check all supported Android locales, array lengths, model IDs and format arguments. For spelling, run `python3 tools/check_spelling.py /path/to/LanguageTool-6.6/languagetool-commandline.jar`. This checks the app strings, all drawing names and both Play listings. Japanese and Chinese use LanguageTool’s common typo and word-confusion rules. LanguageTool 6.6 lacks Korean and Indonesian checkers. The spelling check skips Filipino because the Tagalog rules reject its English loanwords. Only reviewed names, vocabulary and contextual false positives belong in `config/spelling-allowlist.tsv`.

Both CI workflows explicitly run Detekt. CodeQL scans Java/Kotlin, Python and GitHub Actions. High and critical findings block the PR and the nightly release.

## Pull requests

Open a focused pull request against `main`, explain what changed and list the tests you ran. For UI changes, include a screenshot if it helps reviewers. Gitleaks scans the commit history and the current source tree. GitHub Actions also checks formatting, source size, static analysis, unit tests and the debug build. CodeRabbit is configured to review pull requests, including drafts. Maintainers handle security reports [privately](SECURITY.md).

## Commit messages

Write PR titles and commit subjects in English using [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/). Use `type(scope): description` with an optional scope, for example `fix(game): keep guesses unique` or `feat: add a practice round`. Supported types are `feat`, `fix`, `perf`, `revert`, `docs`, `refactor`, `style`, `test`, `build`, `ci` and `chore`. For a breaking change, append `!` before the colon or explain the change in a `BREAKING CHANGE:` footer.

The **Commit messages** PR check validates the title and every new non-merge commit. Title edits run the check again. Squash merges use the PR title as the subject. Stable release notes group the merged commit messages by change type. [Release guide](play-store/github-releases.md)

## Approvals and merging

Every PR to `main` needs passing Android, Gitleaks, language and CodeQL checks and an **APPROVED** review from the official CodeRabbit account on the current head commit. A skipped CodeRabbit check or a summary comment leaves the PR waiting. For an on-demand review, comment `@coderabbitai full review` on the PR. Address the findings and obtain a fresh approval after changes.

For other contributors' PRs, JensKSP must also approve the same commit before manual merge. GitHub auto-merges eligible, up-to-date PRs authored by JensKSP, Dependabot or GitHub Actions when all requirements pass. Bot PRs must originate in this repository. Drafts remain drafts. Third-party bots follow the contributor path.

The approval workflow reads review metadata using the trusted base repository and never runs code from PR branches. It revisits open PRs after review events and CI runs, and periodically reconciles missed events. GitHub verifies branch protection at merge time. When PRs share a head commit, their combined approval requirements apply to the shared status.
