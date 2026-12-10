# Local release validation

The current game uses ViTamin-S in Points challenge and All you can draw. The [950-object test report](../datasets/catalog-950/top5/README.md) records the S25 results for this model.

## Release follow-up — 2026-12-09

This work uses current GitHub main `0fc911f` plus the release branch changes.
The earlier local release preparation used an older working tree; its binaries
are not substituted for this source. Nine supported languages, the newer
navigation fix, revised multiplayer transport and stable version allocation are
retained. Development builds are `1.0.0-dev` with the reachable commit count;
published APKs and Play bundles use the existing protected release version record.

- Source size, formatting, Detekt, Android lint, debug/test APK assembly and full
  `check` pass. Current JVM reports contain **179 tests with no failures or skips**.
- Full Android 16/API 36 x86_64 `connectedDebugAndroidTest`: **66 passed, zero
  failures and four intentional opt-in skips** (70 discovered). This includes
  all 950 bundled references, the installed telemetry guard, real 120-second
  timeout and existing UI regressions. Screenshot capture passed separately on
  all three profiles.
- Additional full Android 12/API 31 x86_64 run on `kg_release_api31`:
  **66 passed, zero failures/errors, four intentional opt-in skips**. This QA
  build is `1.0.0-dev (106)` from `4d939aa`; the run includes the installed
  privacy checks and all 950 bundled references. The same source’s signed,
  optimized APK installed and started successfully on this fresh emulator;
  injected touch strokes produced actual ONNX model guesses.
- Optimized APK and AAB signed with the separate upload key pass the release
  verifier: 967 matching assets, all four ABIs, 16 KB ELF/ZIP alignment, final
  manifest/configuration and valid signatures. This is a **development build**,
  not a published stable version or a GitHub-update APK signed by the app key.
  The review-fix build from `c380ac1` plus the uncommitted compact-header
  correction, development version 112, verified AAB SHA-256
  `1024d0f51e04c4895e5eccc514bd12730cb1793cfd9470fb5811c427be3d58a4`.
- Review follow-up: session exit and return to the lobby now release the replay
  transfer's encoded buffers and pending chunks. A regression checks that closed
  transfers cannot resend prior drawings or retry old unacknowledged chunks.
  Settings-before-readiness instructions and visible button labels are corrected
  across the nine locales. All **seven affected Android 16 privacy, lifecycle and
  localization tests passed**, with no failures or skips, after these changes.
  The full 66-pass runs above retain their earlier binary scopes.
- Compact-help follow-up: the header title reserves space for the connection-help
  button. A 320 dp French viewport with 2× font scale reproduced the missing button
  before the fix; it passes with a real touch after the fix. All **eight affected
  Android privacy, lifecycle, localization and help-layout tests pass**, without
  failures or skips. Capture instructions now require working Google Play services;
  English/German lobby alt text describes the actual profile/discovery screen.
- Translation completeness covers all nine app languages, including the added
  connection help. LanguageTool checks supported languages; Korean and Filipino
  remain explicitly unsupported by that checker, rather than claimed as checked.
- **18 current English captures** cover phone portrait and tablet portrait/landscape.
  All three opt-in capture runs passed using actual ONNX recognition and current
  lobby presentation. [APK/image hashes and reproduction](screenshots/README.md).
- Inference telemetry is disabled before native initialization, the SDK initializer
  is removed, and the installed privacy regression verifies that configuration.
  The Play inspector now guards the explicit Nearby permissions, Android 12-only
  location scope and absent ONNX telemetry provider. SDK-provided Nearby diagnostics
  remain a separate unresolved privacy question.
- The physical multiplayer work is **32/32 normal format/difficulty/player-count
  cells and 10/10 selected boundaries across documented APK scopes**, plus the
  separate fifth-device rejection proof. These passes were already completed;
  they are not described as an unstarted matrix or one run on this branch.
  [Full evidence, scope and remaining limits](../docs/local-multiplayer-validation.md).
- Owner decisions: free, intended ages four and older, broad availability with
  reviewed country exclusions; public GitHub APKs remain desired.
  No Play Console account exists yet. The intended age is not a granted content
  rating or a verified Families approval.
- The [German privacy draft](privacy/draft-de.html) and [EU/German review](privacy/review.md)
  record actual local data flows, rights and outstanding legal/SDK/hosting details.
  The owner chose to retain Nearby with its diagnostics disclosed. The public
  service-provider address and email have been supplied and incorporated.
  They must not be presented as final GDPR certification or as zero third-party
  processing while Nearby diagnostics remain possible.

