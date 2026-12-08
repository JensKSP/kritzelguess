# Local multiplayer validation checkpoint

Date: 2026-12-08. Status: **incomplete; physical acceptance remains pending**.
This checkpoint records observed results, not release approval. Follow the
[paired E2E procedure](local-multiplayer-e2e.md) for reproduction and the
[product plan](local-multiplayer-plan.md) for intended behavior.

## Automated checks

The isolated QA `check` completed successfully in 37 seconds after the replay
identity correction. The associated JUnit XML reports contain **142 tests, zero failures, zero errors
and zero skipped tests** across 23 suites. Evidence is retained locally at
`/tmp/kritzelguess-multiplayer-check.log` and
`build/game-qa/KritzelGuess/test-results/testDebugUnitTest/`.

The focused replay batch passed 28 tests, including identity changes before
sending and rejection of obsolete IDs. Subsequent acceptance-harness additions
and the Survival lobby explanation still need their central build checkpoint.
The unchanged-ink inference-resume regression is covered by
`NetworkRoundViewModelTest.resumeReanalyzesUnchangedInk`.

## Physical devices and observed results

The paired runs use a HONOR ELN2-W29 tablet as host and Samsung SM-S931B (S25)
as guest. Both have Google Play services. Device identifiers, connection codes and
network addresses are intentionally omitted here.

| Run | Observed result | Limits |
| --- | --- | --- |
| `c80974d3-points` | Passed on both current protocol VERSION 3 devices: three complete Easy rounds, real recognition after pause, timeout with one success, early ending with two successes, timeout/example when both fail, replays, automatic progression, shared results and kick without automatic rejoin. | Other difficulties and three/four-device sessions remain pending. |
| `7c936b63-survival` | Passed on both current devices: real recognition, shared timeout/reveal, guest elimination, host survivor, common results and lobby removal. | This two-player case naturally ends after one elimination; longer multi-player elimination sequences remain pending. |
| `b23e19d6-isolation` | Passed on current VERSION 3: host lost after 20,803 ms and guest after 20,724 ms, with missing names and retained loser screens. | Additional simultaneous guest-loss patterns require three/four devices. |
| `55e808e8-points` | Discovery and code comparison completed. Lobby reconnect restored the same identities without another verification. Both devices observed an in-round pause, frozen time/ink and automatic resume. | The overall case failed: no model guesses were produced after pause, so real recognition and subsequent round progression were not verified. |
| `1bd8261c-isolation` | Passed on the earlier fixed-host protocol VERSION 2 APK. Host defeat was observed after 20,063 ms and guest defeat after 21,027 ms. Both retained the explicit loser screen and session role; neither declared a singleton victory. | This is evidence for that APK only. Repeat isolation on the current VERSION 3 APK. |
| `72ebd770-points`, `a19d8b31-survival` | Setup stopped because the S25 was locked. No cross-device barriers completed. | These attempts provide no functional pass/fail evidence for the multiplayer flows. |

Each run's `report.json`, role-specific JSONL events, instrumentation output and
screenshots are retained under `/tmp/kritzelguess-multiplayer-e2e/<run>/`.
The isolation timings above come from the `isolationDefeatAfterMs` event field.

The post-pause inference defect was corrected by invalidating the drawing document
when pausing, preserving ink while making the resumed analysis eligible again.
The regression and current physical Points run pass. Replay transfer now resolves
the current session identity rather than retaining the identity from construction;
its regression and physical cross-device replay checks pass.

Actual English screenshots from `55e808e8-points` were inspected on both devices.
The captured lobby and paused drawing screens showed missing-player names and
reachable controls without observed clipping. They do not establish the usability
of reveal, final results, larger text sizes or four-player layouts.

## Remaining acceptance

- Complete both formats with one, two, three and four players across every
  supported difficulty selection. The two-device Easy cases above do not establish
  completion of that full matrix.
- Verify host elimination ends Survival with normal shared results on all devices.
- Verify three/four-device active-guest loss, spectator loss without shared pause,
  simultaneous missing names, fixed-host loss and continued host-plus-member play.
- Verify four admitted players and rejection of a fifth device. These devices
  have not yet been available for this checkpoint; capacity is not physically proven.
- Repeat with mobile data disabled and no internet access. Existing runs preserve
  Wi-Fi for ADB and explicitly report `internetDisabledByRunner=false`.
- Measure mixed-device timing, Bluetooth-only replay pressure and low-memory
  behavior before making reliability claims for those conditions.

Passing local checks and the three two-device cases does not complete the pending
single-player, difficulty and three/four-player matrix or prove offline operation.
