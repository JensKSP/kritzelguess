# Local multiplayer validation checkpoint

Date: 2026-12-08. Status: **32/32 normal cells passed across combined scopes; requested physical matrix and
boundaries complete; final PR checks and required review pending**.

This record combines explicitly scoped physical runs. It establishes all eight supported format/difficulty
combinations at each of one, two, three and four players, plus successful rejection of a fifth physical
device. It is not a single 32-cell run on the latest binary. **10/10 requested connection/game-ending
boundaries have passed**, including all four final four-player boundary cases. No router-internet-disabled
proof is claimed.

Reproduce with the [paired procedure](local-multiplayer-e2e.md), [party
procedure](local-multiplayer-party-e2e.md) and [acceptance matrix](game-acceptance-matrix.md).

## Physical normal-game coverage

Each player count has five Points selections (Easy, Medium, Difficult, Increasing, Random) and three supported
fixed Survival difficulties (Easy, Medium, Difficult). Random and Increasing are unavailable in Survival and
are not counted as modes.

| Players | Passed cells | Actual evidence |
| --- | --- | --- |
| 1 | 8/8 | Initial frozen matrix `96ecf443` |
| 2 | 8/8 | Independent matrix `45225f8c` |
| 3 | 8/8 | Initial frozen matrix `96ecf443` |
| 4 | 8/8 | Five Points cells in `f45ea452`; Survival/Easy and Medium in `50bda0b7`; controlled Survival/Difficult rerun `b31e62db` |
| Total | **32/32** | Combined successful cells, with separate APK scopes below |

Normal matches use physical Nearby links, real drawing APIs, the bundled ONNX encoder and ordinary app clocks.
Assertions cover shared targets/difficulties, actual recognition identities, timeout versus early completion,
replay transfer, all-fail example fallback, shared results, lobby return and removal. Survival completes
successive eliminations. These are generated QA drawings, not fake recognition or transport results; they do
not represent every human drawing.

The initial solo device was the Samsung S25; the three-player group was HONOR, Pixel 8 and Pixel Tablet. The
independent two-player group was HONOR and Pixel 8. Later four-player runs used HONOR, Pixel 8, Pixel Tablet
and Pixel 10 Pro. The S25 participated in the capacity proof and was then excluded at the user's request; no
later device work is attributed to it.

Normal evidence:

- `/tmp/kritzelguess-acceptance-matrix-current/report.json`
- `/tmp/kritzelguess-acceptance-two-current/report.json`
- `/tmp/kritzelguess-four-normal-ridge/report.json` (`f45ea452`, all five Points cells)
- `/tmp/kritzelguess-four-survival-original/report.json` (`50bda0b7`, Easy and Medium)
- `/tmp/kritzelguess-four-survival-difficult-current/summary.json` and
  `b31e62db-party-normal-survival/report.json` beneath that directory. The controlled
  Difficult rerun passed all four native roles through final results and removal.

The normal aggregate files retain their own failed/blocked cells and `normalCoverageComplete=false` where
applicable. Successful cells from separate reports establish the combined total; these files were not
rewritten to imply one complete current-binary run.

## Source and binary scopes

All device work uses isolated QA packages, preserving production app data. After the final
boundary run, all four active QA apps were stopped and their original display timeouts were restored.
The excluded S25 was already restored and received no further device commands. Private serials, connection codes
and network addresses are omitted here. No model, target or recognition threshold was changed to obtain these
passes. Earlier cross-APK verification found the eight compared ML asset entries byte-identical. Later product
changes concerned presentation, audio and transport; QA fixture/tracing and capture changes remain explicit
parts of their test scopes.

