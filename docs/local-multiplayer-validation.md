# Local multiplayer validation checkpoint

Date: 2026-12-08. Status: **incomplete; not release approval**.
This record combines separate, explicitly scoped runs. It establishes **29/32
normal matrix cells and 7/10 requested connection/game-ending boundaries passed**,
plus a successful fifth-device rejection. Three four-player normal cells and three
four-player boundaries remain incomplete. The updated transport and input helper are undergoing a fresh four-player
regression run. No offline-WAN proof is claimed.
Reproduce with the [paired procedure](local-multiplayer-e2e.md),
[party procedure](local-multiplayer-party-e2e.md) and
[acceptance matrix](game-acceptance-matrix.md).

## Source and binary scopes

| Evidence | Source scope | App / instrumentation APK SHA-256 |
| --- | --- | --- |
| Initial matrix `96ecf443` | Frozen `7256ead67720b602f186f67e9a599acabea0a874` | `e9a096be53b69099ee78be24aac01e6015177bc298eae12877c55e14f13a2a76` / `17d4c02e0d67523ad3067f999e928a872ebdb6e6612ccbae5b0ae7ea36d2db85` |
| Independent two-player matrix `45225f8c` | Current default APKs from `08058614e5350deac8f986a2293e3dd877b09db6` | `ef2ac025316ac95d1f540f7d810532b1c44c5831bed4f623d963f61e9dc1d528` / `150b2b5dd7038ef32022cd89cefc9769d343ea7ff1b081f94a1c4bd8dea76041` |
| Earlier selected follow-up, 14 tests | Working tree based on 7256ead, corrections later committed in 0805861 | `0b79c4904aafbeda03bd2e8b38943d8d9f1b16bd44cc4b005a947166500f971f` / `ed1c1c03afbb2561b174c0e3eea06582620fe4e150d91edbcabe0689ccea895b` |

Later committed fixes affected presentation, audio and test attachment/capture.
The outbox change separates control and replay transfer slots and bounds stalled
replay transfers. Its three-player active-loss regression passed; the four-player
regression is running. Test tracing reconstructs continuous centerlines, removes
redundant diagonal shortcuts and recovers subpixel centers from the source image's
antialiased cross sections instead of repeatedly thickening raster pixels. Neither change retroactively alters an earlier run's binary scope.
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
| 4 | 5/8 | All Points selections; three Survival selections incomplete |

The initial four-player Medium attempt and an earlier two-player Easy attempt
were interrupted when an external video app took the S25 foreground. QA lifecycle
evidence shows pause/stop without a preceding app crash. They are not functional
passes; the later independent two-player run supersedes that count's incomplete
attempt. The S25 was used for the successful capacity test and then excluded at
the user's request. The active group is HONOR, Pixel 8, Pixel Tablet and Pixel 10 Pro.

| Boundary group | Passed | Remaining |
| --- | --- | --- |
| Two players | Host loss; host elimination | None of the selected two-player boundaries |
| Three players | Host loss; host elimination; active-guest loss; spectator loss | None of the selected three-player boundaries |
| Four players | Host loss | Host elimination; active-guest loss; spectator loss |
| Fifth-device capacity | Passed with five distinct physical devices | None for admission capacity |

Normal runs drive real drawing APIs and bundled ONNX, checking shared targets and
difficulties, real recognition identities, timeout/early end, transferred replays,
example fallback, shared results, lobby return and removal. Survival runs complete
successive eliminations. These are not simulated recognition or transport results.

Evidence: `/tmp/kritzelguess-acceptance-matrix-current/report.json` and
`/tmp/kritzelguess-acceptance-two-current/report.json`, with their per-cell JSONL,
English screenshots and instrumentation output. The reports retain interrupted
attempts. The clean four-player run and recovered completed child establish three
four-player cells: `/tmp/kritzelguess-acceptance-four-clean/6192d993/report.json`
and `/tmp/kritzelguess-acceptance-four-resumed/report.json`. The latter retains the
Increasing failure: the old raster input helper did not keep `drawing_compass`
in the real model's top five. Thus **29 distinct passed normal cells** combines
successful scopes, rather than declaring a complete 32-cell run.

