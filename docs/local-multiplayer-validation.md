# Local multiplayer validation checkpoint

Date: 2026-12-08. Status: **incomplete; not release approval**.
This record combines separate, explicitly scoped runs. It establishes **25/32
normal matrix cells and 6/10 requested connection/game-ending boundaries passed**.
Seven four-player normal cells, four four-player boundaries and a real fifth-device
rejection test remain unexecuted or interrupted. No offline-WAN proof is claimed.
Reproduce with the [paired procedure](local-multiplayer-e2e.md),
[party procedure](local-multiplayer-party-e2e.md) and
[acceptance matrix](game-acceptance-matrix.md).

## Source and binary scopes

| Evidence | Source scope | App / instrumentation APK SHA-256 |
| --- | --- | --- |
| Initial matrix `96ecf443` | Frozen `7256ead67720b602f186f67e9a599acabea0a874` | `e9a096be53b69099ee78be24aac01e6015177bc298eae12877c55e14f13a2a76` / `17d4c02e0d67523ad3067f999e928a872ebdb6e6612ccbae5b0ae7ea36d2db85` |
| Independent two-player matrix `45225f8c` | Current default APKs from `08058614e5350deac8f986a2293e3dd877b09db6` | `ef2ac025316ac95d1f540f7d810532b1c44c5831bed4f623d963f61e9dc1d528` / `150b2b5dd7038ef32022cd89cefc9769d343ea7ff1b081f94a1c4bd8dea76041` |
| Earlier selected follow-up, 14 tests | Working tree based on 7256ead, corrections later committed in 0805861 | `0b79c4904aafbeda03bd2e8b38943d8d9f1b16bd44cc4b005a947166500f971f` / `ed1c1c03afbb2561b174c0e3eea06582620fe4e150d91edbcabe0689ccea895b` |

Later fixes affected presentation, audio and test attachment/capture, not the core
network/game rules. The two-player matrix supplies independent current-source
evidence; it does not retroactively change the frozen matrix's binary scope.
The diagnostic Sampling test correction described below changes test code only.
Older paired builds have no recorded source SHA and remain separate observations.
All device work uses the isolated QA package, preserving production data.
Private device identifiers, connection codes and network addresses are omitted.

## Combined physical matrix

The initial matrix passed all eight solo cells on the Samsung S25, all eight
three-player cells on the HONOR tablet plus Pixel 8 and Pixel Tablet, and the
four-player Points/Easy cell with all four devices. The independent current-source
two-player run on HONOR plus Pixel 8 passed all eight normal cells and both selected
boundaries. Each count has five Points selections—Easy, Medium, Difficult,
Increasing and Random—and the three supported fixed Survival difficulties.

| Players | Passed normal cells | Evidence |
| --- | --- | --- |
| 1 | 8/8 | Initial frozen matrix |
| 2 | 8/8 | Independent current-source matrix |
| 3 | 8/8 | Initial frozen matrix |
| 4 | 1/8 | Frozen Points/Easy; seven other cells pending |

The initial four-player Medium attempt and an earlier two-player Easy attempt
were interrupted when an external video app took the S25 foreground. QA lifecycle
evidence shows pause/stop without a preceding app crash. They are not functional
passes; the later independent two-player run supersedes that count's incomplete
attempt. The remaining four-player work waits for confirmation that the S25 is free.

| Boundary group | Passed | Remaining |
| --- | --- | --- |
| Two players | Host loss; host elimination | None of the selected two-player boundaries |
| Three players | Host loss; host elimination; active-guest loss; spectator loss | None of the selected three-player boundaries |
| Four players | None yet | All four boundaries |
| Fifth-device capacity | Not executed | A distinct fifth physical device is still missing |

Normal runs drive real drawing APIs and bundled ONNX, checking shared targets and
difficulties, real recognition identities, timeout/early end, transferred replays,
example fallback, shared results, lobby return and removal. Survival runs complete
successive eliminations. These are not simulated recognition or transport results.

Evidence: `/tmp/kritzelguess-acceptance-matrix-current/report.json` and
`/tmp/kritzelguess-acceptance-two-current/report.json`, with their per-cell JSONL,
English screenshots and instrumentation output. The reports retain interrupted
attempts; **25 distinct passed normal cells** combines their successful scopes
rather than declaring either report alone a complete 32-cell run.

## Automated and ordinary native checks

The latest central custom `check` and QA APK assembly passed in **12 seconds**
after the diagnostic-test correction. JUnit reports contain **155 tests across
25 suites, no failures, errors or skips**. Evidence:
`/tmp/kritzelguess-sampling-check.log`. The earlier separated follow-up build also
passed full checks and QA assembly in 43 seconds; its log is
`/tmp/kritzelguess-followup-separated-build.log`.

On the quiet Pixel Tablet, the completed raw ordinary batch ran **50 tests:
49 passed, zero skipped**. Passing coverage includes About 3, Music 9,
SoloAutoAdvance 2 and all 950 bundled references. The only failure was the old
Sampling diagnostic's fixed minimum-eight-call assumption: it observed seven.
That batch is **not** a single green 50-test run. Evidence:
`/tmp/kritzelguess-native-current-pixel-tablet-direct.txt`.