| Evidence scope | App SHA-256 | Instrumentation SHA-256 |
| --- | --- | --- |
| Initial matrix `96ecf443`, frozen `7256ead67720b602f186f67e9a599acabea0a874` | `e9a096be53b69099ee78be24aac01e6015177bc298eae12877c55e14f13a2a76` | `17d4c02e0d67523ad3067f999e928a872ebdb6e6612ccbae5b0ae7ea36d2db85` |
| Two-player matrix `45225f8c`, source `08058614e5350deac8f986a2293e3dd877b09db6` | `ef2ac025316ac95d1f540f7d810532b1c44c5831bed4f623d963f61e9dc1d528` | `150b2b5dd7038ef32022cd89cefc9769d343ea7ff1b081f94a1c4bd8dea76041` |
| Four-player Points `f45ea452`, `edde4aa` plus archived QA ridge patch | `8f3d1de27d6db1f8b011608c70e43b7fc43b68c1e7d7f12497f9d1988e88279c` | `72c7bcfc2d0aad5e1dcbe1025fef512902f49f80803e09c197de79088e62b7fb` |
| Four-player Survival/Easy and Medium `50bda0b7`, original-fixture/settings/debug-ring pair | `7c7ae9d443e196fe9ee461708ab86b3d794922c743f66d0d7be8a6e5bba81ae6` | `16e40afbdb881e8ef01a2ee71f454ae0d08965dd243c09f5140242885c3a3e3f` |
| Controlled Survival/Difficult `b31e62db`, `8e93d817` plus uncommitted control handoff fix, earlier five-second idle policy | `6cebe4fae36d634a448b718ff851bd2f10a6095bf93e06ae9f14a739754170c6` | `7d33fb7b292ddaf8d3a79fa2159b872807379ec80f95b4f7f8ecbc97bab0e799` |
| Final four-player boundaries `ca9e583c`, control handoff plus twelve-second idle tolerance | `bf26b6552002c06df6672da8fc13104cbffc620401da9532ffd9d6b390b31e96` | `7d33fb7b292ddaf8d3a79fa2159b872807379ec80f95b4f7f8ecbc97bab0e799` |
| Fifth-device capacity `589619c4` | `18d6145f3b0f6de58064cc771d0d8173fadf09dbd770c57ddcc291679cb93fec` | `20f33eadd3541eb6382ad2f9d4af80689327303230bd3cecb69c633416aece9b` |

Frozen manifests and patches remain local alongside their APKs. In particular,
`/tmp/kritzelguess-control-handoff-qa/manifest.json` identifies the control-fix scope; it must not be
relabelled as the later twelve-second build. The final published head still needs its own CI/review
verification; identify subsequent APK changes separately.

## Connection, elimination and capacity boundaries

| Group | Passed requested boundaries | Remaining selected boundaries |
| --- | --- | --- |
| Two players | Host loss; host elimination | None of the selected boundaries |
| Three players | Host loss; host elimination; active-guest loss; spectator loss | None of the selected boundaries |
| Four players | Active-guest loss `0bdb5f71`; host loss `e21c873b`; host elimination `623457d7`; spectator loss `bc3b8723` | None |
| Admission capacity | Four admitted plus an actual fifth device; `589619c4` | None for this capacity proof |

The latest four-player regression is `/tmp/kritzelguess-four-edges-final/report.json` (`ca9e583c`). Its
active-loss case passed all four roles: the two intentionally lost guests were named; surviving players
retained ink and frozen clocks; the missing guests expired; the connected pair resumed automatically and
recognized its ink. The original missing-name, pause, ink and clock assertions were retained. Diagnostic history separately confirms
that the healthy guest remained connected through continuation with unchanged identity.
Host-loss, host-elimination and spectator-loss cases in that same run also completed successfully. Spectator
case `bc3b8723` kept the surviving active group unpaused while the eliminated guest expired. The aggregate
records `selectedPassed=true` with all four requested boundary cases passed.

Capacity report: `/tmp/kritzelguess-new-device-capacity/589619c4-party-capacity/report.json`. All five native
roles passed; the overflow join was rejected, the original four-member roster remained unchanged, and the
final barrier completed. Later four-device reports marking capacity `not_requested` do not invalidate or
replace this separate five-device proof.

Earlier paired `c80974d3-points` additionally exercised real endpoint loss and credential-based reconnect with
unchanged player IDs and no second verification dialog. Missing names were visible, 202 host strokes and
active clocks froze, and both devices resumed without Ready before actual recognition. Permanent isolation
`b23e19d6-isolation` showed sticky defeat at 20,803/20,724 ms, with missing names, fixed host identity and no
singleton victory. These older paired builds lack recorded source SHAs and remain separate observations.

## Transport diagnosis, correction and timing limit

Earlier four-player active-loss attempts failed when an otherwise healthy guest also lost its host link. Those
attempts are retained and are not counted as passes. Replay/control isolation alone did not establish
recovery. Subsequent diagnostics confirmed that waiting for a control payload's terminal delivery callback
could hold later control frames behind it, even after the SDK had accepted the send.

