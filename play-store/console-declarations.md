# Play Console declaration worksheet

Prepared from the app on 2026-12-03. These are reviewable answers, not submitted forms.
Use the wording currently shown by Play Console; do not guess an age rating.

## App setup

| Field | Prepared value |
| --- | --- |
| App name | KritzelGuess |
| Package | `de.koehlerspeyer.games.kritzelguess` |
| Default language | English (United States), `en-US` |
| Type | Game |
| Suggested category | Casual |
| Price | Pending owner decision; listing draft assumes free |
| Countries | Owner chooses distribution countries in Console |
| Support email | jens+kritzelguess@koehler-speyer.de |
| Privacy policy URL | Pending public hosting of `privacy/index.html` |
| Advertising | No ads; no advertising SDK or advertising ID permission |
| App access | All functionality available without credentials or membership |
| Login/account creation | None; player nicknames are local game labels, not accounts |
| Payments/subscriptions | None inside the app |
| News, government, health, financial services | No such functionality |
| Foreground service declarations | No foreground service permissions in the prepared package |

## Data safety

- Collection or sharing of required user data types: **No** for this build.
- The app has no Internet permission, networking implementation, advertising or analytics.
- Drawings and predictions are processed in memory on the device. They are not uploaded.
- Nicknames, player count, scores/game details and preferences are stored privately on-device.
- Android backup and device transfer are excluded. Other people sharing the device can
  see the local player names and scores through the game UI.
- No account-deletion URL is required for local nicknames. Explain local deletion in
  the privacy policy: Android Settings → Apps → KritzelGuess → Storage → Clear storage.
- Do not claim encryption-in-transit, an independent security audit or a security badge.
  Follow Console's branches for an app that does not collect/share data.
- Voluntary support email is described separately in the policy. There is no in-app
  feedback/upload SDK; sending mail uses the user's email service.
- Reassess these answers before introducing any SDK, network feature, advertising or purchase flow.

Google excludes data processed only on-device from the collection declaration:
[Data safety guidance](https://support.google.com/googleplay/android-developer/answer/10787469).
The final declaration must reflect all distributed builds and the owner's actual support practices.

## Target audience and content rating

**Audience is pending the owner's decision.** Do not select every age group merely
because the game is broadly accessible. Prompts are available in nine languages and the
game requires reading and timed drawing. If children are included, review the
[Families requirements](https://support.google.com/googleplay/android-developer/answer/9893335).
The prepared app has no ads, social messaging, outbound web navigation or data upload.

Answer the IARC questionnaire from the actual content:

- No combat, depiction of injury, sexual content, gambling, cash prizes or purchases.
- No online interaction or sharing of player-created drawings. Multiplayer is local
  turn-taking on one device. Freehand drawing alone is not an online UGC service.
- The 950-object catalogue includes prompts such as **ice axe, knife,
  rifle, sword, skull, syringe, beer stein and wine glass**. Read the questions about
  weapons, alcohol and disturbing content carefully; do not blindly answer every item "No".
- There are no instructions encouraging violence, alcohol consumption or drug use.
- Google/IARC determines the resulting age rating. Do not promise PEGI 3 or ESRB Everyone.
- The app classifies sketches; it does not generate open-ended text, imagery or conversation.

## App access / reviewer instructions

Choose a format on the home screen. In Points challenge, tap Play and confirm one to four nicknames. Each player gets three timed drawings. Scores from all difficulties share one local top ten. In All you can draw, choose a difficulty on the home screen, tap Play and confirm one nickname. Each correct guess extends the streak. A skip or timeout ends it. Each difficulty has its own local top ten.

Tap Start to reveal the object, then draw it without letters. How to Play opens the guide for the selected format. Both formats use the bundled ViTamin-S model offline. The difficulty determines the drawing prompts. Each sketch is compared with all 950 objects. The privacy policy, model notice and artwork credits are available offline under About.

## Owner information

Complete identity and device verification with your own accurate details. Decide
personal vs organization account, distribution countries, pricing and any trader
status/contact disclosures requested for those countries. These are not inferred
from the repository and have not been submitted.
