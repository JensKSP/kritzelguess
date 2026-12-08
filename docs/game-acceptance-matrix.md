# Game acceptance matrix

The matrix records **32 complete format/mode/player-count cells**. A pass requires
real-device instrumentation to complete the selected game with the bundled ONNX
model and ordinary app clocks. Source compilation, unit tests, screenshots alone,
and a partial game do not mark a cell passed.

## Normal full-game cells

| Format | Difficulty modes | 1 player | 2 players | 3 players | 4 players |
| --- | --- | --- | --- | --- | --- |
| Points challenge | Easy, Medium, Difficult, Increasing, Random | 5 | 5 | 5 | 5 |
| All you can draw / Survival | Easy, Medium, Difficult | 3 | 3 | 3 | 3 |
| Total | | 8 | 8 | 8 | 8 |

IDs are `P1-points-easy` through `P4-survival-difficult`. Random and Increasing
are unavailable in Survival; they are not silently treated as fixed modes.
Each report always contains exactly 32 `normalCells`, including cells that were
not selected, failed, or blocked. A fresh report starts with no inferred passes.

Solo Points completes three rounds: a real recognition, Skip, and a real timeout.
Solo Survival recognizes two distinct prompts and then times out. Both verify
undo/clear, committed guess history, result input locking, summary, seeded
leaderboard qualification, and Play Again. Solo checks the 30/120-second settings
endpoints; this does not prove a full 120-second wall-clock timeout.

The party runner completes the selected Points or Survival game on every admitted
device and checks the shared result before returning to the lobby. Its source
contains the exact normal-round and replay assertions. Changing the mode selects
the actual production setting, rather than relabelling an Easy run.

## Physical device scheduling

Pass devices in stable role order: `H G1 G2 G3`.

1. Run all eight solo cases on **G1** in parallel with all eight three-player
   cases and Easy boundaries on **H, G2, G3**.
2. Wait for both lanes to finish. Run all eight four-player cases and Easy
   boundaries on **H, G1, G2, G3**.
3. Run all eight two-player cases and applicable Easy boundaries on **H, G1**.

For the current devices, H is the Honor tablet, G1 the S25, and G2/G3 the two
additional Pixel devices. Hardware serial checks reject wireless/TCP aliases for
the same physical device. A job lease also rejects overlapping endpoints. No
four-player or two-player job starts while either initial lane is still running.

Each subprocess executes exactly one case. A failure stops subsequent jobs in
that lane and records them as `blocked`; the independent parallel lane may finish.
Later phases are independent lanes and still run after the initial lanes finish.
Use `--phase` when debugging only one lane.

## Run commands

Build the isolated QA app and test APKs before running. Only `.qa` and `.qa.test`
packages are verified, installed, and reset. Production app data is untouched.
APKs are installed once per used device by the matrix runner; every child job uses
`--skip-install`. Each child resets only QA data to start from a known state.
The runner does not disable internet access and does not claim that it did.

```bash
python3 tools/run_game_acceptance_matrix.py \
  --devices HONOR_SERIAL S25_SERIAL PIXEL8_SERIAL PIXEL_TABLET_SERIAL
```

Useful focused commands:

```bash
# Print/write the full schedule without any ADB calls.
python3 tools/run_game_acceptance_matrix.py --devices H G1 G2 G3 --plan

# Representative Easy games, without the separate connection boundaries.
python3 tools/run_game_acceptance_matrix.py \
  --devices H G1 G2 G3 --smoke --skip-edges --skip-install

# Retry a selected lane/mode with the current installed QA APKs.
python3 tools/run_game_acceptance_matrix.py \
  --devices H G1 G2 G3 --phase solo --mode-filter medium --skip-install
```

`--phase` accepts `solo`, `two`, `three`, `four`, or `all`.
`--mode-filter` accepts a comma-separated subset of
`easy,medium,difficult,increasing,random`. `--smoke` selects Easy normal cases.
Easy edge cases remain enabled unless `--skip-edges` is supplied.
`--case-timeout` controls each child case's real-time deadline.

Every invocation creates a new run directory. The latest aggregate is
`/tmp/kritzelguess-acceptance-matrix/report.json`, with an immutable-by-convention
run copy under `<runId>/report.json`, per-case `stdout.txt`, and child report,
JSONL, and screenshot artifacts. A later invocation does not import previous
passes. Keep run-specific reports when comparing APK versions. App/test APK
SHA-256 hashes and physical device details are recorded where available.

`normalCoverageComplete` is true only when all 32 cells passed in that invocation.
`selectedPassed` describes only requested cases. A passing smoke or single-phase
run therefore does not imply full normal coverage. `--plan` reports no passes.

## Separate boundaries

These entries appear under `edges`, never inside the 32 normal cells:

| Edge | Group sizes | Expected behavior |
| --- | --- | --- |
| `host-loss` | 2, 3, 4 | Fixed host loss ends guests after the reconnect grace; no host succession |
| `host-elimination` | 2, 3, 4 | Host eliminated in Survival ends the game with shared normal results |
| `active-loss` | 3, 4 | Active guest loss pauses, then remaining linked players continue after removal |
| `spectator` | 3, 4 | Eliminated guest loss does not pause surviving active players |
| `capacity` | Four admitted plus a fifth physical device | Actual fifth admission is rejected |

Capacity needs both a fifth endpoint and `--include-capacity` in phase `four` or
`all`. Without an explicit request it is `not_requested`. Requesting capacity
without a fifth device records `unavailable`, never a pass, and prevents
`selectedPassed`. No simulated fifth identity substitutes for a physical device.

## Evidence still required beyond normal paths

The complete matrix is bounded acceptance evidence, not proof of every possible
interaction. The aggregate explicitly retains the following uncovered areas:

- Writing/cheating inputs and every recognition target.
- Process death/relaunch and permission revocation during a live game.
- A full 120-second wall-clock timeout.
- Large fonts, display scaling, all languages, and accessibility services.
- Every editing order, reconnect timing, lifecycle transition, and race boundary.
- Solo automatic advance enabled and cancellation across lifecycle transitions.

Unit/property tests and dedicated lifecycle/instrumentation tests supply separate
boundary evidence; they do not automatically fill normal matrix cells. Reports
must distinguish pending physical runs from assertions that actually executed.
Solo logcat collection is restricted to the QA process ID journaled by the test;
if that ID is absent, global device logs are not collected.
