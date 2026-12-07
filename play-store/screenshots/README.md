# Screenshot provenance

These captures document the earlier three-model build. The current game uses ViTamin-S in Points challenge and All you can draw. Refresh the listing captures from the current game before submission.

All sixteen images were captured on 2026-12-07 from the `1.0.0 (6)` debug APK of
commit `7135a8e` plus the syllable-break fix for long object names, package
`de.koehlerspeyer.games.kritzelguess`. They show the one-screen phone and tablet
layouts, the covered prompt before Start and the six-language build, and replace
every earlier capture. The debug and release builds share all resources, layouts
and model pipelines; only signing and R8 differ. Images show the actual app UI; no
mock interface or simulated recognition was added. Only PNG format was normalized to
24-bit RGB for Play's upload requirements.

| Folder | Listing | App language |
| --- | --- | --- |
| `phone/`, `tablet/` | en-US | English |
| `de-DE/phone/`, `de-DE/tablet/` | de-DE | German |

- Phone: 1080 × 2400 captures from an Android 17 (API 37) x86_64 emulator with the
  Pixel 7 profile at 420 dpi.
- Tablet: 2560 × 1600 captures of the responsive tablet layout from the same
  emulator, with the display overridden to 2560 × 1600 at 320 dpi.
- The app language was set per app with `cmd locale set-app-locales`. The status bar
  uses Android's SystemUI demo mode (12:00, full battery, Wi-Fi only, no
  notifications) with gesture navigation. The app UI is not altered.
- Local multiplayer screenshots use the default Player 1–4 nicknames in each
  language. No real player data or Google-account details are present.
- Gameplay used one player in the default Increasing mode (Easy 60 s, Medium 45 s,
  Difficult 30 s), so each game ran all three models. Images `03` and `04` show the
  Difficult round with Sketchformer, whose prompt the game chose at random:

  | Set | Object | Interim guess on the banner |
  | --- | --- | --- |
  | English phone | Violin | Rain |
  | German phone | Kanu (canoe) | Regen (rain) |
  | English tablet | Nail | Rain |
  | German tablet | Känguru (kangaroo) | Regen (rain) |

- Gameplay drawings were entered through Android touch events (`cmd input
  motionevent`), replaying the example geometry bundled in
  `KritzelGuess/src/main/assets/examples/doodles.bin`. The banner guesses are the
  model's genuine interim guesses while the strokes were still arriving. Model
  outputs, scores and timings are the app's actual results, not manually edited
  values. Two sets were replayed from the start with newly drawn prompts: one whose
  Difficult round timed out, and one that caught the guess banner mid-fade.

Drawings originate from Google's [Quick, Draw! dataset](https://github.com/googlecreativelab/quickdraw-dataset),
© Google Inc., licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
Geometry was selected, scaled, smoothed and replayed for screenshots. The app also
includes dataset attribution and the license in About. App UI and the pretzel
vector mark are covered by the repository's MIT license.

Upload the four numbered files from each device folder in order, using the
`de-DE/` folders for the German listing.
