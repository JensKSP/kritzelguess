# Local release validation — 2026-12-03

App: `com.turbodoodle.game`, version `1.0.0`, version code `6`, min SDK `31`, target SDK `37`.
This record describes local testing; it is not evidence of Play approval or a completed closed test.

## Automated checks

- `bash gradlew checkSourceFileSize check`: passed, including Spotless, Detekt and Android lint.
- JVM unit tests: **73 passed**, no failures or skipped tests.
- `:TurboDoodle:assembleRelease :TurboDoodle:bundleRelease`: passed with release shrinking and upload signing.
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

`bash gradlew :TurboDoodle:connectedDebugAndroidTest` passed on all three devices:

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
The UI, local multiplayer setup, drawing and result screens were captured directly
from the release app. These smoke tests do not establish recognition accuracy for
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
