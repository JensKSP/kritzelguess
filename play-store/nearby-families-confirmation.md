# Nearby / Families coordination — 2026-12-10

Status: pending Google Play confirmation. The user authorized sharing this record
with the Play Store review chat `01a261a8-bc05-74d3-bcfd-7c61ae06bff6`.
No question has been submitted to Google Play by this change.

## User decisions and integration boundary

- Preserve the overall ages-four-and-older target. Do not raise it to resolve a
  transport or SDK question.
- Keep existing Nearby multiplayer. The user selected: “Keep nearby multiplayer;
  leave this specific policy question for Google Play confirmation”.
- Keep disclosures accurate for the build being shipped: current main and the
  adjacent source fixes retain nearby play/sharing for ages 16+ without changing
  the overall ages-4+ target. The adjacent chat owns that current-main disclosure.
- The family-safety chat owns the parent-permission proposal's store/privacy
  wording. Update the public disclosure with that proposal when reviewed and
  merged; do not describe the unmerged proposal as current-main behavior.
- Parent-controlled child play on `codex/stable-recognition-feedback` remains
  unmerged and subject to normal review. Parent permission alone is not proof of
  Nearby child-service approval. An answer about the current 16+ design cannot
  approve child access by implication.
- Real-player recognition is a separate concern. Paced synthetic reference traces,
  emulator checks and store captures do not establish children's freehand accuracy.

The adjacent review chat owns pause confirmation, completed-score persistence,
process-death restoration, audio focus/background audio and stale writing-detection
instructions in `/home/jens/Projects/kritzelguess`. The family-safety chat owns
the proposed store/privacy age and parent wording, including merging the
checkpoint disclosure from that chat into all nine privacy strings and the
generated English notice. The adjacent chat keeps current-main wording accurate
until the proposal is reviewed and merged.

Interrupted local games, including drawing and recognition history, are saved
privately until End Game deletes the checkpoint. Nearby replays remain temporary.
Retain both disclosures alongside the parent-permission wording. The persistence
implementation remains owned by the adjacent chat: this branch's notice update
must be integrated with that code before release.

Edits remain in `/home/jens/.codex/worktrees/recognition-feedback/kritzelguess`.
Do not overwrite the adjacent chat's in-progress files. Earlier family changes
overlap in app navigation, round-result UI, privacy resources and store
descriptions; reconcile those explicitly when integrating the branches.

For this wording-only update, the family-safety chat does not use or reconfigure
`emulator-5554`; it is available for the adjacent chat's `.releasefix.qa` package.
Distinct package IDs isolate app data, not display, rotation, locale or emulator
resources. Coordinate any later device use before starting instrumentation.

## Google sources rechecked

1. **Nearby Connections remains current.** The
   [Android setup guide](https://developers.google.com/nearby/connections/android/get-started),
   updated October 29, 2026, documents runtime Bluetooth permissions and Android
   17 local-network access. It does not document a CDM association integration.
2. **Nearby Messages is the separate deprecated product.** Its
   [overview](https://developers.google.com/nearby/messages/overview) directs
   developers to Connections. Do not transfer that deprecation to Connections.
3. **Families clauses must be considered separately.** The
   [policy](https://support.google.com/googleplay/android-developer/answer/9893335)
   requires CDM for Bluetooth requests, except when targeting only incompatible
   operating systems. Separately, mixed-audience apps may put APIs/SDKs unsuitable
   for children behind a neutral age screen or avoid collecting child data.
   No explicit resolution of the interaction between these clauses for the
   submitted 16+ scenario was established in the checked sources. This is an open
   interpretation, not a confirmed rejection or evidence requiring replacement.
4. **Radio enablement is changing.** Google's
   [July 20, 2026 announcement](https://developer.android.com/blog/posts/upcoming-changes-to-the-nearby-connections-api)
   schedules removal of automatic Wi-Fi/Bluetooth enablement for late 2026.
   Apps must check required radios and prompt users to enable them manually.
5. **Diagnostics remain device-controlled.** The
   [Connections data-collection section](https://developers.google.com/nearby/connections/overview#data_collection)
   documents performance/device analytics and Android's Usage & diagnostics
   control. Neither a feature age gate nor a parent PIN demonstrates an app-level
   diagnostic opt-out.

## Questions for Google Play

| Build scenario | Nearby play and sharing | Store/privacy disclosure |
| --- | --- | --- |
| Current main and the adjacent source fixes | Existing 16+ gate and transport retained | State that feature restriction; preserve the overall ages-4+ target |
| Unmerged parent-control proposal | Adult-managed feature permissions; Google restrictions remain independent | Keep proposed wording on this branch; publish it with the reviewed/merged behavior |

The following is the user's exact supplied question for the current 16+
architecture. Its assumptions must match the build submitted for review. It does
not describe the parent-control proposal and cannot serve as the only question
about child access in that proposal.

> For an Android 12+ mixed-audience drawing game intended for ages 4+, where a neutral age screen prevents anyone under 16 or of unknown age from initializing Nearby Connections or requesting Bluetooth access, does the Families CDM requirement still require a CDM association flow for the adult-only multiplayer feature? Google's Nearby integration guide requires direct runtime Bluetooth permission requests and provides no documented CDM integration.

The proposed alternative needs a separate answer:

> If nearby drawing exchange is instead available to children after a local adult
> birth-date declaration and PIN-controlled feature permission, what requirements
> apply to CDM association, Nearby Connections child-service eligibility, SDK
> diagnostics and Android 12/12L location permission? What additional controls or
> consent evidence would Google Play require for this ages-4+ mixed-audience app?

Keep the feature, the truthful diagnostics disclosure and the pending policy
question. Do not claim either architecture approved or rejected without evidence.
Retain the truthful current-main 16+ feature disclosure until the parent proposal
is reviewed and merged, then update it with the new behavior. The CDM/SDK policy
question remains separate in both scenarios.
Record Google's response, date, case reference and the exact reviewed app build
before changing the release decision.

## Radio workflow and validation follow-up

Current connection help tells players to enable Bluetooth and Wi-Fi. The checked
`NearbySessionRadio.start` verifies runtime permissions and reports advertising
or discovery failures; it has no explicit radio-state preflight. This document
therefore does not claim that the late-2026 radio workflow has been implemented
or validated. Coordinate an explicit check/prompt and radios-off device test
before claiming readiness for that change; retain manual radio control.

The parent proposal's 192 unit tests, 52 affected emulator tests and three real
ONNX capture journeys verify implementation behavior. They are not Google policy
approval, live Family Link validation or a real-player recognition study.