- Contact update (2026-12-09): incorporated the owner-supplied service-provider
  address and `anliegen.jk@koehler-speyer.de`. Updated About, all nine privacy
  notices, support/security contacts
  and the own license notices displayed by the app, without changing license terms.
  Existing source copyright-header metadata is preserved. Full local
  `checkSourceFileSize check`, QA APK assembly, translation completeness and
  supported-language spelling passed. All three existing `AboutScreenTest` cases
  passed on Android 16/API 36 emulator `kg_pixel`, covering the visible email,
  offline privacy dialog and packaged licenses. No physical device was targeted.

- Review follow-up: hosting instructions require deploying the finalized imprint
  and linked legal notices at the policy's relative paths and checking every link
  in an incognito browser. Screenshot provenance is now captured before output
  files are written and reused for all profiles. Two regression tests replace
  tracked outputs in temporary Git checkouts: the old code failed the clean-source
  case, while the fix preserves both clean and pre-existing modified states and
  still records hashes of the converted images. Both tests pass.

- Public provider contacts: the owner chose to omit the telephone number. All
  five legal/privacy HTML pages retain the publication address and email; local
  links resolve. Applicable provider and communication requirements, hosting and
  legal publication approval remain separate review gates.
- Screenshot review follow-up: emulator restoration attempts every cleanup
  command even after earlier failures and reports all failures afterward. A new
  regression covers a capture failure plus two cleanup failures; it fails on the
  previous implementation. All **10 Python tool tests** pass. The documented
  manifest rebuild was executed against temporary per-profile copies of the
  committed evidence and verified all 18 PNG hashes before writing the aggregate.
- Nearby replay cleanup now also discards queued transport replays and requests
  cancellation of active replay payloads when returning to the lobby or closing.
  Control frames and their delivery tracking are preserved; late replay callbacks
  cannot release a new transfer. The targeted queue regression passes in the
  **179-test JVM suite**. All **11 affected Android tests** pass with no skips,
  failures or errors on API 36 emulator `kg_pixel`, including the actual session's
  lobby transition, leave UI, localization, About and privacy contracts. This is
  not a new physical multi-device run; the earlier physical scopes are retained.
- The guide uses the visible **Start** label. Permission guidance explicitly
  includes Android 12L/API 32, including all nine bundled help/privacy notices.
  Both store listings disclose nickname/symbol discovery before admission, and
  retain the separate confirmed-member disclosure. All supported spelling checks
  pass, with Android's `12L` name allowed in Spanish and Swedish; store text limits
  and all-nine-language resource completeness pass.

Publication still requires the owner's developer registration/identity verification,
chosen hosting details and final child-audience/privacy approval,
liability/country review, Play signing/enrollment and testing, and current-head CI
and review. GitHub release
signing already exists in the protected CI environment; private key restoration is
not a prerequisite for that path. Do not generate a replacement app signing key.

## Historical checks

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
- Console registration, identity/device verification and applicable trader disclosures.
  Pricing, intended audience and broad-distribution intent are confirmed;
  the final country selection remains pending.
- Play App Signing enrollment and an install delivered by Play from the uploaded AAB.
- Play pre-launch report, real tester feedback and the required closed-test period.
- Play-delivered installation coverage; Android 12/API 31 local coverage is now
  recorded in the release follow-up above.
- Final IARC rating and Play production-access/release review decisions.

Keep the upload key and credentials in a separate secure backup. This kit excludes them.

## Prepared Play upload identity — 2026-12-09

A separate first-time upload key was generated after the owner confirmed there
is no Play account yet. Its public certificate is `upload-certificate.pem`, with
SHA-256 `04f83fa780f31d9dfff61b197d2053e70eb9edc0c10f98bc411f064c2b26d2c0`.
The private PKCS#12 and random password remain in the ignored `.signing/` and
`keystore.properties` of the persistent project checkout, with owner-only
permissions. They are not committed. Keep a secure external backup before use.

This upload identity does not replace the existing GitHub app signing identity.
When enrolling in Play App Signing, preserve the established app key and register
the separate upload certificate. The final Play package must use the version
record of the actual stable release; the verified `1.0.0-dev` artifact must not
be substituted for that release.

## Local session and interruption fixes — 2026-12-10

