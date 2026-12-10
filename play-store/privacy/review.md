# EU and German privacy review — 2026-12-10

Status: review draft; publication is blocked by the open items below. This record
is not an assertion of GDPR compliance or an approved age rating.

## Owner instructions

The game is free, intended for ages four and older, and planned for broad
availability with justified country exclusions. There is no Play Console account
yet. Run no advertising, developer-operated analytics, account or cloud-game
service. Limit application processing to local
settings, saved results and data necessary for nearby play.

The owner confirmed that the initial release preparation retains Google Nearby,
with its diagnostics disclosed and child/privacy publication approval left open.
Transport replacement is not part of this release-preparation change.

On 2026-12-10, the owner requested replacing the blanket 16+ gate with
parent-controlled nearby play and drawing sharing. Both permissions default to
off. Adult setup uses a local birth-date declaration and PIN; there is no child
age question. Solo and pass-and-play remain available without this setup.
Google Play restrictions remain independent. Implementation, regional checks,
SDK publication blockers and live license-tester limitations are documented in
[Parent controls](../parental-controls.md) and [Play signals](../age-check.md).

The owner supplied these public provider details on 2026-12-09:

- Provider: Koehler, Jens.
- Publication address: c/o Impressumservice Dein-Impressum, Stettiner Str. 41,
  35410 Hungen.
- Email for privacy, support and provider enquiries: anliegen.jk@koehler-speyer.de.

The [German imprint draft](../legal/imprint-de.html) contains the supplied details.
Hosting/domain selection remains open; the address has not been used for any
account registration or independently certified as satisfying provider obligations.

The family-safety chat owns the proposal's store/privacy age and parent wording.
Current main and the adjacent source fixes retain the 16+ feature gate; their
disclosures must match that behavior until the parent proposal is reviewed and
merged. The overall target remains ages four and older. Preserve the adjacent
release-fix chat's local checkpoint disclosure when integrating: saved
interrupted local drawings/history and temporary nearby replays have different
retention. Integrate the notice with its persistence implementation before release.

## Audited processing and recipients

| Processing | Purpose and recipient | Storage/deletion |
| --- | --- | --- |
| Nickname, host-derived lobby name and chosen symbol | Nearby discovery; visible to devices within radio range before joining | Nickname/symbol in app-private preferences; clear storage/uninstall to delete |
| Random discovery session/player IDs | Identify nearby advertisements and the local roster; IDs accompany discovery before admission; no advertising ID | New IDs when opening a session; radio-session IDs are temporary, while player IDs may also enter the saved match state below |
| Match/player/owner IDs in the last-match cache | Associate the locally saved interrupted/finished game and identify the local player; app-private storage | Retained until overwritten by a later cached match, clear storage or uninstall; leaving only clears the active marker |
| Reconnect credentials | Authenticate and restore an admitted local connection; not public discovery metadata | Temporary local session state; exchanged with the admitted peer |
| Match settings, clock/game events and results | Coordinate the requested game; confirmed lobby devices | Local finalized results may remain until clear storage/uninstall |
| Drawings and recognition | Bundled local ONNX model; no developer server or model training | Interrupted local games, including drawing and recognition history, are saved in app-private storage until End Game deletes the checkpoint; nearby replays remain temporary and are received only by confirmed lobby peers |
| High scores and preferences | Requested local scoreboard and settings; no developer access | App-private storage; no cloud backup/device transfer |
| Support email, if voluntarily sent | Answer the sender; developer and the selected email providers | Keep only while needed to handle the request or required by law |
| ONNX telemetry | Not required for gameplay | Disabled before native startup; SDK initializer removed and covered by tests |
| Play Age Signals request | Google Play supplies a shared age band and approval status before nearby play or drawing sharing; sharing is controlled in Google Play/Family Link and the request may need internet | Responses are used in memory; the app retains no age bands, age sources or install IDs; see Google's Age Signals documentation below |
| Parent permissions, PIN and attempt limit | Let adults independently enable nearby play and external sharing; app-private preferences, no developer access | Salted PBKDF2 PIN hash, choices and failed-attempt lock persist; adult birth date is checked locally and discarded; no raw PIN persists; clear storage/uninstall resets controls and erases saved games/scores |
| Google block and rules acceptance | Respect Google restrictions and remember the one-time reminder | Only `google_blocked` and `rules_version` persist; legacy manual eligibility is never used; no age band, birth date or Google install ID persists |
| Google Nearby diagnostics | Google's documented performance/device analytics | Controlled by Android Google Usage & diagnostics; not covered by the ONNX switch |
| Public privacy-page access | Serve the page; chosen host processes request metadata such as IP addresses | Hosting provider, retention and transfer arrangements still to be selected |

