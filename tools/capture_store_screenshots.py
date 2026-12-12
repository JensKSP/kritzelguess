#!/usr/bin/env python3
# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Capture the current English game on an emulator, restoring its display settings afterward."""

import argparse
from contextlib import contextmanager
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile

from run_local_multiplayer_e2e import PACKAGE, ROOT, RUNNER, TEST_PACKAGE, verify_apk

PROFILES = {
    "phone": ("1080x1920", "420"),
    "tablet": ("2560x1440", "320"),
    "tablet-portrait": ("1440x2560", "320"),
}
TEST_CLASS = "de.koehlerspeyer.games.kritzelguess.StoreScreenshotCaptureTest"
IMAGES = ("01-home", "02-pass-and-play", "03-drawing", "04-recognized", "05-all-you-can-draw", "06-nearby-lobby")


def run(args, *command, binary=False):
    # The standalone journey can play three 60-second rounds before saving the other screens.
    timeout = 300 if command[:3] == ("shell", "am", "instrument") else 180
    return subprocess.check_output(
        [str(args.adb), "-s", args.serial, *command], text=not binary, timeout=timeout,
    )


def shell(args, *command):
    return run(args, "shell", *command).strip()


def override(value):
    match = re.search(r"Override (?:size|density): (.+)", value)
    return match.group(1).strip() if match else "reset"


def settings(args, action, key, value=None):
    command = ["settings", action, "system", key]
    if value is not None:
        command.append(value)
    return shell(args, *command)


def prepare_profile(args, size, density, package):
    if not package.endswith(".qa"):
        raise ValueError("Only QA packages can be reset")
    shell(args, "wm", "size", size)
    shell(args, "wm", "density", density)
    shell(args, "am", "force-stop", package)
    if shell(args, "pm", "clear", package) != "Success":
        raise RuntimeError("Could not reset the isolated QA app")
    api = int(shell(args, "getprop", "ro.build.version.sdk"))
    permissions = ["BLUETOOTH_SCAN", "BLUETOOTH_CONNECT", "BLUETOOTH_ADVERTISE"]
    permissions += ["ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"] if api <= 32 else ["NEARBY_WIFI_DEVICES"]
    if api >= 33:
        permissions.append("POST_NOTIFICATIONS")
    if api >= 37:
        permissions.append("ACCESS_LOCAL_NETWORK")
    for permission in permissions:
        shell(args, "pm", "grant", package, "android.permission." + permission)


def capture(args, profile, provenance):
    size, density = PROFILES[profile]
    prepare_profile(args, size, density, PACKAGE)
    output = run(args, "shell", "am", "instrument", "-w", "-r", "-e", "class", TEST_CLASS,
                 "-e", "role", "screenshots", "-e", "storeScreenshots", "1", RUNNER)
    evidence = ROOT / "build/store-screenshots" / profile
    evidence.mkdir(parents=True, exist_ok=True)
    (evidence / "instrumentation.txt").write_text(output)
    if "OK (1 test)" not in output or "FAILURES!!!" in output:
        raise RuntimeError(output)
    destination = args.output / profile
    destination.mkdir(parents=True, exist_ok=True)
    for name in IMAGES:
        data = run(args, "exec-out", "run-as", PACKAGE, "cat", f"files/store-screenshots/{name}.png", binary=True)
        with tempfile.NamedTemporaryFile(suffix=".png") as source:
            source.write(data)
            source.flush()
            subprocess.run(["magick", source.name, "-strip", "PNG24:" + str(destination / f"{name}.png")], check=True)
    metadata = json.loads(run(args, "exec-out", "run-as", PACKAGE, "cat", "files/store-screenshots/capture.json"))
    validate_playback(metadata)
    metadata.update({
        "profile": profile, "size": size, "density": density,
        "fingerprint": shell(args, "getprop", "ro.build.fingerprint"),
        "appSha256": hashlib.sha256(args.app_apk.read_bytes()).hexdigest(),
        **provenance,
        "images": {name + ".png": hashlib.sha256((destination / f"{name}.png").read_bytes()).hexdigest()
                   for name in IMAGES},
    })
    (evidence / "capture.json").write_text(json.dumps(metadata, indent=2) + "\n")
    print(f"Captured {profile}: {destination}", flush=True)


