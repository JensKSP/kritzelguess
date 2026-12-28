# Play Console declaration worksheet

Prepared from the app and owner decisions on 2026-12-09. These are reviewable answers, not submitted forms.
Use the wording currently shown by Play Console; do not guess an age rating.

## App setup

| Field | Prepared value |
| --- | --- |
| App name | KritzelGuess |
| Package | `de.koehlerspeyer.games.kritzelguess` |
| Default language | English (United States), `en-US` |
| Type | Game |
| Suggested category | Casual |
| Price | Free; owner confirmed 2026-12-09 |
| Countries | Broad availability with reviewed exclusions; no final country selection; see `legal/release-review.md` |
| Public developer email for Fred's Games | fredsgames@koehler-speyer.de |
| KritzelGuess support and tester feedback | kritzelguess@koehler-speyer.de |
| Privacy policy URL | [Public KritzelGuess privacy policy](https://koehler-speyer.de/fredsgames/kritzelguess/privacy/) |
| Advertising | No ads; no advertising SDK or advertising ID permission |
| App access | All functionality available without credentials or membership |
| Login/account creation | None; player nicknames are local game labels, not accounts |
| Payments/subscriptions | None inside the app |
| News, government, health, financial services | No such functionality |
| Foreground service declarations | `connectedDevice` for an established nearby multiplayer session; visible notification with Leave action. The form needs a description, the user impact of an interruption and a video link; the video must show the in-app setup and the device interaction, not system settings |

## Data safety

- Reassess the Data safety form for the multiplayer build; the former blanket
  **No collection/sharing** answer is no longer a prepared answer for this package.
- Optional nearby play exchanges nicknames, game events, results and drawing replays
  with confirmed local lobby participants. It uses no game backend or online account.
- Discovery also advertises the host-derived lobby name, symbol and random player/
  session IDs to nearby devices before admission. Reconnect credentials support
  admitted local connections. See the [processing inventory](privacy/review.md).
- ONNX Runtime telemetry is explicitly disabled before initialization; the merged
  manifest must not contain its telemetry initializer.
- Google documents Nearby device/connection diagnostics, controlled by the device's
  Google Usage & diagnostics setting. Check the exact SDK's published disclosures.
- Include relevant SDK data types/purposes and applicable local peer-sharing treatment
  under the current Console guidance; verify actual distributed-build behavior.
- Solo/pass-and-play drawings and recognition stay on-device and are not uploaded
  to a game server or used for model training. The app has no advertisements.
- App-private storage contains nicknames, scores, finalized game details and
  preferences, including the chosen nearby symbol. A suspended local game also
  saves its drawing, recognition history, results and remaining time until the
  game is ended. The picture journey stores its drawings and stars. **Options** can
  delete all of this and reset the game. The nickname and symbol are
  advertised nearby as the player's lobby. Replay data is temporary session data. Other users of the device
  can see saved player names and results through the game UI.
- Android cloud backup/device transfer remain excluded. Local deletion: Android
  Settings → Apps → KritzelGuess → Storage → Clear storage. This does not erase
  results already received by another player.
- There are no game accounts. Support email uses the user's separate mail provider.
- Do not claim an independent security audit or Play security badge. The Nearby
  transport documents encrypted connections; confirm every distributed transport.

Sources: [Nearby SDK diagnostics](https://developers.google.com/nearby/connections/overview)
and [Play Data safety guidance](https://support.google.com/googleplay/android-developer/answer/10787469).
These are review notes, not submitted forms; final answers must reflect all distributed builds.

## Target audience and content rating

**Owner intends ages 4 and older, including children** (2026-12-09). This is a target audience decision, not an awarded content rating. Map the intended audience to Console age bands after verifying suitability, including the ages-5-and-under band. Do not select every age group merely because the game is broadly accessible. Prompts are available in eleven languages and the
game requires reading and timed drawing. If children are included, review the
[Families requirements](https://support.google.com/googleplay/android-developer/answer/9893335).
The app has no ads or public social messaging. Optional local multiplayer shares
player-created drawings and session labels with nearby lobby participants; account
for this interaction and the SDK diagnostics when completing the audience forms.

**Play together** is intended for ages six and older. Use the
[current Nearby implementation](nearby-families-confirmation.md) for Bluetooth,
Wi-Fi and location declarations. The [access decisions](age-check.md) describe
how the app handles Google Play Age Signals and parental approval.

Answer the IARC questionnaire from the actual content:

- No combat, depiction of injury, sexual content, gambling, cash prizes or purchases.
- Multiplayer includes encrypted nearby sharing of player-created drawing replays,
  nicknames and match results. There is no public online feed or matchmaking backend.
  Answer interaction and user-content questions from this actual behavior.
- The 950-object catalogue retains prompts such as **ice axe, knife,
  rifle, sword and syringe**. Recognition bundle 2.0.0 replaces the explicit alcohol,
  death/horror, sutured-wound and slot-machine entries. The beer player symbols are
  replaced too. Read the questions about weapons and disturbing content carefully;
  do not blindly answer every item "No".
- There are no instructions encouraging violence, alcohol consumption or drug use.
- Google/IARC determines the resulting age rating. Do not promise PEGI 3 or ESRB Everyone.
- The app classifies sketches; it does not generate open-ended text, imagery or conversation.

## App access / reviewer instructions

On the first start, enter a nickname and pick a symbol. The home screen leads to three parts of the game.

**Play** opens the picture journey, a map with six places. The farm is open from the start. Tap a yellow shape in its picture, choose an easy, medium or difficult object and draw it. Easy drawings have no clock; the others give you 60 seconds from the first line. A recognized drawing earns one to three stars and appears in the picture. Six filled spots open the next place.

**Quick game** offers the timed formats. In Points challenge, choose a difficulty and draw three objects. Take turns is the same game for two to four people on one device. Scores from all difficulties share one local top ten. In All you can draw, choose a difficulty. Each correct guess extends the streak. A skip or timeout ends it. Each difficulty has its own local top ten.

**Play together** is the game with nearby devices described next.

For nearby play, choose Play together on each device. If Google Play reports
an age range entirely below six, or requires verification or approval, an
explanation screen describes the reason and next steps. Missing optional ages
remain allowed unless a prior Google restriction is stored; malformed ranges
offer Retry. Once access succeeds, accept the one-time rules,
grant nearby-device permissions, join a discovered lobby and let the host approve
the guest by nickname. The host can remove
guests and choose match settings. Guests mark Ready; the host starts a common-object
match. Each device performs its own recognition; results and drawing replays are
shared locally. No account or internet is required to play.

In a quick game, tap Start to reveal the object, then draw it without letters. How to Play opens the guide for the selected format. All parts of the game use the bundled ViTamin-S model offline. The difficulty determines the drawing prompts. Each sketch is compared with all 950 objects. The privacy policy, model notice and artwork credits are available offline under About.

## Owner information

The owner confirmed that no Play Console developer account exists yet (2026-12-09). Account registration, payment, identity/device verification and the applicable testing track must be completed by the owner. Never report an uploaded or reviewed Play release before this exists.


Complete identity and device verification with your own accurate details. Decide
personal vs organization account, distribution countries, pricing and any trader
status/contact disclosures requested for those countries. These are not inferred
from the repository and have not been submitted.

The owner supplied the public provider details: Koehler, Jens, c/o Impressumservice
Dein-Impressum, Stettiner Str. 41, 35410 Hungen. The official contact email
is in the [German imprint draft](legal/imprint-de.html). Use the two addresses
in App setup for the public developer profile and app support.
Use accurate identity-verification details as required by Google; these public
provider details have not been submitted to or verified by Google through this
preparation.

A suspended local game saves its drawing, recognition history, results and remaining time in private `local-game.gz` until End Game. This checkpoint is excluded from backup and is not sent to the developer.
