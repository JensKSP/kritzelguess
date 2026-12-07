# Local release validation

The current game uses ViTamin-S in Points challenge and All you can draw. The [950-object test report](../datasets/catalog-950/top5/README.md) records the S25 results for this model.

The checks below are historical results from the earlier three-model builds of `de.koehlerspeyer.games.kritzelguess` (version `1.0.0`, through version code `6`, min SDK `31`, target SDK `37`). Release validation for the current model requires a new signed build.

## One-screen layout verification — 2026-12-06

Every screen must fit without scrolling on a Samsung Galaxy S25 (1080 × 2340 px, 480 dpi,
three-button navigation) and on a HONOR tablet ELN2-W29 (1504 × 2508 px, 360 dpi) in portrait
and landscape, in all six app languages. The checks ran on the combined working tree,
including the six-language localization.

- A script walked home, options, all four How to Play cards, About, high scores, the
  four-player setup, the ready card, drawing, a round result and the one- and
  four-player summaries per language, and failed on any accessibility node Android
  reports as scrollable beyond the help pager itself.
- S25 profile on an Android 17 emulator: **108 checks, no overflow** in English, German,
  Spanish, French, Japanese and Simplified Chinese; after the last layout changes, the
  affected screens passed **38 rechecks** on the final build.
- HONOR tablet profile on an Android 16 emulator, portrait and landscape: **176 checks,
  no overflow** in all six languages, including German and French four-player games.
- German portrait run on the physical HONOR tablet: home, options, help, About, high
  scores, setup, drawing, result and summary fit. The device's lock screen stopped the
  automated landscape run there; the emulator covered landscape at the same size and density.
- On 2026-12-07 long object names such as "Geburtstagstorte" gained syllable breaks in
  the game header, prompt flash and round result, after the store captures showed a
  mid-word wrap in the German tablet panel. All sixteen English and German store
  screenshots were then recaptured from that build.
- Long legal texts (privacy policy, licenses, library and model credits) open in dialogs
  that scroll by design. Scrolling elsewhere remains only as a fallback for very small
  screens or large font sizes.
- `bash gradlew checkSourceFileSize check :KritzelGuess:assembleDebugAndroidTest`: passed;
  JVM unit tests: **73 passed**.
- `:KritzelGuess:connectedDebugAndroidTest` on the S25-profile emulator: **94 tests, no
  failures**, two skips including the intentional curator.

## Package change verification — 2026-12-06

The application ID, namespace and Kotlin packages changed from `com.kritzelguess.game`
to `de.koehlerspeyer.games.kritzelguess`, before any Play upload or upload key existed.
No code, resource or asset content changed.

- `bash gradlew checkSourceFileSize check :KritzelGuess:assembleDebug :KritzelGuess:assembleDebugAndroidTest`: passed.
- The debug APK's manifest reports application ID `de.koehlerspeyer.games.kritzelguess`.
- JVM unit tests: **73 passed**, no failures or skipped tests.
- `:KritzelGuess:connectedDebugAndroidTest` on the Android 17 (API 37) x86_64 phone
  emulator: **44 passed**, one intentional curator skip, including all 645
  label/model example combinations.

## Redesign verification — 2026-12-06

The white-blue sketchbook redesign changed the theme, decorative UI, drawing paper,
launcher icon and store artwork. Recognition, preprocessing, models and game rules
are unchanged; the classifier still renders strokes on its own white bitmap.

- `bash gradlew checkSourceFileSize check :KritzelGuess:assembleDebug :KritzelGuess:assembleDebugAndroidTest`: passed.
- JVM unit tests: **73 passed**, no failures or skipped tests.
- `:KritzelGuess:connectedDebugAndroidTest` on an Android 17 (API 37) x86_64 phone
  emulator: **44 passed**, one intentional curator skip, including all 645
  label/model example combinations. The same suite also passed on an Android 16
  (API 36) phone emulator.
- `tools/build_store_assets.py` regenerated the icon, feature graphic and privacy
  page; the verifier's listing and PNG format checks pass. All eight store
  screenshots were recaptured from this build (see `screenshots/README.md`).
- Signed release checks still need the upload key and must be repeated before publishing.

## Rename verification — 2026-12-06

These checks verified the rename before the redesign.