Scope: the release-behavior change based on `e121bc9`; this is separate from the
parent-permission proposal and its screenshots. Real-player recognition testing
is owned by the maintainer and is not part of this verification.

- The exit confirmation pauses local play and keeps that pause across Activity
  recreation. Result auto-advance also waits while the game is paused.
- Completed Points scores are committed before opening the summary. A persistent
  session identity prevents awarding the same restored final result twice.
- An atomic private checkpoint preserves local ink, guesses, results, custom
  timers and the selected round sequence across background process reclamation.
  Worker tokens and uptime-based start times are discarded. Ending the game
  removes the checkpoint; incompatible or corrupt files are ignored.
- Game audio requests Android focus, yields to interruptions and stops when the
  Activity leaves the foreground, including during network rounds. Wrong-guess
  sounds use the same audio owner and respect the sound preference.
- Removed the unsupported automatic handwriting-detection promise in all nine
  instruction translations. Privacy notices describe checkpoint retention.
- `checkSourceFileSize check` passed: **186 JVM tests**, formatting, Detekt and
  Android lint. Translation completeness, release-tool tests, store text/image
  validation and `git diff --check` passed.
- **41 affected emulator cases have passing results across targeted runs** on
  Android 16/API 36 using `.releasefix.qa`. The first 40-case run passed 39; its
  countdown fixture incorrectly described a paused game while expecting progress.
  After correcting the fixture and adding a paused-countdown regression, all
  eight result-dialog tests passed. The other 33 cases passed in the first run,
  including real Android audio-focus interruption, lifecycle, scoring, privacy,
  existing recognition flows and the existing access gate.
- The overall ages-four-and-older goal and Nearby transport are unchanged by this
  runtime patch. The adjacent family-safety work owns the parent-permission
  proposal and its age wording; the final combined release must use that reviewed
  build's disclosures. Google Families/CDM/child-service SDK eligibility remains
  an independent confirmation question, not an asserted approval or rejection.
- A separate emulator UI check backgrounded the local game and killed its actual
  process. Relaunch restored the game, target, remaining time and guess history.
  The temporary app was removed and the original display profile restored.


## Combined family/runtime validation — 2026-12-10

Runtime fixes from `47bdae3` are integrated in `241ab75` on
`codex/stable-recognition-feedback`. Source `3ba081a` also incorporates current
main; that merge added only an equivalent test comment, not a behavior change.
The current ClockHolds/PauseDialogs, parent gates, compact results, paced input,
immersive gameplay and creation credits remain in place. The ages-4+ wording and
all nine checkpoint disclosures are retained.

- Full `check`: **195 JVM tests**, formatting, Detekt and Android lint passed.
- **86 affected emulator tests passed in one complete run**, with no failures or
  skips, using `.familyintegration.qa` on emulator-5554. This covers parent PINs,
  Google vetoes, revocation/reopen, all-language phone fit, paused result countdowns,
  permanent/transient/denied audio focus, completed-score idempotency, lifecycle,
  shared-device games, actual recognition layout and real-clock auto-advance.
- An earlier run was interrupted by overlapping instrumentation replacing the same
  QA package. It is not counted as a pass. The final unique-package run above is
  the combined result; the adjacent branch's test results are not substituted.
- A real background process kill on committed source restored the ink, target,
  local session identity, saved time and two guesses. The saved checkpoint bytes
  were identical after relaunch. Resume was explicit; End Game removed the file.
  The paused restored screenshot showed 50.7 seconds before Resume, matching the
  saved 50,675 ms. The accessibility reading of 47.6 seconds was collected after
  tapping Resume, waiting 1.6 seconds and dumping the UI; it is a later measurement,
  not the restored paused timer. The evidence JSON labels both observations.
- Fresh real-ONNX captures passed on phone, landscape tablet and portrait tablet
  with paced strokes, full-brush clearance and unchanged result panel bounds.
  Their exact source/APK/image hashes and playback are in `screenshots/captures.json`.
- All-nine translation completeness, supported-language spelling, **18 release-tool
  tests**, store listing/image validation and diff checks passed. Korean/Filipino
  have no LanguageTool spelling support. No physical devices were used.

[Machine-readable evidence](verification/family-runtime-2026-12-10.json) records
per-class counts, process-state evidence and capture timing. The
[restored-screen image](verification/local-process-restored.png) shows the paused
restored game. These are implementation checks, not a real-player recognition
study, live Family Link validation or Google SDK/policy approval.


