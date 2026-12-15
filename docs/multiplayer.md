# Playing together nearby

Two to four people can play on separate Android phones or tablets. This feature
is for families, friends and schoolmates in the same place, ages 6+. Stay close
together, preferably in the same room, and within radio range of the host.
Walls, interference and device hardware affect the connection; there is no
guaranteed distance. The game does not offer remote internet matchmaking.
Play only with people you already know and who are physically present. The host
must check each joining nickname with that person and decline unfamiliar
requests. Pictures must be suitable for children; inappropriate content is
prohibited. The host can remove a player, and anyone can hide another player’s
drawings. Nearby discovery does not verify identities or relationships, and
drawings are not automatically moderated.

For taking turns on one shared device, choose **Points challenge** and select
the players after tapping **Play**. That does not need a connection to other
devices. The steps below are for **Play together**, where everyone has a device.

## What connection do we need?

- Turn on **Bluetooth and Wi-Fi on every device**. The app automatically chooses
  the available connection using Bluetooth, Bluetooth Low Energy and Wi-Fi.
- If a switch is off, **Play together** shows a button for its Android settings.
  Turn it on and return to the game. The lobby starts searching automatically
  once the available radios are on.
- **The devices do not need to be on the same Wi-Fi network.** A router, mobile
  data connection and internet access are not required for the local match.
- No manual Bluetooth pairing, personal hotspot setup or network address entry
  is needed. Connect through the lobby inside KritzelGuess.
- Install the same current app version on every device. Google Play services
  must be available on all participating devices.

## Availability

Google Play Age Signals checks access before the lobby opens. Only a Google age
range entirely below six blocks multiplayer by age; optional missing information
and valid ranges crossing six remain allowed. Existing Google restrictions still
apply to missing signals; malformed ranges offer Retry. A Google verification or approval block
shows an explanation with the reason, next steps, Retry and Back. Verification
may need internet even though the match itself uses local connections.

## Connect and start

1. Open **Play together** on all devices. Each device enters under its profile: the nickname and symbol chosen on the first start. They identify your lobby and stay fixed during the session; change them on the profile page, which opens from the home screen.
2. One person keeps their lobby open. Everyone else selects that lobby under
   **Nearby lobbies** and taps **Join**.
3. The host checks the guest’s nickname in the join request and taps **Let in**
   only when they recognize the person joining. The guest is not asked to confirm
   a connection code.
4. The host chooses the game format, difficulty and round settings. Guests tap
   **I’m ready**, then the host taps **Start**.
5. Keep the host device unlocked with the app open, and stay nearby throughout
   the game. A short connection loss triggers an automatic reconnection attempt.
   If the host does not return within 20 seconds, the match ends.

## Permissions and troubleshooting

Allow **Nearby devices** when Android asks. On Android 12 and 12L (API 31–32), device discovery also
needs location permission and the Location setting enabled. On newer Android
versions, allow nearby Wi-Fi or local-network access when requested. These
permissions let Android discover and connect to other players.

If the lobby does not appear, move closer and check Bluetooth, Wi-Fi, permissions
and, on Android 12 and 12L, Location. Reopen the lobby and check that all devices use the
same app version and have Google Play services available. If access was denied,
open the app settings from the multiplayer permission screen and allow it there.
Changing Wi-Fi networks or turning off a radio during play can interrupt a match.

The same instructions are available inside the app under **Connection & help**
in the permission screen, and through the information button in the lobby and in
**How to Play**. They are bundled with the app and available offline.

## Connection implementation

KritzelGuess uses Google Nearby Connections with the `P2P_STAR` strategy: the
other devices connect to the host. The SDK selects the underlying radio transport;
KritzelGuess does not provide a Bluetooth/Wi-Fi switch. The game checks device
discovery permissions and Google Play services availability before connecting.

See Google’s [Nearby Connections overview](https://developers.google.com/nearby/connections/overview),
[connection strategies](https://developers.google.com/nearby/connections/strategies)
and [Android permissions](https://developers.google.com/nearby/connections/android/get-started).
