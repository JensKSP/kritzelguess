# Play together on emulators

Several emulators can play together over real Nearby Connections. The Android
emulator links them through `netsimd`, its virtual Bluetooth and Wi-Fi. The two
multiplayer runners accept emulators and tell them apart by their AVD name.

## Start the emulators

Install the `emulator` package and a Google APIs system image, for example
`system-images;android-36;google_apis;x86_64`. Nearby needs Google Play services,
so a plain AOSP image does not work. A Google Play image has no `su`, which the setup
below needs. If `netsimd` is missing next to the `emulator` binary, reinstall the
package.

Create one AVD per player and start each on its own port. Five emulators with 4 GB
of memory each cover every case, including the rejected fifth player.

```sh
for player in 1 2 3 4 5; do
  echo no | avdmanager create avd --name "party$player" \
    --package "system-images;android-36;google_apis;x86_64" --device pixel_6
  emulator -avd "party$player" -port $((5600 + 2 * player)) -memory 4096 \
    -no-window -no-audio -no-snapshot -gpu swiftshader_indirect &
done
```

When all of them have started, keep system messages from covering the game:

```sh
for player in 1 2 3 4 5; do
  adb -s "emulator-$((5600 + 2 * player))" shell \
    "settings put global hide_error_dialogs 1;
     settings put secure immersive_mode_confirmations confirmed;
     svc power stayon true"
done
```

For three or more players, also forbid Wi-Fi Direct once on every emulator. The
[reason](#virtual-wi-fi) is below. The setting stays until you run the same command
with `0`, which the two-device guide needs for its reconnect check:

```sh
for player in 1 2 3 4 5; do
  adb -s "emulator-$((5600 + 2 * player))" shell \
    su 0 pm set-user-restriction no_wifi_direct 1
done
```

Then run the suites with these serials as described in the
[two-device guide](local-multiplayer-e2e.md) and the
[party guide](local-multiplayer-party-e2e.md):

```sh
python3 tools/run_local_multiplayer_party_e2e.py --case normal-points \
  --devices emulator-5602 emulator-5604 emulator-5606 emulator-5608
```

## Virtual Wi-Fi

The virtual Wi-Fi cannot host a hotspot and stay connected at the same time. When
Nearby changes to a hotspot, the host's Wi-Fi goes off and can stay off after a
dropped link. The game then asks the player to turn on Wi-Fi. For this reason, the
runners restart Google Play services and the Wi-Fi of every emulator before each case.

Without the restriction above, Nearby can also change between Wi-Fi Direct and a
hotspot, which drops guests in the middle of a match. The radios of physical devices are
never changed.

## Limits

Emulators cover the lobby, the shared match, recognition, replays and recovery. They
do not show radio range, the behavior of individual manufacturers or Google Play's
access check. The reports name how many devices and emulators took part. Test a
release on physical devices as well.
