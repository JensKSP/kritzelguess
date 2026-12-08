# Local multiplayer two-device E2E

The harness exercises real Nearby connections, real bundled ONNX recognition and
real replay transfer. It is not a fake-transport or simulated-recognition test.
Use two physically different devices. Current target devices are the ELN2_W29
tablet and the Samsung S25 (SM_S931B). The S25's wireless ADB service and its
`192.168.77.152:41803` TCP endpoint are two addresses for the same phone.
The runner checks hardware serials and refuses to count them as separate devices.

## Build and run

Build the isolated QA variant. Its application ID is
`de.koehlerspeyer.games.kritzelguess.qa`; its data is separate from the user's
production app. The runner validates both APK package IDs with `aapt2` before
installation. It clears only QA app data before each case.

```sh
GRADLE_USER_HOME=/tmp/kritzelguess-gradle \
ANDROID_HOME=/tmp/kritzelguess-android-sdk \
ANDROID_USER_HOME=/tmp/kritzelguess-android-user \
bash gradlew -PisolatedGameTest=true \
  :KritzelGuess:assembleDebug :KritzelGuess:assembleDebugAndroidTest

python3 tools/run_local_multiplayer_e2e.py \
  --adb /tmp/kritzelguess-android-sdk/platform-tools/adb \
  --host adb-A4XDCP5319402408-n6w1dG._adb-tls-connect._tcp \
  --guest adb-RZCY11G78CL-N5tpL0._adb-tls-connect._tcp \
  --case all
```

Defaults use those same endpoints. If the wireless service suffix changes, the
runner can match the hardware identifier in a new connected service name. Use
`--host` and `--guest` to override explicitly. Both devices must be unlocked and
available to the same ADB server. They need Google Play services and usable radios.
The runner grants the declared Nearby permissions for each Android version.
The test changes only the QA app's locale to English.

`--skip-install` uses already installed QA APKs. `--app-apk` and `--test-apk`
override artifact paths. `--case points`, `--case survival` or `--case isolation` runs one case.
`--timeout` sets the per-case watchdog in seconds (default 600).

## Tested behavior

Both instrumentation processes run simultaneously. Each uses UI actions to open
Play together, rename its automatically created lobby, join, compare/confirm the
connection, mark Ready, start, advance, return to the lobby and remove a player.
The host-side runner reads the actual code shown on both devices and releases
confirmation only when the four digits match. It does not silently accept a code
on one device or bypass the production verification dialog.

Before setting up either match, both devices register connection-state observers.
The host drops the real Nearby guest endpoint while preserving Wi-Fi and ADB.
Both must observe a disconnection and then recover the same host/player identities,
with two connected slots and no new verification dialog. A runner barrier prevents
settings or readiness from advancing until both sides have verified recovery.

Points Challenge uses three Easy rounds with a 30-second budget:

1. The host traces a real bundled reference; the guest leaves its canvas blank.
   The test verifies one recognition does not end the round, waits for timeout,
   and checks that both devices receive a nonempty host replay and display the grid.
   During this round, real Nearby endpoints are held down briefly on both devices.
   Both screens must identify the missing peer, drawing clocks and ink must freeze,
   and both must resume automatically after the real link returns. No Ready button
   is used. After the reveal, neither device presses Next: the next round must
   advance automatically within the 20-second ready window plus model preparation.
2. Both devices trace their common object. Both must be recognized by the real
   model, and the shared round must end before its deadline.
3. Both canvases stay blank. The round must end at timeout and show the bundled
   example instead of the player replay grid.

Survival uses one Easy, 30-second round: host draws, guest stays blank. After the
shared reveal, the guest must be eliminated and the host must be the survivor.
Both devices inspect match results before the runner releases the next barrier.
For each case, the host then returns the group to the lobby, removes the guest,
and the guest must return to its own lobby without automatically rejoining.

The separate `isolation` case starts a real two-device match, then repeatedly
tears down actual Nearby endpoints on both devices without changing Wi-Fi or ADB.
With the guest missing its host connection and the host missing its only guest,
both must show the explicit loser screen after twenty seconds, list the missing
player and remain on that screen. Neither device promotes a new host or declares
a singleton victory.

The later three/four-device stage must verify that the host plus a connected
spectator permits a lone active drawing player to continue, while a host with no
connected member loses. Disconnecting only an eliminated guest must leave the
connected group's drawing clock and replay running while showing its missing
nickname. A guest-only connection never substitutes for its missing host link.
Permanent host loss must end the match for all guests after twenty seconds, with
no migration. If the host is eliminated in Survival, all connected devices must
show normal shared results and never prepare another round.

The drawing helper is instrumentation-only. It reconstructs the actual reference
image as paced horizontal ink runs through `GameViewModel.begin`, `point` and
`finish`. The production sampler, guess cadence, drawing document, recorder and
ONNX model run unchanged. There are no production recognition overrides or cheats.
If reconstruction is not recognized, the case fails with the actual guess history;
it must not be repaired by substituting a fake recognition result.

## Evidence and limits

The default output directory is `/tmp/kritzelguess-multiplayer-e2e`. Each case
writes its own `report.json`, two instrumentation logs, device-local JSONL/status
snapshots, English screenshots and per-test-process logcat. `summary.json` reports
all requested cases. Status includes device model/API, common target ID, actual
recognition guesses and times, round outcomes, replay event counts and observed
round-end times. The report records whether all cross-device barriers completed.

This test drives drawing input APIs, rather than synthesizing finger motion on
both canvases. Separate touch instrumentation still covers gesture handling.
It validates two physical devices; it does not prove four-device capacity or all
manufacturer combinations.

The runner preserves Wi-Fi because these devices use wireless ADB. It does not
turn off mobile data, alter router internet access or claim a verified offline
network. `internetDisabledByRunner` is explicitly false in reports. Repeat on a
WLAN without internet, with mobile data disabled, to validate offline conditions;
keep an ADB connection available. Never infer offline coverage from a passing
local-network run alone.

Ordinary `connectedDebugAndroidTest` runs skip this class without the explicit
`role`, `case` and shared `runId` arguments. Always use the paired runner for this
class; starting just one side will deliberately wait for the other device.