Audio follow-up source `4d27057` preserves permanent focus loss through idle
cleanup, in-game pauses and delayed wrong-guess beep completion. Only a real
background-to-foreground transition clears that interruption. Full `check`
passed again (**195 JVM tests**), and **14 affected audio emulator tests** passed
with no failures/errors/skips, including three new platform-focus regressions.
This separate run used `.focusfix.qa`; the original 86-test result, screenshots
and process-death check above remain attributed to their original source. Exact
source/APK/report hashes and test names are in the evidence JSON. The temporary
package was removed and the emulator released without changing global settings.

Transient-focus follow-up source `bbf2a41` also passed full `check` (**195 JVM
tests**) and **15 affected audio emulator tests**, with no failures/errors/skips.
Real Android focus requests exercise timer updates before transient focus gain,
with and without pending beep cleanup. The checks verify silence during the
interruption and actual `MediaPlayer.isPlaying` after gain, plus permanent loss
followed by no-loop/new-loop updates and delayed beep cleanup. These are platform
focus tests, not actual phone calls or cross-app trials. This separate run has its
own source/APK/report hashes in the JSON; earlier evidence keeps its original
source attribution. The emulator was released with QA packages removed and
without changing global settings.

## Final PR audio integration — 2026-12-10

Source `d1bc0b4` completes the audio fixes from `d8799a4` after the canonical branch
merge in `c4f4227`. Expanded platform focus tests reproduced two initial failures: a state update during transient
loss could create a loop that never started on focus gain, and delayed tone/idle
cleanup could reset permanent loss without a new foreground cycle. A further
wrong-guess/transient-loss case reproduced idle cleanup abandoning the paused
request before focus returned; the final fix preserves that request too.

The fix keeps permanent loss through idle cleanup and in-app pauses, resets it
only on a new foreground cycle, and defers loop/cue creation during transient
loss. The full Gradle check passed with **195 JVM tests**, formatting, Detekt and
Android lint. **12 affected emulator audio tests passed**, with zero failures or
skips, using the separate `.pr32final.qa` package. These counts are separate from
the canonical branch's 86-case run and its process-death/capture evidence above.
The original capture script sampled 47.6 seconds after Resume; the paused image
shows 50.7 seconds. The machine-readable record now names these samples explicitly.
The temporary QA package was cleaned up; display settings were left unchanged.


## Playback-position regression coverage — 2026-12-10

Source `274cddb` adds a read-only playback-position accessor and two device tests.
It preserves the existing loop-position capture and seek behavior. Full Gradle
checks passed with **195 JVM tests**, formatting, Detekt and Android lint.
**Two position-specific emulator tests passed** in `.pr32position.qa`, with zero
failures or skips. They measure actual MediaPlayer milliseconds after local pause,
backgrounding and transient Android focus loss. Each track first reaches at least
three seconds; resumed playback must seek near the saved position within one
second and keep advancing. An elapsed-time assertion rejects a restart naturally
catching up from zero. These tests are separate from the earlier 12-case audio and
86-case combined runs. The emulator was released with its display profile intact.


## Reconciled canonical audio follow-up — 2026-12-10

Source `6151de1` includes exact canonical commits `505b0ee`, `4d27057` and
`612f06f`, keeping the corrected console text and later transient-focus/position
work. Full Gradle checks passed with **195 JVM tests**, formatting, Detekt and lint.
**17 combined audio emulator tests passed**, with zero failures/errors/skips, in
`.pr32canonical.qa`: the canonical cleanup regressions, direct playback-position
checks and existing music/focus tests. Exact source/APK/XML hashes and test names
are in the evidence JSON. Original 86-case and 14-case records retain their source
attribution. The QA package was cleaned up and emulator display settings retained.


## Combined transient-focus reconciliation — 2026-12-11

Source `eaeb6ec` includes exact canonical `03f3118` and `bbf2a41` while retaining
the earlier cleanup and position work. Full Gradle checks passed with **195 JVM
tests**, formatting, Detekt and lint. **18 combined audio emulator tests passed**
in `.pr32transient.qa`, with zero failures/errors/skips. Separate transient tick
and pending-beep tests verify deferred loop/cue allocation and actual playback
after real focus gain; permanent-loss and position regressions also passed.
Exact source/APK/XML hashes and test names are in the evidence JSON. The canonical
15-case result and historical records retain their original attribution. Device
cleanup confirmed no QA package or active instrumentation and unchanged display.
