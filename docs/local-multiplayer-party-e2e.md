# Multiplayer match and boundary E2E matrix

This dedicated suite complements the tablet/S25 paired test. It supports complete
matches with two, three or four admitted players, plus a fifth device for
full-lobby rejection. Solo game coverage uses the ordinary solo instrumentation;
multiplayer deliberately requires at least two players.

Build isolated QA APKs as described in `local-multiplayer-e2e.md`. The suite also runs
on [emulators](local-multiplayer-emulators.md). For physical devices, supply physically
distinct ADB serials, host first. Wireless and TCP addresses for the same phone do
not count as separate devices: hardware serials must prove distinct identities.

```sh
python3 tools/run_local_multiplayer_party_e2e.py \
  --devices HOST_ADB_SERIAL GUEST1_ADB_SERIAL GUEST2_ADB_SERIAL \
  --players 3 --case normal-points --mode easy

python3 tools/run_local_multiplayer_party_e2e.py \
  --devices HOST_ADB_SERIAL GUEST1_ADB_SERIAL GUEST2_ADB_SERIAL GUEST3_ADB_SERIAL \
  --players 4 --case normal-survival --mode medium

python3 tools/run_local_multiplayer_party_e2e.py \
  --devices HOST_ADB_SERIAL GUEST1_ADB_SERIAL GUEST2_ADB_SERIAL GUEST3_ADB_SERIAL FIFTH_ADB_SERIAL \
  --case capacity
```

All devices must be unlocked and remain available. The runner does not bypass a
secure lock, change global display settings, disable Wi-Fi or alter the production
app. It installs and clears only `de.koehlerspeyer.games.kritzelguess.qa`, grants its
Nearby permissions and selects English only for that package. `--skip-install`
uses installed QA APKs. Install matching fresh app/test APKs on every device.

`--mode easy|medium|difficult|increasing|random` selects the actual difficulty through the UI.
Each device verifies the shared target, actual local model/catalog and per-round
difficulty. Increasing Points must follow Easy, Medium, Difficult; Random Points
must exercise all three difficulties across three rounds.
The production Survival UI supports only fixed difficulty modes; Random and Increasing Survival
is rejected explicitly rather than silently substituted.

Supported cases:

- `settings` requires exactly two admitted players and `--mode easy` for the
  120-second timeout. The runner rejects other modes before contacting any
  devices. The `all` suite includes this case only with two players on Easy.
  In the settings popup the host taps the
  rounds stepper from 1 to 12 and back to 1, and drawing time from 25% to 200%. Both devices
  acknowledge each endpoint before the next change. One blank Points round then
  stays active beyond 35 seconds, times out at 120 seconds of actual active time,
  produces exactly one timeout result per player and ends after the configured
  single round. For example, use `--players 2 --case settings --mode easy` with
  two serials. This checks endpoint propagation and the real clock; completion of
  twelve configured rounds remains covered separately by the engine unit test.

- `normal-points`: three complete rounds. Only host draws in round 1, all draw in
  round 2, none draw in round 3. Check timeout versus early completion, actual
  recognition identities, nonempty replays, example fallback and shared standings.
- `normal-survival`: a complete match, eliminating the last remaining guest each
  round until the host wins. All intended survivors draw real reference ink and
  must be recognized. Eliminated spectators remain connected through final results.
- `host-elimination`: host stays blank, all guests draw and are recognized. The
  host is eliminated, and everyone sees normal shared final results even when more
  than one guest remains. Connection defeat must not replace the results.
- `active-loss`: requires at least three admitted players. All middle guests lose
  their actual links, leaving the host and last guest connected. Both survivors
  retain their drawings. All active screens pause and list every missing party;
  clocks/ink freeze. After the grace, dropped guests lose while the connected group
  resumes automatically without Ready and recognizes its preserved real ink.
- `host-loss`: host radio connections are held down during a match. Every guest and
  the host without connected peers must show connection defeat after the grace.
  Host identity stays fixed; no election or singleton victory is allowed.
- `spectator`: requires at least three admitted players. In Survival only the last
  guest remains blank and is eliminated. During the next round that spectator loses
  its link. A pre-drop observer asserts that remaining players never pause. Their
  clocks advance, real ONNX recognizes their ink and the spectator expires separately.
- `capacity`: requires five devices. Four complete normal verification;
  the fifth attempts to join the still-advertised full lobby. It must see actual
  rejection within 15 seconds, get no verification dialog and retain its own lobby.
  The four established rosters remain unchanged.

Normal matches also return the entire group to its lobby and kick the last guest.
That guest must receive a fresh own-lobby identity and must not automatically
rejoin; other identities stay stable. Every connection uses UI actions and actual
Nearby. Guests join one at a time, and the host lets each one in from the production
join request, which must show that guest's name. There are no fake recognition results
or production test overrides; drawing uses real input APIs and bundled ONNX.

`--case all` runs every applicable case for the selected group size and mode.
Random and Increasing omit the unsupported Survival cases. A fifth supplied serial adds capacity;
connection-loss tests need at least three players when a surviving group is required.
The runner stops at the first failure. Repeat normal Points/Survival for every
supported count/difficulty to build the full matrix; one passing invocation does
not imply coverage of other matrix cells.

Output defaults to `/tmp/kritzelguess-party-e2e`. Per-case reports record admitted
count, mode, hardware identities, all role states, per-round outcomes and barriers.
JSONL, English screenshots, instrumentation output and process-specific logcat are
collected for each device. `summary.json` records that invocation. Ordinary
`connectedDebugAndroidTest` skips this class without dedicated runner arguments.

Wi-Fi stays enabled because ADB may use it. Reports record
`internetDisabledByRunner: false`; success does not establish offline-router coverage.
The suite's availability is not evidence that every three/four/five-device matrix
cell has already been executed; record actual physical outcomes separately.
