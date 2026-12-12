# Nearby / Families coordination — 2026-12-10

Status: pending Google Play confirmation. The user authorized sharing this record
with the Play Store review chat `01a261a8-bc05-74d3-bcfd-7c61ae06bff6`.
No question has been submitted to Google Play by this change.

## Product decision and ownership

KritzelGuess is designed for ages **4+** overall. Nearby multiplayer is for
families, friends and schoolmates in the same place, ages **6+**. Keep Nearby
Connections. Google Play Age Signals supplies age and approval status: only a
range entirely below six is blocked by age. Missing optional ages remain allowed
unless a prior Google restriction is stored; malformed ranges offer Retry.
Google verification and change-approval requirements still apply. The explanation screen gives
blocked players a reason and steps to resolve the restriction.

The target audience and transport remain unchanged. The pending SDK/CDM policy
question is separate from the Google access check. Neither approval nor rejection
is claimed without evidence. See [the access behavior](age-check.md).

The adjacent review chat owns pause confirmation, completed-score persistence,
process-death restoration, audio focus/background audio and stale writing-detection
instructions in `/home/jens/Projects/kritzelguess`. Preserve its source changes.
The combined privacy notices retain interrupted local games, including drawing
and recognition history, privately until End Game deletes the checkpoint.
Nearby replays remain temporary. The full family branch now includes the
persistence implementation and matching notices; validate the combined release
head before publication.

Family edits remain in
`/home/jens/.codex/worktrees/recognition-feedback/kritzelguess`. Do not overwrite
the adjacent chat's in-progress files. Reconcile navigation, round-result UI,
privacy resources and store descriptions explicitly when integrating branches.
The adjacent chat may use `emulator-5554` with `.releasefix.qa`; this wording update
does not use or reconfigure it. Distinct packages isolate app data, not shared
display, rotation, locale or emulator resources. Coordinate later device use.

## Google sources checked

1. **Nearby Connections remains current.** The
   [Android setup guide](https://developers.google.com/nearby/connections/android/get-started),
   updated October 29, 2026, documents runtime Bluetooth permissions and Android
   17 local-network access. It does not document a CDM association integration.
2. **Nearby Messages is the separate deprecated product.** Its
   [overview](https://developers.google.com/nearby/messages/overview) directs
   developers to Connections. Do not transfer that deprecation to Connections.
3. **Families requirements need separate assessment.** The
   [policy](https://support.google.com/googleplay/android-developer/answer/9893335)
   requires CDM for Bluetooth requests, except when targeting only incompatible
   operating systems. It separately regulates child-directed SDK use and social
   features. The applicable Nearby/CDM implementation for this nearby
   game needs Google Play confirmation. No architecture is declared approved or
   rejected, and the checked evidence does not require transport replacement.
4. **Radio enablement is changing.** Google's
   [July 20, 2026 announcement](https://developer.android.com/blog/posts/upcoming-changes-to-the-nearby-connections-api)
   schedules removal of automatic Wi-Fi/Bluetooth enablement for late 2026.
   Apps must check required radios and prompt users to enable them manually.
5. **Diagnostics remain device-controlled.** The
   [Connections data-collection section](https://developers.google.com/nearby/connections/overview#data_collection)
   documents performance/device analytics and Android's Usage & diagnostics
   control. No app-level diagnostic opt-out is established here.

## Question for Google Play

> For an Android 12+ mixed-audience drawing game designed for ages 4+, with
> nearby multiplayer intended for families, friends and schoolmates in the same
> place, ages 6+, and access based on Google Play Age Signals, how should the
> Families CDM requirement be implemented with Nearby Connections? Google's setup guide uses
> direct runtime Bluetooth permission requests and provides no documented CDM
> integration. What requirements apply to child-service SDK eligibility,
> diagnostics, Android 12/12L location permission and any additional parental
> consent evidence for this design?

Keep the feature, truthful diagnostics disclosure and pending policy question.
Record Google's response, date, case reference and exact reviewed app build
before changing the release decision. Google access signals alone do not resolve
these SDK requirements.

## Validation follow-up

On 2026-12-12, the lobby began checking Bluetooth and Wi-Fi after runtime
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
decision. It did not test a connection between two physical devices or resolve
the Families questions above.

The combined full family branch passed 195 unit tests, 86 affected emulator tests,
a real process-death check and three real ONNX capture journeys. The exact scope
is recorded in [validation.md](validation.md). Those checks do not establish
Google policy approval, live Family Link validation or children's freehand
recognition accuracy.
