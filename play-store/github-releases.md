# GitHub Android releases

The [Android releases workflow](https://github.com/JensKSP/kritzelguess/actions/workflows/nightly.yml) runs daily at 02:17 UTC and can also be started manually on `main`. Its build checks run alongside the Android emulator tests. Gitleaks scans the reachable Git history and current files. Detekt, the translation and spelling checks, and CodeQL also run before signing. When all checks pass, a separate runner signs the optimized APKs, verifies every certificate and passes the APKs and SHA-256 checksums to the publishing job. Each publication gets its own prerelease tag on the [Releases page](https://github.com/JensKSP/kritzelguess/releases). Stable releases retain the Latest designation.

## Android versions

Stable APKs take their `versionName` from the tag. A nightly uses the next suggested semantic version plus `-nightly.RUN.ATTEMPT`. Before the first stable tag the suggested version is 1.0.0. After a stable release, a breaking change increments the major version, a feature increments the minor version and other changes increment the patch version.

Both channels use one **Android releases** workflow counter. The Android `versionCode` is `30,000,000 + 100 × run number + build attempt`. The offset is above the last legacy nightly (29,944,809). The Android build job assigns its own attempt and UTC timestamp immediately before compiling. Retrying that job allocates the new attempt even if revision selection succeeded earlier. Retrying only signing or publishing reuses the original APK’s identity. An older run keeps its place in the sequence. Every architecture uses the same positive integer within the [Google Play limit](https://developer.android.com/studio/publish/versioning).

Each release includes `version.json` with the tag, source commit, version name and code. CI checks both values in every APK manifest. The local Play packaging command reuses this record and verifies the AAB manifest. Local development builds use a `-dev` version and the reachable commit count when distribution values are absent.

## Publish a stable release

After the release changes have merged into `main`, use a clean checkout of that revision. The following commands calculate the next [semantic version](https://semver.org/) from its commits and publish the version tag:

```sh
git fetch origin main --tags
git switch --detach origin/main
tag=$(python3 .github/scripts/android_version.py next-tag)
git tag -a "$tag" -m "KritzelGuess $tag"
git push origin "refs/tags/$tag"
```

Pushing a new `vMAJOR.MINOR.PATCH` tag starts the release. The tag workflow dispatches the signing workflow on `main`. It verifies the tag identifies the pushed commit and that the commit belongs to the history of `main`. Version tags are protected against updates and deletion. The build, scans and device tests run on that exact revision. The APK version name comes from the tag. To retry a failed release, rerun the failed jobs, or dispatch **Android releases** on `main` with the same `release_tag`.

The GitHub Release contains five signed APKs, `SHA256SUMS` and a changelog generated from the non-merge commits since the highest previous reachable stable version. The first release includes the full history. Older subjects without a Conventional Commit type appear under **Other changes**. Nightly tags are excluded when selecting the previous version.

## Verify a download

On a Galaxy S25 or another ARM64 device, download the APK ending in `-arm64-v8a.apk` and `SHA256SUMS` from the same release. For example, `KritzelGuess-nightly-42.1-20261208T021705Z-arm64-v8a.apk` identifies build 42, attempt 1, started on December 8, 2026 at 02:17:05 UTC. The corresponding stable filename for version 1.2.3 is `KritzelGuess-v1.2.3-arm64-v8a.apk`. There are also standalone APKs for armeabi-v7a, x86 and x86_64. The APK ending in `-universal.apk` contains all four architectures. Each APK is complete and can be installed on its own.

Android extracts the compressed native libraries for the device at install time. R8 shrinks code and resources. The NDK strips native debug symbols. The image encoder stays uncompressed for direct memory mapping. Before signing, CI checks its bytes, the text vectors, all 950 drawings, the included architectures and the native libraries in every APK.

With Android Build Tools on your PATH, set `apk` to the name you downloaded. This example verifies the ARM64 package.

```sh
apk=KritzelGuess-v1.2.3-arm64-v8a.apk
sha256sum --check --ignore-missing SHA256SUMS
apksigner verify --verbose --print-certs "$apk"
```

The [public release certificate](release-certificate.pem) has SHA-256 `d6afd326866ffaa3b5a57fbc38ff6cdd885ee05d830f2e8223fd6ca3b2c1d79a`. The signer alias is `kritzelguess-release`.

## Signing and backup

The GitHub environment `nightly-signing` allows deployments from branch `main` only. It holds the encrypted secrets `ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASSWORD`, plus the public variable `ANDROID_CERT_SHA256` (lowercase hex without separators). The signing job receives only the completed unsigned APK. Only the publishing job has repository write permission.

Back up the private PKCS#12 keystore as a KeePassXC entry attachment. Save its password in the entry’s password field, and record the alias and public fingerprint. Verify you can open a restored copy before removing the local transfer files. The public certificate alone cannot sign updates.

When enrolling this package in Play App Signing, choose the option to provide your existing app signing key. Use the export/encryption instructions shown in Play Console with this keystore. Register a separate upload key for subsequent Play bundles. [Android signing guide](https://developer.android.com/studio/publish/app-signing)

## Repository settings

Branch protection requires the Android build with Detekt, Gitleaks, the language checks and the CodeQL checks. Keep the signing environment restricted to `main`. Require the [independent review policy](../CONTRIBUTING.md#approvals-and-merging) through the GitHub Actions check `PR approval policy`. The CodeRabbit app is optional.
