# Nearby multiplayer and Google Play Families

**Closed.** The maintainer confirmed on 2026-12-19 that the current
implementation is the source of truth. No Google Play support follow-up is
planned. This records the project decision and makes no claim of Google approval.

## Current implementation

KritzelGuess is designed for ages **4+**. **Play together** is for players
aged **6+** who know each other and are in the same place.

- [PlayTogetherGate](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ui/PlayTogetherGate.kt)
  checks Google Play Age Signals and one-time rules acceptance before the
  lobby opens. See the [access decisions](age-check.md) for missing age ranges,
  verification and parental approval.
- [NearbyPermissions](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/multiplayer/NearbyPermissions.kt)
  defines the Bluetooth permissions the app requests directly. It also requests
  location on Android 12 and 12L, nearby Wi-Fi access on Android 13 and later,
  and local network access from Android 17.
- [NearbySessionRadio](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/multiplayer/NearbySessionRadio.kt)
  uses Nearby Connections for advertising and discovery. Keep the
  [privacy disclosures](privacy/review.md) about lobby visibility, temporary
  drawing replays and Google's device and connection diagnostics.

## References

- [Google Play Families policies](https://support.google.com/googleplay/android-developer/answer/9893335)
- [Nearby Connections permissions](https://developers.google.com/nearby/connections/android/get-started)
- [Nearby diagnostics and device controls](https://developers.google.com/nearby/connections/overview#data_collection)
- [Changes to automatic Wi-Fi and Bluetooth activation](https://developer.android.com/blog/posts/upcoming-changes-to-the-nearby-connections-api)

## Radio checks on 2026-12-12

The lobby began checking Bluetooth and Wi-Fi after runtime
permissions and before advertising or discovery. It offers Android settings
for each disabled radio and checks again on return. After a prompt, it waits
for two ready readings at least 500 ms apart. A rapid switch from Bluetooth to
Wi-Fi exposed a brief overlap in Android's reported states during which Play
services could start Nearby too early and turn Bluetooth back on.

An Android 16 Google APIs emulator test covered both switches off, each switch
off separately and both on. It verified both settings destinations, returning
without changing a switch and switching radios in quick succession. Advertising
and discovery started in the same lobby with both radios enabled and Wi-Fi
disconnected from all networks. This single-device check used a test age
decision. It did not test a connection between two physical devices.

The combined full family branch passed 195 unit tests, 86 affected emulator tests,
a real process-death check and three real ONNX capture journeys. The exact scope
is recorded in [validation.md](validation.md). Those checks do not establish
Google policy approval, live Family Link validation or children's freehand
recognition accuracy.