def validate_playback(metadata):
    playback = metadata.get("drawingPlacement", {}).get("playback", {})
    if (playback.get("input") != "touchscreen" or playback.get("strokeByStroke") is not True
            or playback.get("deliveredFrames", 0) < 2 or playback.get("penLiftPauseMs", 0) <= 0):
        raise ValueError("Captures require paced touchscreen strokes, not an instant complete drawing")
    progress = metadata.get("drawingCapture", {})
    if progress.get("frameCount", 0) < 1 or progress.get("visibleStrokes", 0) < 1:
        raise ValueError("The drawing screenshot must record in-progress stroke evidence")


def restore(args, size, density, rotation, demo, package):
    commands = [("am", "force-stop", package), ("wm", "size", size), ("wm", "density", density)]
    for key, value in rotation.items():
        commands.append(("settings", "delete", "system", key) if value == "null" else
                        ("settings", "put", "system", key, value))
    commands.append(("am", "broadcast", "-a", "com.android.systemui.demo", "--es", "command", "exit"))
    commands.append(("settings", "delete", "global", "sysui_demo_allowed") if demo == "null" else
                    ("settings", "put", "global", "sysui_demo_allowed", demo))
    errors = []
    for command in commands:
        try:
            shell(args, *command)
        except (subprocess.SubprocessError, OSError) as error:
            errors.append(f"{' '.join(command)}: {error}")
    if errors:
        raise RuntimeError("Emulator restoration failed after all commands were attempted:\n" + "\n".join(errors))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", type=Path, required=True)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--profile", choices=("all", *PROFILES), default="all")
    parser.add_argument("--output", type=Path, default=ROOT / "play-store/screenshots")
    parser.add_argument("--app-apk", type=Path,
                        default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/debug/KritzelGuess-debug.apk")
    parser.add_argument("--test-apk", type=Path,
                        default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/androidTest/debug/KritzelGuess-debug-androidTest.apk")
    args = parser.parse_args()
    # Capture outputs can replace tracked PNGs; retain the initial checkout state.
    provenance = {
        "gitCommit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
        "workingTreeModified": bool(subprocess.check_output(["git", "status", "--porcelain"], cwd=ROOT)),
    }
    with emulator(args, PACKAGE):
        for profile in PROFILES if args.profile == "all" else (args.profile,):
            capture(args, profile, provenance)


@contextmanager
def emulator(args, package):
    """Share the checked install and display restoration with external media workflows."""
    if not package.endswith(".qa"):
        raise ValueError("An isolated QA package is required")
    if shell(args, "getprop", "ro.kernel.qemu") != "1":
        raise SystemExit("Display overrides are restricted to emulators; use physical-device captures separately.")
    verify_apk(args, args.app_apk, package)
    verify_apk(args, args.test_apk, package + ".test")
    run(args, "install", "-r", str(args.app_apk))
    run(args, "install", "-r", str(args.test_apk))
    original_size = override(shell(args, "wm", "size"))
    original_density = override(shell(args, "wm", "density"))
    original_settings = {key: settings(args, "get", key) for key in ("accelerometer_rotation", "user_rotation")}
    original_demo = shell(args, "settings", "get", "global", "sysui_demo_allowed")
    try:
        settings(args, "put", "accelerometer_rotation", "0")
        settings(args, "put", "user_rotation", "0")
        shell(args, "input", "keyevent", "KEYCODE_WAKEUP")
        shell(args, "wm", "dismiss-keyguard")
        shell(args, "settings", "put", "global", "sysui_demo_allowed", "1")
        for command in (
            ("enter",), ("clock", "--es", "hhmm", "1200"),
            ("battery", "--es", "level", "100", "--es", "plugged", "false"),
            ("network", "--es", "wifi", "show", "--es", "level", "4", "--es", "fully", "true"),
            ("notifications", "--es", "visible", "false"),
        ):
            shell(args, "am", "broadcast", "-a", "com.android.systemui.demo", "--es", "command", *command)
        yield
    finally:
        restore(args, original_size, original_density, original_settings, original_demo, package)


if __name__ == "__main__":
    main()
