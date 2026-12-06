# Screenshot provenance

All eight images were captured on 2026-12-06 from the redesigned `1.0.0 (6)` debug
APK, showing the white-blue sketchbook design and the pretzel mark. That build still
used the package `com.kritzelguess.game`; the later change to
`de.koehlerspeyer.games.kritzelguess` altered no screen. They replace every earlier
capture. The debug and release builds
share all resources, layouts and model pipelines; only signing and R8 differ.
Images show the actual app UI; no mock interface or simulated recognition was added.
Only PNG format was normalized to 24-bit RGB for Play's upload requirements.
These captures precede the one-screen phone layout, the illustrated help cards, the
covered prompt and the six-language localization, which changed the home screen,
options, help, game header and summary. Refresh them from the final build before publishing.

- Phone: 1080 × 2400 captures from an Android 17 (API 37) x86_64 emulator with the
  Pixel 7 profile at 420 dpi.
- Tablet: 2560 × 1600 captures of the responsive tablet layout from the same
  emulator, with the display overridden to 2560 × 1600 at 320 dpi.
- The status bar uses Android's SystemUI demo mode (12:00, full battery, Wi-Fi
  only, no notifications) with gesture navigation. The app UI is not altered.
- Local multiplayer screenshots use generic Player 1–4 nicknames. No real player
  data or Google-account details are present.
- Gameplay used one player in the default Increasing mode, so each device's game
  ran the Easy, Medium and Difficult models. Images `03` and `04` show the
  Difficult round with Sketchformer: "House" on the phone and "Washing machine"
  on the tablet.
- Gameplay drawings were entered through Android touch events (`cmd input
  motionevent`), replaying the example geometry bundled in
  `KritzelGuess/src/main/assets/examples/doodles.bin`. The wrong guesses on the
  banners ("triangle", "rain") are the model's genuine interim guesses while the
  strokes were still arriving. Model outputs, scores and timings are the app's
  actual results, not manually edited values.

Drawings originate from Google's [Quick, Draw! dataset](https://github.com/googlecreativelab/quickdraw-dataset),
© Google Inc., licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
Geometry was selected, scaled, smoothed and replayed for screenshots. The app also
includes dataset attribution and the license in About. App UI and the pretzel
vector mark are covered by the repository's MIT license.

Upload the four numbered files from each device folder in order. The English
screenshots accurately reflect the app's language, including on the German listing.
