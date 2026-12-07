# KritzelGuess — Google Play release kit

This directory contains the store listing, artwork, privacy policy and submission
worksheet. It does not publish the app, create a Google account or submit declarations.

## Prepared files

| File/folder | Use |
| --- | --- |
| `listing/en-US/` | Default title, short/full descriptions and release notes |
| `listing/de-DE/` | German store translation; the app itself offers six languages |
| `graphics/icon-512.png` | 512 × 512 RGBA Play icon derived from the app's vector |
| `graphics/feature-1024x500.png` | 1024 × 500 RGB feature graphic |
| `graphics/*.svg` | Editable vector sources for the exported artwork |
| `screenshots/phone/` | Real English app screenshots for the phone listing |
| `screenshots/tablet/` | Real English app screenshots for the tablet listing |
| `screenshots/de-DE/` | The same screens in German for the German listing |
| `privacy/index.html` | Static, responsive policy ready for public HTTPS hosting |
| `console-declarations.md` | Evidence-based draft Console answers and pending owner decisions |
| `testing-plan.md` | Closed-test setup, unsent invitation draft and test scenarios |
| `validation.md` | Recorded local validation and remaining external checks |

The in-app policy is in Android string resources. `tools/build_store_assets.py`
generates the HTML policy from that same text, keeping both versions consistent.
The page has no external scripts, fonts, analytics or cookies. A hosting provider
may maintain access logs; choose and disclose hosting practices before publishing.

## Signing

For this first Play release a dedicated upload key is stored under `.signing/` and
configured by `keystore.properties`. These private files are ignored by Git and
restricted to the local user. **Back up both securely outside this checkout**, for
example in an encrypted backup or password manager. Never commit or email the key.
The release ZIP contains only the public upload certificate, never the private key
or passwords. `python3 tools/create_upload_key.py` creates a key only if none exists;
do not rerun it to replace a key already used with Play.

Choose Google-generated **Play App Signing** when enrolling the app. Google signs
distributed APKs with the app-signing key; the local key signs upload bundles.
If the package is already registered elsewhere, use its existing upload key instead.
The application ID is permanent after publication. Increase `versionCode` for each
new uploaded build; current source values are in `KritzelGuess/build.gradle.kts`.

## Build the upload package

Requirements: JDK 25 for Gradle (selected by `gradle/gradle-daemon-jvm.properties`),
Android SDK Platform 37 and Build Tools 37.0.0, Python 3, ImageMagick 7 (`magick`),
librsvg, Cairo and the DejaVu Sans font used by the store artwork. Gradle downloads
its wrapper distribution and Maven dependencies on the first build, so that build
needs network access unless the dependencies are already cached.

For a fresh checkout:

1. Install the tools above. Put the JDK's `java`, `keytool` and `jarsigner` on `PATH`.
2. Create the ignored `local.properties` with `sdk.dir=/absolute/path/to/Android/Sdk`.
3. Restore `.signing/` and `keystore.properties` from your secure backup. The signing
   file's `storeFile` path is relative to the repository root. Do not generate a new
   upload key for an app that already uses the existing key in Play Console.
4. Run the command below from the repository root.

All app sources, model/audio/font assets, example doodles, store screenshots and
release tools are tracked in Git. The large soundtrack working files under
`artifacts/` and local emulator files under `.device/` are not needed for this build.
The committed screenshots show the earlier three-model build. Capture both current game formats before submitting a listing. Rebuilding the ZIP reuses the saved images. [Screenshot provenance](screenshots/README.md)
If starting a completely separate app with no existing upload key, the helper
`python3 tools/create_upload_key.py` can create new local signing material.

```bash
bash tools/prepare_play_release.sh
```

The script runs the required checks, builds the signed optimized APK and AAB,
verifies bundle signatures, manifest permissions, backup flags, packaged assets,
64-bit ELF/16 KB alignment, store text limits and image formats, then creates a
versioned release folder and ZIP under `build/play-store/`.
This recreates a verified release package, not necessarily a byte-identical copy:
Git revision metadata, tool versions, signing/ZIP timestamps and artwork rendering
can change the resulting hashes. Keep the original ZIP when its exact bytes matter.
Instrumentation tests are separate because they require connected devices:

```bash
bash gradlew :KritzelGuess:connectedDebugAndroidTest
```

`bundleRelease` itself now runs formatting, size, Detekt, release lint, unit tests,
signing validation and model packaging checks. The full release script also checks
the final protobuf manifest and bundle configuration, rather than only source XML.

## Submit in order

1. Register and verify your Play Console developer account and Android device.
2. Confirm pricing, target audience, countries and required identity/trader disclosures.
3. Host `privacy/index.html` publicly over HTTPS, without sign-in or geographic
   restrictions. Verify it from an incognito browser. Add that exact URL in Console.
4. Create KritzelGuess as a game, default language English, package `de.koehlerspeyer.games.kritzelguess`.
5. Add the listing text, icon, feature graphic, screenshots and support email.
6. Complete the app-content forms using `console-declarations.md`, reviewing each answer.
7. Enroll in Play App Signing and upload **KritzelGuess-release.aab**, not the ZIP or APK.
8. Start internal testing, inspect the pre-launch report and check Play-delivered installs.
9. Run the required closed test if your account is subject to it. Keep real feedback.
10. Apply for production access when eligible, then submit the production release for review.

Do not upload `mapping.txt` as the app. Keep it with the matching build for crash
deobfuscation; AGP also embeds the mapping metadata in the bundle when available.
Nothing in this kit establishes Google review approval or starts the 14-day period.

## Official references

- [Developer registration](https://support.google.com/googleplay/android-developer/answer/6112435)
- [Play signing](https://developer.android.com/studio/publish/app-signing)
- [Listing asset requirements](https://support.google.com/googleplay/android-developer/answer/9866151)
- [Privacy policy requirements](https://support.google.com/googleplay/android-developer/answer/10144311)
- [Closed testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465)