Four-player host loss passed as `1578bc20` in
`/tmp/kritzelguess-four-edges/summary.json`. The fifth-device test `589619c4` passed
all five native role assertions, rejected the extra join, retained the four-member
roster and completed its final barrier. Its report is
`/tmp/kritzelguess-new-device-capacity/589619c4-party-capacity/report.json`.
Both used app SHA-256
`18d6145f3b0f6de58064cc771d0d8173fadf09dbd770c57ddcc291679cb93fec`
and test SHA-256
`20f33eadd3541eb6382ad2f9d4af80689327303230bd3cecb69c633416aece9b`.

The four-player active-loss attempt `d4bbb44b` failed: the remaining connected guest
also temporarily lost its host link. It is not counted as a pass. The outbox audit
found that a stalled replay could withhold control frames under the previous
single-transfer scheduling. The proposed independent control/replay slots need a
controlled four-player rerun; this diagnosis alone does not establish its recovery.
The updated app's independent three-player active-loss run `83b3bc11` passed:
all screens named the missing participant, ink and active time froze, the expired
guest lost and the remaining pair resumed and recognized ink without Ready.
Evidence: `/tmp/kritzelguess-three-transport-edde4aa/83b3bc11-party-active-loss/report.json`.

A subsequent two-player follow-up with the intermediate polyline helper failed
on `pillow` in round two, with nine real guesses and healthy links. This is retained
at `/tmp/kritzelguess-two-transport-edde4aa/4a010603-party-normal-points/` and is not
a pass. The final generic ridge-centering helper below replaces that geometry.

## Automated and ordinary native checks

The latest full `check`, source-size check and QA app/test assembly passed in
**15 seconds**. JUnit reports contain **161 tests, no failures, errors or skips**,
including six control/replay queue tests. Evidence:
`/tmp/kritzelguess-ridge-final-check.log`. The earlier 155-unit checkpoint
predates the outbox changes; the new queue tests check control progress during a
stalled replay, per-peer isolation, ordering and bounds, stale completion handling,
oversized replay rejection and retention of queued chunks after transfer expiry.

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

A separate real maximum-duration test passed on Pixel 10 Pro and Pixel Tablet:
120-second Points rounds remained active after 35 seconds, then timed out exactly
once at 120 seconds of active game time, with blank input and no guesses. Native
JUnit wall times were 122.575 and 123.428 seconds. Evidence:
`/tmp/kritzelguess-duration-pixel10.txt` and
`/tmp/kritzelguess-duration-tablet-diagnostic.txt`. This closes the maximum-duration
gap independently of the matrix runner; it is not a fake-clock test.


The final generic reference tracer passed a targeted connected Gradle run on
Pixel 10 Pro: **10 tests, zero failures/errors/skips**, consisting of nine pure
geometry checks and the strict native Compass contract. An additional direct
native Pillow contract passed. The original/reconstructed ranks are Compass
3/4 and Pillow 2/1, with the same unchanged Top-5 assertion, model and targets.
Actual normalized input PNGs, ranks and final connected XML are retained under
`/tmp/kritzelguess-input-diagnostics-ridge/`. Earlier raster and intermediate
polyline contract failures remain recorded; they are not counted as passes.

The frozen final regression pair uses app SHA-256
`8f3d1de27d6db1f8b011608c70e43b7fc43b68c1e7d7f12497f9d1988e88279c`
and instrumentation SHA-256
`72c7bcfc2d0aad5e1dcbe1025fef512902f49f80803e09c197de79088e62b7fb`.
It is based on `edde4aa` plus the test-only ridge patch archived alongside the
APKs in `/tmp/kritzelguess-party-ridge-final/`. The matrix at `/tmp/kritzelguess-four-final-regression/report.json` stopped at
the simultaneous active-loss failure. The separate normal run at
`/tmp/kritzelguess-four-normal-ridge/report.json` passed all five Points selections.
Survival/Easy failed on the reconstructed `seesaw`; the other two Survival cells
were blocked by its fail-fast policy. Healthy links and identical nine real
guesses on drawing devices isolate this additional failure to the test input.


## Original drawing fixtures and settings follow-up

Raster inversion also lost angular detail from `seesaw` (original native rank 1,
intermediate reconstructed rank 10). The QA tracer now uses the original frozen
stroke records wherever their renderer regenerates the bundled PNG RGB bytes
exactly: **779 original vector fixtures**. The other **171 SVG-derived references**
are explicitly declared as raster reconstructions, including their source archive,
SVG and evaluated PNG hashes; they are not mislabeled as original pen strokes.
The generated Android-test-only asset covers all 950 current IDs and rejects
unknown IDs or changed reference pixels. No target, model or recognition threshold
was changed. Regenerate or verify it with `python3 tools/export_qa_reference_fixtures.py`
and its `--check` option.