- `bash gradlew checkSourceFileSize check :KritzelGuess:assembleDebug :KritzelGuess:assembleDebugAndroidTest`: passed.
- JVM unit tests: **73 passed**, no failures or skipped tests.
- `:KritzelGuess:connectedDebugAndroidTest`: **44 passed**, one intentional curator
  skip on an Android 17 phone emulator, including all 645 label/model example combinations.
- All three model weight files retain their original SHA-256 checksums.
- Case-insensitive `grep -i` finds no remaining references to the previous project
  name in project files, excluding Git internals and generated build/cache files.

The release and device results below were recorded on 2026-12-03, before the
project and package were renamed. They apply to those earlier binaries; signed
release checks must be repeated for the current package before publishing.

## Automated checks

- `bash gradlew checkSourceFileSize check`: passed, including Spotless, Detekt and Android lint.
- JVM unit tests: **73 passed**, no failures or skipped tests.
- `:KritzelGuess:assembleRelease :KritzelGuess:bundleRelease`: passed with release shrinking and upload signing.
- APK and AAB model packaging checks: all bundled model assets match their source files.
- Final bundle protobuf checks: production package ID, backup disabled, transfer rules
  present, no Internet/advertising/background-download permissions, not debuggable.
- 64-bit native libraries: arm64-v8a and x86_64 present; all eight 64-bit libraries
  have load-segment alignment of at least 16 KB.
- AAB requests `PAGE_ALIGNMENT_16K`; LiteRT assets are configured to remain uncompressed
  in delivered APKs for memory mapping.
- `jarsigner`, `apksigner` and `zipalign`: signature and APK 16 KB ZIP-alignment checks
  are part of `tools/verify_play_release.py`. Current results and the exact AAB SHA-256
  are stored in the packaged `checks.json` and `SHA256SUMS`.
- Listing text limits and PNG dimensions/color formats are checked by the same verifier.

## Device tests

`bash gradlew :KritzelGuess:connectedDebugAndroidTest` passed on all three devices:

| Device | Result |
| --- | --- |
| Physical Pixel Tablet, Android 17 | 44 passed; 1 intentional skip |
| Phone emulator, Android 17, 4 KB pages | 44 passed; 1 intentional skip |
| Dedicated phone emulator, Android 17, 16 KB pages | 44 passed; 1 intentional skip |

Each run discovered 45 tests. The skipped test is the opt-in dataset curator
`DoodleExampleCurationTest.curateRecognizedExamples`; the permanent regression over
all **645 label/model example combinations ran and passed** on every device.
Privacy tests check the installed merged permissions, disabled backup and transfer
exclusions, and opening/closing the offline policy from About.

The wider device matrix exposed an existing landscape test setup problem: on a
portrait phone, its artificial landscape box placed touches in Android's system
edge-navigation region. The test now rotates phone windows first and retains the
synthetic layout on large screens that ignore orientation requests. The full suite
passed after this correction; drawing implementation was not changed.

## Signed release smoke tests

The optimized, upload-key-signed APK was installed in isolated Android emulators.
On the 16 KB emulator, all three real models recognized touch-replayed examples:

| Difficulty | Example | Observed result |
| --- | --- | --- |
| Easy / Quick Draw 100 | Laptop | Recognized, 798 points |
| Medium / SE-ResNet | Cat | Recognized, 1365 points |
| Difficult / Sketchformer | Face | Recognized, 1833 points |

The tablet-sized release run also recognized Map (Medium) and Garden (Difficult).
Store screenshots from that run were later replaced by captures from the redesigned
debug build. These smoke tests do not establish recognition accuracy for
arbitrary human drawings. Some replayed examples produced incorrect guesses, as the
listing's explanation of imperfect recognition anticipates.

## Still external or unverified

- Public privacy-policy hosting and its final URL, reachability and hosting disclosures.
- Owner's pricing, target audience, countries and Console identity/trader disclosures.
- Play App Signing enrollment and an install delivered by Play from the uploaded AAB.
- Play pre-launch report, real tester feedback and the required closed-test period.
- Additional coverage on the oldest supported Android version (Android 12/API 31).
- Final IARC rating and Play production-access/release review decisions.

Keep the upload key and credentials in a separate secure backup. This kit excludes them.