The current queue advances control dispatch after SDK acceptance, preserving FIFO submission and tracking
terminal outcomes separately. It allows at most **64 accepted pending control transfers and 64 queued control
frames per peer**; replays retain their separate bounded lane. The implementation uses Google's same-type
BYTES ordering contract. Acceptance is not claimed to prove remote delivery, and terminal failures remain
handled. Unit checks cover ordering, bounds, acceptance/completion separation and stale callbacks.

Physical traces then measured about **10.3 seconds** of SDK teardown blocking otherwise healthy traffic. The
idle suspect threshold was changed to **12 seconds** to tolerate that observed transient. This is an empirical
tolerance, not a universal SDK recovery guarantee. Once separation is detected, the **20-second reconnect
grace is unchanged** and late callbacks cannot restart it. An actual SDK disconnect callback starts the grace
immediately. A fully silent failure detected only by idle traffic can take about **32 seconds from its last
valid packet**, plus scheduling delay, through detection and grace. This change must not be described as a
twenty-second deadline measured from the last packet.

The latest successful active-loss regression above covers this twelve-second build. Earlier two-player passes retain their documented APK scopes; they are not relabelled as latest-binary runs.

## Drawing fixtures and native contracts

The early raster inversion lost angular detail from `seesaw` and changed the real model's ranking;
intermediate Compass/Pillow reconstructions also failed strict contracts. These were QA input fidelity
failures, not justification to change the model, remove targets or relax Top-5 recognition.

The Android-test-only fixture asset now uses **778 original vector fixtures** whose renderer regenerates the
bundled reference RGB bytes exactly. The other **172 SVG-derived references** are explicitly labelled raster
reconstructions, with source archive, SVG and evaluated PNG hashes. Together they cover all 950 current IDs,
rejecting unknown IDs and changed reference pixels. Verify with `python3 tools/export_qa_reference_fixtures.py
--check`.

The original-fixture native follow-up passed four executions on Pixel 10 Pro: fixture coverage/provenance for
all 950 IDs and strict Seesaw, Compass and Pillow recognition. Original/QA-input ranks were **1/3, 3/5 and
2/1** respectively. Actual normalized PNGs, ranks and native output are retained under
`/tmp/kritzelguess-input-diagnostics-original-vectors/`. Coverage of 950 fixture IDs/hashes is not a claim
that every target was recognized in a normal game.

The earlier ridge suite separately passed ten connected tests (nine geometry checks plus strict Compass), with
an additional direct Pillow pass. A later control-handoff build's connected Gradle follow-up passed **two
tests**, fixture provenance and strict Compass, with zero failures/errors/skips; see
`/tmp/kritzelguess-control-connected-2.xml` and `/tmp/kritzelguess-control-connected.log` (about 17 seconds).
That build still had the earlier five-second idle parameter: it supplements fixture/recognition proof, not
physical verification of the final twelve-second transport policy.

## Configured rounds, real timer endpoints and ordinary checks

The HONOR/Pixel 8 settings case **`00d2f0ae` passed**. Both devices acknowledged host UI transitions **1
round/30 seconds → 12 rounds/120 seconds → 1 round/120 seconds**. A blank drawing stayed active beyond 35
seconds. The actual single 120-second round timed out once per player, retained stable finalization, showed
the example and ended in matching zero-point ties. Final results were observed at **122,311 ms**, including
delivery grace, with recorded result time exactly **120,000 ms**. Evidence:
`/tmp/kritzelguess-settings-physical/00d2f0ae-party-settings/report.json`. The engine unit test separately
completes exactly 1 and 12 rounds and rejects an extra round; twelve physical rounds are not claimed from this
one-round case.

Separate real solo 120-second rounds passed on Pixel 10 Pro and Pixel Tablet: blank input, no guesses, still
active beyond 35 seconds, then a single timeout at 120 seconds of active game time. Native wall times were
122.575/123.428 seconds. Evidence: `/tmp/kritzelguess-duration-pixel10.txt` and
`/tmp/kritzelguess-duration-tablet-diagnostic.txt`.

The control-handoff full `check`, source-size check and QA app/test assembly passed in **43 seconds**, with
**165 unit tests and no failures/errors/skips**; see `/tmp/kritzelguess-control-handoff-check.log`. Earlier
checkpoints had 161 and 155 tests and are not substituted for the current queue regression checks.

