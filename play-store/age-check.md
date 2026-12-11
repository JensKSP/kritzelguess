# Google Play age signals and multiplayer access

KritzelGuess uses Google Play Age Signals 0.0.6 before Play together or drawing
sharing. Nearby multiplayer is intended for families, friends and schoolmates
playing in the same place, preferably in the same room. Its minimum age is six;
solo and pass-and-play remain available for the overall ages-4+ audience.

## Access decisions

| Google response | Multiplayer behavior |
| --- | --- |
| Valid range entirely below six, such as 0–5 | Show the age explanation screen; keep the lobby closed |
| Valid range starting at six or older | Allow entry unless Google approval is blocked |
| Valid range crossing six, such as 0–12 | Allow entry unless Google change approval is blocked |
| Optional age absent | Allow entry unless a prior Google restriction is stored |
| Change approval pending or declined | Explain how a parent can review the significant-change request in Google Play or Family Link |
| Mandatory sharing without a usable signal | Explain how to complete verification or age sharing in Google Play |
| Invalid band, unknown sharing requirement or transient failure | Explain how to check internet and update Play Store/services, then offer Retry |
| Previously stored Google restriction without a new eligible response | Keep the verification explanation visible |

Drawing sharing honors Google verification and approval requirements but does
not use the multiplayer minimum age. Age ranges, sources and install identifiers
are not retained. Only the Google-block flag and one-time rules acceptance persist.

Google supplies ranges rather than an exact age. The app does not infer a precise
age from a range that crosses six. Optional missing signals, including an
installation not owned by Play, allow access unless an outstanding Google
restriction is stored. Mandatory verification and approval requirements still apply.
Optional sharing prompts are not repeatedly requested. Retrying an outstanding
Google restriction can request sharing again so a changed Family Link setting
can take effect. An interrupted check restores as Retry.

## People and pictures

Play only with people you already know and who are physically present. The host
checks nicknames in person before admitting new players. Playing with strangers
and sharing inappropriate content with children are outside the intended use.
Sexual, abusive or other inappropriate content is prohibited. Hosts can remove
players, and anyone can hide another player's drawings. Proximity does not verify
identity or relationships, and drawings are not automatically moderated.

## Explanation screen and rules

A blocked multiplayer request shows a full-screen explanation with the reason,
a short child-friendly message, a labelled For grown-ups section with next
steps, Retry and Back. The lobby and nearby advertising start only after
access succeeds and any unaccepted rules are confirmed. Pending rules restore as
Retry so Google status is checked again. After process death, saved multiplayer visibility
is treated as a request: Google is checked before the lobby is composed or its
session opens. A live grant stays only in an activity ViewModel, so configuration
changes keep an already validated session connected. Leaving clears that grant.
The drawing reminder asks players to
avoid inappropriate drawings or anything that makes others uncomfortable.
Existing `rules_version = 1` acceptance remains valid across rounds and restarts.

Google checks may need internet. The local match uses Nearby Connections with
`P2P_STAR`; joining requires a locally discovered lobby and host approval. There
is no remote matchmaking, lobby-code service or manual network-address entry.
See [connection help](../docs/multiplayer.md) and the separate pending
[Nearby release assessment](nearby-families-confirmation.md).

## Verification

- Unit tests cover the six-year boundary, crossing/unknown bands, Google approval,
  malformed ranges and mandatory sharing.
- Device tests cover Google's official `FakeAgeSignalsManager`, blocked-screen
  reasons, retry, Back, restoration, one-time rules and drawing sharing.
- Live supervised-account testing needs a Play-configured package and registered
  license tester. Fake responses do not establish live Google approval.

Sources: [Request age signals](https://developer.android.com/google/play/age-signals/request-age-signals)
and [API data handling](https://developer.android.com/google/play/age-signals/overview#data-safety),
checked 2026-12-11.