Pseudonyms and random IDs can still be personal data. Do not equate local
processing, encryption or lack of a developer server with anonymity. Android
permission grants are not a blanket GDPR consent. Replays are disclosed as
necessary optional multiplayer sharing; no public feed or internet matchmaking
is implemented. A device owner can see local saved names and game results.

The lobby name is the host’s nickname, not a separately registered online identity.
`NearbySessionRadio` advertises the name, symbol, player ID and session ID;
`NearbyMultiplayerSession.open` creates fresh random IDs for a new session.

`MultiplayerResultCache` persists the encoded `last_match` and `owner_id`.
`clearActiveMarker()` leaves those values intact; the cached state contains IDs,
names and round/result details, without drawing replay events or reconnect secrets.
Do not describe every random identifier as memory-only or erased at session exit.

Returning to the lobby or closing the session clears queued replay frames and
requests cancellation of active Nearby replay payloads, preserving control frames.
Late callbacks from cancelled replay payloads are ignored. Already received data
on other devices cannot be recalled by clearing the local app.

## Legal assessment to complete before publication

- Verify the provider disclosures for publication using the owner-supplied
  service-provider address and email above. The app contact email is updated in
  all locales. The owner chose to omit the telephone number. Assess the applicable
  provider and communication requirements before submission; this preparation
  does not certify that email alone satisfies them or verify the provider identity.
- Document the specific Article 6 GDPR basis for each operation and, where
  relevant, the Article 6(1)(f) balancing assessment. The intended audience includes
  young children; do not assume a child's valid contract or informed consent.
- Assess strictly necessary local storage/access against section 25(2) TDDDG;
  optional diagnostics do not become necessary merely because an SDK includes them.
- The current Nearby SDK documents diagnostics and offers a device-level control.
  No supported per-app opt-out was established in the reviewed documentation.
  Before child-directed distribution, verify the exact SDK's child-service terms,
  diagnostics, international transfers and current Families requirements, including
  Companion Device Manager and Android 12/12L location permissions. The parent
  PIN is not SDK approval or evidence of statutory verifiable consent. If the
  required guarantee is no third-party analytics, the present SDK cannot simply be
  described as meeting it. The owner chose to retain Nearby for now, disclose its
  diagnostics and leave child/privacy release approval pending; any future verified
  control or transport replacement needs separate validation.
- Assess Article 8 GDPR if any information-society processing relies on consent,
  including verifiable parental authorization where applicable. Permission prompts,
  a simple parent checkbox or choosing a nickname do not establish that evidence.
- Explain access, rectification, erasure, restriction, portability where applicable,
  objection and consent withdrawal, response handling and the right to complain to
  a supervisory authority. Explain that the developer cannot remotely retrieve or
  erase local-only gameplay data. Do not demand unnecessary drawings or identity
  documents to handle a request.
- Select and disclose the public hosting/email providers, access-log retention,
  processors and any non-EEA transfer safeguards. The HTML has no third-party
  scripts, fonts, trackers or cookies; that does not eliminate host access logs.
- Finalize a child-readable explanation and verify every translated policy against
  the final processing design. Ensure Console declarations match all shipped SDKs.
- Worldwide distribution also requires checking applicable local child/privacy
  requirements; GDPR-only analysis does not establish worldwide compliance.

## Use of Google references

The owner requests direct references to Google's documentation wherever suitable.
The web notices link the SDK-specific Nearby data collection disclosure, Android's
Usage & diagnostics instructions, Play Age Signals data handling, and Google's
Privacy Policy. The latter covers
Google's general practices, rights, retention and international-transfer details.
Keep the app's specific recipients/data, controller, purposes, legal bases and
rights information in its own notice. A third-party link alone does not establish
this app's compliance, child-service approval or a per-app diagnostic opt-out.
External documents are loaded only when a reader follows a link; do not embed
third-party scripts, frames or tracking resources in the privacy page.

## Primary sources checked

- [GDPR, especially Articles 5, 6, 8, 12–22 and 44–49](https://eur-lex.europa.eu/eli/reg/2016/679/oj)
- [Section 25 TDDDG](https://www.gesetze-im-internet.de/ttdsg/__25.html)
- [Section 5 DDG](https://www.gesetze-im-internet.de/ddg/__5.html)
- [Play Age Signals data handling](https://developer.android.com/google/play/age-signals/overview#data-safety)
- [Nearby data collection](https://developers.google.com/nearby/connections/overview#data_collection)
- [Families data practices](https://support.google.com/googleplay/android-developer/answer/11043825)
- [Google Play Families policy](https://support.google.com/googleplay/android-developer/answer/9893335)

The existing in-app policy and generated HTML remain factual processing notices,
not a completed legal declaration for the intended child audience. Retain the
publication block until the specific decisions above are resolved.

Additional Google references: [Usage & diagnostics](https://support.google.com/accounts/answer/6078260)
and [Google Privacy Policy](https://policies.google.com/privacy).
