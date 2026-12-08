#!/usr/bin/env bash
# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
set -euo pipefail
cd "$(dirname "$0")/.."

version_dir=$(mktemp -d)
trap 'rm -rf "$version_dir"' EXIT
version_file=${KRITZELGUESS_RELEASE_VERSION_FILE:-}
if [[ -z "$version_file" ]]; then
  tag=$(python3 .github/scripts/android_version.py play-tag)
  gh release download "$tag" --repo JensKSP/kritzelguess --pattern version.json --dir "$version_dir"
  version_file="$version_dir/version.json"
fi
android_version=$(python3 .github/scripts/android_version.py play-version "$version_file")
read -r version_name version_code <<< "$android_version"

python3 tools/build_store_assets.py
bash gradlew checkSourceFileSize check :KritzelGuess:assembleRelease :KritzelGuess:bundleRelease \
  "-PdistributionVersionName=$version_name" "-PdistributionVersionCode=$version_code"
python3 tools/verify_play_release.py
python3 - "$version_file" <<'PY_VERSION'
import json
import sys
from pathlib import Path
expected = json.loads(Path(sys.argv[1]).read_text())
manifest = json.loads(Path("build/play-release-checks.json").read_text())
if manifest["versionName"] != expected["versionName"] or int(manifest["versionCode"]) != expected["versionCode"]:
    raise SystemExit("Play bundle version differs from the published release")
PY_VERSION
python3 - <<'PY'
import hashlib
import json
from pathlib import Path
import shutil
import zipfile

root = Path.cwd()
checks = json.loads((root / "build/play-release-checks.json").read_text())
release_name = f'KritzelGuess-{checks["versionName"]}-{checks["versionCode"]}-play'
destination = root / "build/play-store" / release_name
if destination.exists():
    shutil.rmtree(destination)
destination.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / "KritzelGuess/build/outputs/bundle/release/KritzelGuess-release.aab", destination)
shutil.copy2(root / "build/play-release-checks.json", destination / "checks.json")
shutil.copytree(root / "play-store", destination / "store", dirs_exist_ok=True)
mapping = root / "KritzelGuess/build/outputs/mapping/release/mapping.txt"
if mapping.is_file():
    shutil.copy2(mapping, destination / "mapping.txt")
certificate = root / ".signing/upload-certificate.pem"
if certificate.is_file():
    shutil.copy2(certificate, destination / "upload-certificate.pem")
files = sorted(p for p in destination.rglob("*") if p.is_file() and p.name != "SHA256SUMS")
(destination / "SHA256SUMS").write_text("".join(
    f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.relative_to(destination).as_posix()}\n"
    for p in files
))
archive = destination.parent / (release_name + ".zip")
with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED) as output:
    for path in sorted(destination.rglob("*")):
        if path.is_file():
            if path.name == "keystore.properties" or path.suffix in (".p12", ".jks", ".keystore"):
                raise SystemExit("Refusing to package private signing material")
            output.write(path, path.relative_to(destination.parent))
print(f"Prepared release folder: {destination}")
print(f"Prepared ZIP: {archive}")
print("Only the AAB goes in Play Console's release upload field. The ZIP is your handoff package.")
PY
