#!/usr/bin/env python3
# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Create a local Google Play upload key for a new app; never replaces existing keys."""

import os
from pathlib import Path
import secrets
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[1]


def main():
    properties = ROOT / "keystore.properties"
    directory = ROOT / ".signing"
    keystore = directory / "kritzelguess-upload.p12"
    certificate = directory / "upload-certificate.pem"
    if properties.exists() or keystore.exists() or certificate.exists():
        raise SystemExit("Signing material already exists. Reuse it; do not generate a replacement.")
    if not shutil.which("keytool"):
        raise SystemExit("Install a JDK and put keytool on PATH first.")
    for path in (properties, keystore, certificate):
        result = subprocess.run(
            ["git", "check-ignore", "--quiet", str(path)], cwd=ROOT, check=False
        )
        if result.returncode:
            raise SystemExit(f"Refusing to create signing material not excluded from Git: {path.name}")
    os.umask(0o077)
    directory.mkdir(mode=0o700, exist_ok=True)
    password = secrets.token_urlsafe(36)
    environment = dict(os.environ, KRITZELGUESS_UPLOAD_PASSWORD=password)
    subprocess.run(
        [
            "keytool", "-genkeypair", "-keystore", str(keystore), "-storetype", "PKCS12",
            "-alias", "kritzelguess-upload", "-keyalg", "RSA", "-keysize", "3072",
            "-sigalg", "SHA256withRSA", "-validity", "10000",
            "-dname", "CN=KritzelGuess Upload, OU=Android, O=KritzelGuess",
            "-storepass:env", "KRITZELGUESS_UPLOAD_PASSWORD",
            "-keypass:env", "KRITZELGUESS_UPLOAD_PASSWORD",
        ], env=environment, check=True, stdout=subprocess.DEVNULL,
    )
    subprocess.run(
        [
            "keytool", "-exportcert", "-rfc", "-keystore", str(keystore),
            "-alias", "kritzelguess-upload", "-storepass:env", "KRITZELGUESS_UPLOAD_PASSWORD",
            "-file", str(certificate),
        ], env=environment, check=True, stdout=subprocess.DEVNULL,
    )
    with properties.open("x", encoding="utf-8") as output:
        output.write(
            "# Private local upload credentials. Never commit or include in the release ZIP.\n"
            "storeFile=.signing/kritzelguess-upload.p12\n"
            f"storePassword={password}\nkeyAlias=kritzelguess-upload\nkeyPassword={password}\n"
        )
    print("Created the upload key and keystore.properties with owner-only permissions.")
    print("Back up .signing/ and keystore.properties securely outside this checkout.")
    print("Register this upload certificate in Play Console. The existing app signing key signs distributed APKs.")


if __name__ == "__main__":
    main()
