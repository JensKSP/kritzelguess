#!/usr/bin/env python3
# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Verify the signed AAB, model bytes, 64-bit ELF alignment and Play listing assets."""

import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
AAB = ROOT / "KritzelGuess/build/outputs/bundle/release/KritzelGuess-release.aab"


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def inspect_protobuf():
    cache = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches/modules-2/files-2.1"
    jars = []
    for artifact in ("com.android.tools.build/bundletool", "com.android.tools.build/aapt2-proto",
                     "com.google.protobuf/protobuf-java"):
        candidates = sorted(
            (p for p in (cache / artifact).glob("*/*/*.jar") if not p.name.endswith(("-sources.jar", "-javadoc.jar"))),
            key=lambda p: p.stat().st_mtime, reverse=True,
        )
        require(candidates, f"Missing Gradle dependency {artifact}; build the release first.")
        jars.append(str(candidates[0]))
    result = subprocess.run(
        ["java", "--class-path", os.pathsep.join(jars), str(ROOT / "tools/InspectPlayBundle.java"), str(AAB)],
        text=True, capture_output=True, check=True,
    )
    return dict(line.split("=", 1) for line in result.stdout.splitlines() if "=" in line)


def inspect_native(bundle):
    counts = {}
    for entry in bundle.infolist():
        if not entry.filename.startswith("base/lib/") or not entry.filename.endswith(".so"):
            continue
        abi = entry.filename.split("/")[2]
        counts[abi] = counts.get(abi, 0) + 1
        if abi not in ("arm64-v8a", "x86_64"):
            continue
        data = bundle.read(entry)
        require(data[:5] == b"\x7fELF\x02", f"Not a 64-bit ELF: {entry.filename}")
        endian = "<" if data[5] == 1 else ">"
        offset = struct.unpack_from(endian + "Q", data, 32)[0]
        size, count = struct.unpack_from(endian + "HH", data, 54)
        segments = [offset + index * size for index in range(count)
                    if struct.unpack_from(endian + "I", data, offset + index * size)[0] == 1]
        require(segments, f"No ELF load segments: {entry.filename}")
        for segment in segments:
            alignment = struct.unpack_from(endian + "Q", data, segment + 48)[0]
            require(alignment >= 16384, f"Not 16 KB aligned: {entry.filename}")
    require("arm64-v8a" in counts, "Missing arm64 libraries")
    if "x86" in counts:
        require("x86_64" in counts, "Missing x86_64 libraries")
    return counts


def inspect_assets(bundle):
    count = 0
    entries = set(bundle.namelist())
    for folder in ("ml", "references", "licenses/artwork"):
        directory = ROOT / "KritzelGuess/src/main/assets" / folder
        require(directory.is_dir(), f"Missing source assets: {directory}")
        for asset in directory.rglob("*"):
            if asset.is_file():
                name = "base/assets/" + folder + "/" + asset.relative_to(directory).as_posix()
                require(name in entries, f"Missing asset: {name}")
                require(bundle.read(name) == asset.read_bytes(), f"Changed asset: {name}")
                count += 1
    return count


def inspect_listing():
    limits = {"title.txt": 30, "short-description.txt": 80, "full-description.txt": 4000, "release-notes.txt": 500}
    for directory in (ROOT / "play-store/listing").iterdir():
        for name, limit in limits.items():
            text = (directory / name).read_text(encoding="utf-8").strip()
            require(0 < len(text) <= limit, f"Listing length invalid: {directory.name}/{name}: {len(text)}")
    expected = {"icon-512.png": (512, 512, 6), "feature-1024x500.png": (1024, 500, 2)}
    for name, dimensions in expected.items():
        path = ROOT / "play-store/graphics" / name
        data = path.read_bytes()
        require(data[:8] == b"\x89PNG\r\n\x1a\n", f"Invalid PNG: {name}")
        width, height, depth, colour = struct.unpack_from(">IIBB", data, 16)
        require((width, height, colour) == dimensions and depth == 8, f"Invalid size or PNG type: {name}")
        if name.startswith("icon"):
            require(len(data) <= 1024 * 1024, "Play icon exceeds 1 MiB")
    shots = sorted((ROOT / "play-store/screenshots/phone").glob("*.png"))
    require(len(shots) >= 2, "At least two real phone screenshots are required")
    for path in (ROOT / "play-store/screenshots").rglob("*.png"):
        data = path.read_bytes()
        width, height, depth, colour = struct.unpack_from(">IIBB", data, 16)
        require(min(width, height) >= 320 and max(width, height) <= 3840,
                f"Invalid screenshot dimensions: {path.name}")
        require(max(width, height) <= min(width, height) * 2.3, f"Screenshot aspect ratio: {path.name}")
        require(depth == 8 and colour == 2, f"Screenshot must be RGB PNG without alpha: {path.name}")
    return len(shots)


def inspect_apk():
    properties_file = ROOT / "local.properties"
    properties = dict(line.split("=", 1) for line in properties_file.read_text().splitlines()
                      if "=" in line and not line.startswith("#")) if properties_file.is_file() else {}
    sdk = properties.get("sdk.dir") or os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    require(sdk, "Set sdk.dir in local.properties or ANDROID_HOME to verify the release APK")
    build = (ROOT / "KritzelGuess/build.gradle.kts").read_text()
    tools_version = re.search(r'buildToolsVersion = "([^"]+)"', build).group(1)
    sdk_tools = Path(sdk) / "build-tools" / tools_version
    apk = ROOT / "KritzelGuess/build/outputs/apk/release/KritzelGuess-release.apk"
    for command in ([str(sdk_tools / "apksigner"), "verify", str(apk)],
                    [str(sdk_tools / "zipalign"), "-c", "-P", "16", "4", str(apk)]):
        subprocess.run(command, check=True, capture_output=True, text=True)
    return "signature and 16 KB ZIP alignment verified"


def main():
    require(AAB.is_file(), "Build :KritzelGuess:bundleRelease first")
    signature = subprocess.run(
        ["jarsigner", "-J-Duser.language=en", "-verify", str(AAB)], text=True, capture_output=True, check=True,
    )
    require("jar verified." in signature.stdout, "The release bundle is unsigned or has an invalid signature")
    info = inspect_protobuf()
    with zipfile.ZipFile(AAB) as bundle:
        info["nativeLibraries"] = inspect_native(bundle)
        info["verifiedAssets"] = inspect_assets(bundle)
    info["phoneScreenshots"] = inspect_listing()
    info["releaseApk"] = inspect_apk()
    info["sha256"] = hashlib.sha256(AAB.read_bytes()).hexdigest()
    info["bundleBytes"] = AAB.stat().st_size
    info["signature"] = "verified"
    output = ROOT / "build/play-release-checks.json"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(info, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(info, indent=2))


if __name__ == "__main__":
    main()