The quiet Pixel Tablet ordinary batch executed 50 tests: **49 passed**, none skipped, and the old Sampling
diagnostic failed its fixed minimum-eight-call assumption after observing seven. The corrected test uses
atomic observations, worker liveness, spacing and latest revision; its isolated connected follow-up passed one
test in 17 seconds. Thus **all 50 unique ordinary checks** are covered by 49 plus the corrected Sampling pass,
not one all-green 50-test batch. Logs: `/tmp/kritzelguess-native-current-pixel-tablet-direct.txt`,
`/tmp/kritzelguess-sampling-connected.log` and `/tmp/kritzelguess-sampling-connected-1.xml`. A cancelled
full-batch attempt is not counted as a pass.

A separate earlier S25 connected run passed 14 tests (Music 9, About 3, SoloAutoAdvance 2), with no
failures/errors/skips, in 55 seconds. Its frozen QA APKs were restored afterward; this predates the user's
exclusion of that device. The XML is `/tmp/kritzelguess-followup-connected-14.xml`. Music's nine native checks
supplement the host-only loop/local-cue policies; screenshots alone do not prove sound playback or per-device
audibility.

## Retained failed and interrupted attempts

- External video foreground interruptions affected initial S25-related attempts.
  Lifecycle pause/stop without a preceding app crash was recorded; those attempts
  are not functional passes. Independent later passes establish their cells.
- The first `50bda0b7` Survival/Difficult attempt failed after the Pixel 8 Activity
  entered PAUSED/STOPPED about twelve seconds before the NoCompose failure. This
  does not establish an app crash. Its failed report remains intact; only the
  controlled four-role `b31e62db` rerun supplies the Difficult pass.
- Raster/intermediate input failures on Compass, Pillow and Seesaw remain in their
  reports. Strict contract fixes changed QA input fidelity, without weakening
  assertions, changing thresholds or claiming the failed attempts passed.
- Earlier active-loss failures, including `d4bbb44b` and diagnostic `214d2e7f`,
  remain evidence of transport regressions. Independent control/replay slots,
  later control handoff and finally measured idle tolerance have separate scopes;
  only completed strict physical reruns establish recovery.

## Actual Claude review, CI and remaining limits

Claude Code (`claude-opus-5-5`) completed the requested three-image follow-up after 18:20 Europe/Berlin:
**exactly three successful image Read calls**, Read as the only tool, and no MCP, hooks or skills. It
inspected the existing `c141e0bb` four-player replay grid and actual host/guest final screens from `a67f3af2`.
It reported **no new material UI issue**: cards and controls were readable, and both finals showed
1799/899/899/899 points and consistent tied ranks. A partially cropped Ready button at the captured scroll
position did not establish an unreachable control. See the [UI review record](local-multiplayer-ui-review.md)
for screenshots, exact scope and the earlier 14-image and 12-image audits. The earlier quota-limited attempt
performed zero Reads and is not counted.

All CI checks on published **`8e93d817b78d685c6772b78e277dddec2c888f8a`** passed: Android,
translations/spelling, three CodeQL analyses and aggregate, Gitleaks and commit messages. A current-head
manual CodeRabbit full review was requested once; it [skipped because 187 selected files exceed its 100-file
limit](https://github.com/JensKSP/kritzelguess/pull/20#issuecomment-7524362646). The reviews API contained no
reviews, and PR approval policy remained pending "Waiting for CodeRabbit". The PR was ready for review at the
user's request; merge protections remained in place. This is an external review blocker, not approval. Every subsequent head requires successful CI and an actual
current-head **APPROVED** review; earlier green CI does not approve later commits. Verify the commit SHA on
GitHub before merging and retain the existing protections.

Remaining limits are scoped separately from the completed normal matrix:

- Final-head CI and an actual current-head CodeRabbit **APPROVED** review are required on GitHub.
  The provider file limit currently prevents that review.
- No WAN-disabled/router-isolation or Bluetooth-only pressure proof. Runners keep
  Wi-Fi available for ADB and record `internetDisabledByRunner=false`.
- The writing detector is a NoOp implementation; these runs do not establish OCR
  or actual handwriting/cheating detection.
- No blanket proof for process death/relaunch, live permission revocation,
  low-memory behavior, every target/input order/failure timing, landscape,
  large fonts, every locale or accessibility services.
- Stills cannot establish motion, timing, scrolling/touch reachability or audio;
  collapsed per-round details are not visually verified as expanded content.
