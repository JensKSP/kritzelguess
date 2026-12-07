# GitHub Android releases

The [Nightly workflow](https://github.com/JensKSP/kritzelguess/actions/workflows/nightly.yml) runs daily at 02:17 UTC and can also be started manually on `main`. Its build checks run alongside the Android emulator tests. Gitleaks scans the reachable Git history and current files. Detekt, the translation and spelling checks, and CodeQL also run before signing. When all checks pass, a separate runner signs the optimized APK, verifies its certificate and passes the APK and SHA-256 checksum to the publishing job. Each publication gets its own prerelease tag on the [Releases page](https://github.com/JensKSP/kritzelguess/releases). Stable releases retain the Latest designation.

Nightlies use the production application ID and a version code equal to minutes since the Unix epoch at build time. For a future Play upload, pass a higher code to Gradle with `-PdistributionVersionCode=<integer>`. Android requires a compatible signing certificate for updates that retain existing data. The local debug APK uses a development certificate.

## Verify a download

Download both assets into one directory. With Android Build Tools on your PATH, run:

```sh
sha256sum --check SHA256SUMS
apksigner verify --verbose --print-certs KritzelGuess-nightly.apk
```

The release signing certificate SHA-256 is `d6afd326866ffaa3b5a57fbc38ff6cdd885ee05d830f2e8223fd6ca3b2c1d79a`. The signer alias is `kritzelguess-release`.

## Signing and backup

The GitHub environment `nightly-signing` allows deployments from branch `main` only. It holds the encrypted secrets `ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASSWORD`, plus the public variable `ANDROID_CERT_SHA256` (lowercase hex without separators). The signing job receives only the completed unsigned APK. Only the publishing job has repository write permission.

Back up the private PKCS#12 keystore as a KeePassXC entry attachment. Save its password in the entry’s password field, and record the alias and public fingerprint. Verify you can open a restored copy before removing the local transfer files. The public certificate alone cannot sign updates.

When enrolling this package in Play App Signing, choose the option to provide your existing app signing key. Use the export/encryption instructions shown in Play Console with this keystore. Register a separate upload key for subsequent Play bundles. [Android signing guide](https://developer.android.com/studio/publish/app-signing)

## Repository settings

Branch protection requires the Android build with Detekt, Gitleaks, the language checks and the CodeQL checks. Keep the signing environment restricted to `main`. Install the [CodeRabbit GitHub App](https://github.com/apps/coderabbitai) for this repository to enable the automatic reviews configured in `.coderabbit.yaml`.