The final original-fixture native follow-up passed **four executions** on Pixel
10 Pro: all 950 fixture IDs/hashes/provenance, plus strict native Seesaw, Compass
and Pillow. Original/reconstructed ranks were **1/3, 3/5 and 2/1** respectively.
Actual normalized input PNGs, ranks and native output are retained under
`/tmp/kritzelguess-input-diagnostics-original-vectors/`. The source-raster geometry
suite's earlier passes remain separate evidence.

The two-device `settings` case **00d2f0ae passed** on HONOR and Pixel 8. Both devices
acknowledged host UI transitions 1 round/30 seconds, 12 rounds/120 seconds, and
1 round/120 seconds. Blank input remained active after 35 seconds; one real
120-second round timed out with unique results, unchanged finalization, the
example and shared zero-point tie. Final results were observed at 122,311 ms
including delivery grace, with recorded active result time exactly 120,000 ms.
Evidence: `/tmp/kritzelguess-settings-physical/00d2f0ae-party-settings/report.json`.
The unit engine test independently completes exactly 1 and 12 rounds.

Transport diagnostic run **214d2e7f** showed the healthy guest's first separation
was a local IDLE action after 5,144 ms without incoming data, followed by the SDK
disconnect callback; its own send queues were empty. HONOR Logcat was encrypted,
so the source of the preceding host silence was not proven. The next debug build
exports a bounded, sanitized diagnostic history through the QA journal. This is
observability only; the strict connection assertion and transport policy are
unchanged. No pass is claimed from the failed run.

The combined original-fixture/settings/debug-ring pair is frozen at
`/tmp/kritzelguess-transport-ring-qa/manifest.json`: app SHA-256
`7c7ae9d443e196fe9ee461708ab86b3d794922c743f66d0d7be8a6e5bba81ae6`,
test SHA-256
`16e40afbdb881e8ef01a2ee71f454ae0d08965dd243c09f5140242885c3a3e3f`.
Full checks and assembly passed in 43 seconds, including all 161 unit tests.
Physical outcomes for this pair must be verified separately.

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

Three screened English QA PNGs are included for inspection in the
[UI review record](local-multiplayer-ui-review.md): a current-source two-player
final screen, four-player final screen and frozen four-player round replays. The initial and three-player
Claude audits are documented there. The newer four-player captures have local
visual screening only: a broad twelve-image/source request was rejected by
automatic approval review; an approved safer three-image-only request then hit
Claude's usage quota before any image Read call (reported reset: 18:20
Europe/Berlin). No additional Claude four-player verification is claimed.

On **afdd51a**, Android PR checks, translation/spelling, all three CodeQL analyses
and their aggregate, Gitleaks and commit-message checks passed. CodeRabbit has
not approved this head: its reported review limit is 100 files, the PR selects
172 files, and the provider reports a cancelled organization subscription.
Its required **APPROVED** review remains pending. The user requested ready for
review; merge protections remain in place. [Manual review blocker](https://github.com/JensKSP/kritzelguess/pull/20#issuecomment-7521168260).
Later commits need their own CI and review confirmation.

Completed within the scopes above:

- [x] All normal solo, two-player and three-player format/difficulty cells.
- [x] Four-player Points/Easy, Medium and Difficult, four-player host loss,
  all selected two/three-player boundaries and fifth-device rejection.
- [x] Real 120-second solo timeout on two physical devices.
- [x] Central 161-unit checks; all 50 unique ordinary native checks across the
  completed quiet batch and corrected Sampling follow-up; selected 14 follow-up.

Still incomplete:

- [ ] Three remaining four-player Survival cells and three four-player boundaries.
- [x] Strict native input contracts for Compass and Pillow; final connected geometry suite.
- [ ] Complete the four-player matrix using the updated APK pair, including the
  physical regression for simultaneous active-guest loss.
- [ ] The remaining scoped four-player Claude visual follow-up and required
  CodeRabbit approval, subject to their external service limits.
- [ ] Offline-router/mobile-data-disabled proof. Existing runs preserve Wi-Fi for
  ADB and explicitly record `internetDisabledByRunner=false`; they also do not
  establish Bluetooth-only replay pressure or low-memory behavior.