The Sampling diagnostic now uses atomic observations and checks worker activity,
liveness, minimum spacing and latest revision instead of assuming a fixed minimum
throughput. Product code is unchanged. Its isolated connected Gradle follow-up on
the Pixel Tablet passed **1 test, zero failures/errors/skips**, in 17 seconds.
Evidence: `/tmp/kritzelguess-sampling-connected.log` and
`/tmp/kritzelguess-sampling-connected-1.xml`. Thus all **50 unique ordinary checks**
are covered by the quiet batch's 49 passes plus the corrected Sampling pass,
not by a single all-green 50-test batch. An earlier full-50 Gradle client was
cancelled; no pass claim is made from that cancelled attempt.

The separate S25 connected Gradle run passed **14 tests: Music 9, About 3 and
SoloAutoAdvance 2**, zero failures/errors/skips, in 55 seconds. Its XML is retained
at `/tmp/kritzelguess-followup-connected-14.xml`; the log and frozen-APK restoration
results are `/tmp/kritzelguess-followup-connected.log` and
`/tmp/kritzelguess-followup-connected-report.json`. `ANDROID_SERIAL` alone targeted
that phone while other devices continued. Both frozen QA APKs were restored
successfully afterward. The AGP `--serial` path failed before instrumentation and
is not used for this targeting.

## Earlier paired evidence

These runs used the HONOR tablet and Samsung S25. They remain useful point
observations, separate from the current frozen matrix and follow-up binaries.

| Run | Observed result |
| --- | --- |
| `c80974d3-points` | Both devices passed all three Easy rounds: `crown` had one recognition at 3,048 ms and the blank guest timed out; `wine_glass` had both recognized at 3,025 ms and ended early; blank `window` timed out and showed the example. Both received real replay logs, reaching 817 events. Shared results, automatic progression without Ready, lobby return and kick without automatic rejoin passed. |
| `7c936b63-survival` | `bicycle` was recognized on the host at 3,053 ms. The blank guest timed out, was eliminated, and both devices showed shared results with the host surviving. Both received the replay, reaching 1,108 events. Lobby removal passed. |
| `b23e19d6-isolation` | Both retained explicit loser screens with missing names: host defeat after 20,803 ms, guest after 20,724 ms. Neither created its own lobby or claimed singleton victory. |

The Points run also exercised real endpoint loss and credential-based reconnect
with unchanged player IDs and no second verification dialog. During `crown`, both
screens paused and named the missing peer. The host retained its 202 ink strokes;
assertions checked unchanged ink and frozen local/shared clocks. Both resumed
without Ready, and actual ONNX recognition followed. The isolation run verifies
the permanent-loss grace separately. Timeout results recorded 30,000 ms; reveal
was observed around 32.3 seconds including delivery grace and UI observation.
Reports and role JSONL remain under `/tmp/kritzelguess-multiplayer-e2e/<run>/`.

## Visual review, CI and remaining work

Two screened English QA PNGs are included for inspection in the
[UI review record](local-multiplayer-ui-review.md): a current-source two-player
final screen and frozen four-player round replays. The initial and three-player
Claude audits are documented there. The newer four-player captures have local
visual screening only: a broad twelve-image/source request was rejected by
automatic approval review; an approved safer three-image-only request then hit
Claude's usage quota before any image Read call (reported reset: 18:20
Europe/Berlin). No additional Claude four-player verification is claimed.

On **0805861**, Android PR checks, translation/spelling, all three CodeQL analyses
and their aggregate, Gitleaks and commit-message checks passed. CodeRabbit has
not approved this head: its reported review limit is 100 files, the PR at that
checkpoint has 172, and the provider reports a cancelled organization subscription.
Its required **APPROVED** review remains pending; draft status and protections stay
in place. [Manual review blocker](https://github.com/JensKSP/kritzelguess/pull/20#issuecomment-7518603836).
Later commits need their own CI and review confirmation.

Completed within the scopes above:

- [x] All normal solo, two-player and three-player format/difficulty cells.
- [x] Four-player Points/Easy, plus all selected two/three-player boundaries.
- [x] Central 155-unit checks; all 50 unique ordinary native checks across the
  completed quiet batch and corrected Sampling follow-up; selected 14 follow-up.

Still incomplete:

- [ ] Seven remaining four-player normal cells and four four-player boundaries,
  after the S25 is confirmed free for the full run.
- [ ] Rejection of a fifth distinct physical device.
- [ ] The remaining scoped four-player Claude visual follow-up and required
  CodeRabbit approval, subject to their external service limits.
- [ ] Offline-router/mobile-data-disabled proof. Existing runs preserve Wi-Fi for
  ADB and explicitly record `internetDisabledByRunner=false`; they also do not
  establish Bluetooth-only replay pressure or low-memory behavior.
