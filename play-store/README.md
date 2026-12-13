# KritzelGuess — Google Play release kit

This directory contains the store listing, artwork, privacy policy and submission
worksheet. It does not publish the app, create a Google account or submit declarations.

## Prepared files

| File/folder | Use |
| --- | --- |
| `listing/en-US/` | Default title, short/full descriptions and release notes |
| `listing/de-DE/` | German store translation; the app itself offers eleven languages |
| `graphics/icon-512.png` | 512 × 512 RGBA Play icon derived from the app's vector |
| `graphics/feature-1024x500.png` | 1024 × 500 RGB feature graphic |
| `graphics/*.svg` | Editable vector sources for the exported artwork |
| `screenshots/phone/` | Real English app screenshots for the phone listing |
| `screenshots/tablet/` | Real English app screenshots for the tablet listing |
| `screenshots/tablet-portrait/` | Additional English tablet screenshots in portrait |
| `privacy/index.html` | Link to the public KritzelGuess privacy policy |
| `privacy/draft-de.html` and `privacy/review.md` | German review draft and EU/German publication gates |
| `legal/` | Provider imprint draft, English/German liability drafts and country review |
| `console-declarations.md` | Evidence-based draft Console answers and pending owner decisions |
| `testing-plan.md` | Closed-test setup, unsent invitation draft and test scenarios |
| `validation.md` | Recorded local validation and remaining external checks |

Fred's Games maintains the [KritzelGuess privacy policy](https://koehler-speyer.de/fredsgames/kritzelguess/privacy/).
Online release builds import each published policy and its displayed date into the APK or AAB.
About shows this snapshot offline and offers a button for the current website. A language
whose page returns HTTP 404 keeps its last bundled translation and links to the default page.
Debug builds and Gradle builds with `--offline` use the snapshots checked into the app.

Edit the policy in the Fred's Games website project. Publish contact changes in
all eleven languages before building an online release, which imports the live
pages even if the checked-in snapshots are newer. To refresh the snapshots,
run `python3 tools/sync_privacy_policy.py` after publication. Review and commit the generated
`privacy_snapshot.xml` files together.
The [privacy review](privacy/review.md) records the release review history.

The [liability and country review](legal/release-review.md) records the private,
free OSS context, mandatory legal limits and country exclusions still to assess.
The owner wants broad Play availability with justified exclusions and keeps
GitHub APKs public. Play targeting does not restrict those public downloads.

## Signing

GitHub APKs use the KritzelGuess app signing key. When enrolling in Play App Signing, provide that existing key using the Play Console encrypted export flow. Register a separate upload certificate for subsequent Play bundles. The public certificate identifies the app. Updates require its matching private key. [GitHub release and KeePassXC backup guide](github-releases.md)

The local Play upload credentials belong in the ignored `.signing/` directory and `keystore.properties`. The helper `python3 tools/create_upload_key.py` creates a separate upload key for first-time setup. Restore existing upload credentials when continuing an enrolled application.

## Build the upload package

Requirements: JDK 25 for Gradle (selected by `gradle/gradle-daemon-jvm.properties`),
Android SDK Platform 37.1 and Build Tools 37.0.0, Python 3, ImageMagick 7 (`magick`),
librsvg, Cairo and the DejaVu Sans font used by the store artwork. Gradle downloads
its wrapper distribution and Maven dependencies on the first build, so that build
needs network access unless the dependencies are already cached.

For a fresh checkout:

1. Install the tools above. Put the JDK's `java`, `keytool` and `jarsigner` on `PATH`.
2. Create the ignored `local.properties` with `sdk.dir=/absolute/path/to/Android/Sdk`.
3. Restore `.signing/` and `keystore.properties` from your secure backup. The signing
   file's `storeFile` path is relative to the repository root. Do not generate a new
   upload key for an app that already uses the existing key in Play Console.
4. Check out the published stable tag in a clean worktree and run the command below. The helper downloads its `version.json` with GitHub CLI. For an offline build, point `KRITZELGUESS_RELEASE_VERSION_FILE` at the saved file. The APK and AAB use the same version name and code as the GitHub release.

All app sources, model/audio/font assets, example doodles, store screenshots and
release tools are tracked in Git. The large soundtrack working files under
`artifacts/` and local emulator files under `.device/` are not needed for this build.
The committed captures show the current app on phone and tablet profiles. Rebuilding the ZIP reuses these saved images. [Screenshot provenance and reproduction](screenshots/README.md)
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
2. Complete the privacy, liability and country reviews; confirm the explicit country selection and identity/trader disclosures.
3. Verify the [public policy](https://koehler-speyer.de/fredsgames/kritzelguess/privacy/) and its legal links in a browser and enter the policy URL in Play Console.
4. Create KritzelGuess as a game, default language English, package `de.koehlerspeyer.games.kritzelguess`.
5. Add the listing text, icon, feature graphic and screenshots. Use the
   [separate developer and support contacts](console-declarations.md#app-setup)
   for the Fred's Games profile and KritzelGuess listing.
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
