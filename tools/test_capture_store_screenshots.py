# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Check capture provenance while real tracked output files are replaced."""

import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import capture_store_screenshots as screenshots


class CaptureProvenanceTest(unittest.TestCase):
    def test_rejects_complete_drawing_injection(self):
        for playback in ({}, {"input": "document", "strokeByStroke": True},
                         {"input": "touchscreen", "strokeByStroke": False}):
            with self.subTest(playback=playback), self.assertRaises(ValueError):
                screenshots.validate_playback({"drawingPlacement": {"playback": playback}})

    def test_clean_checkout_stays_clean_in_all_capture_records(self):
        self.capture_profiles(initially_dirty=False)

    def test_preexisting_source_changes_are_recorded(self):
        self.capture_profiles(initially_dirty=True)

    def capture_profiles(self, initially_dirty):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary) / "checkout"
            root.mkdir()
            source = root / "source.txt"
            source.write_text("original source")
            for profile in screenshots.PROFILES:
                destination = root / "play-store/screenshots" / profile
                destination.mkdir(parents=True)
                for name in screenshots.IMAGES:
                    (destination / f"{name}.png").write_bytes(b"previous capture")
            subprocess.run(["git", "init", "-q", str(root)], check=True)
            subprocess.run(["git", "add", "."], cwd=root, check=True)
            subprocess.run(
                ["git", "-c", "user.name=Capture Test", "-c", "user.email=test@example.invalid",
                 "commit", "-qm", "Initial capture fixture"], cwd=root, check=True,
            )
            commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
            if initially_dirty:
                source.write_text("changed source")
            app = Path(temporary) / "qa.apk"
            app.write_bytes(b"test QA package")
            real_run = subprocess.run
            image = b"new capture bytes"

            def shell(args, *command):
                if command == ("getprop", "ro.kernel.qemu"):
                    return "1"
                if command == ("getprop", "ro.build.version.sdk"):
                    return "36"
                if command[:2] == ("pm", "clear"):
                    return "Success"
                return "null"

            def adb(args, *command, binary=False):
                if binary:
                    return image
                if command[-1] == "files/store-screenshots/capture.json":
                    return json.dumps({
                        "drawingPlacement": {"playback": {"input": "touchscreen", "strokeByStroke": True,
                                                        "deliveredFrames": 20, "penLiftPauseMs": 180}},
                        "drawingCapture": {"frameCount": 8, "visibleStrokes": 1},
                    })
                return "OK (1 test)"

            def convert(command, *args, **kwargs):
                if command[0] == "magick":
                    Path(command[-1].removeprefix("PNG24:")).write_bytes(Path(command[1]).read_bytes())
                    return subprocess.CompletedProcess(command, 0)
                return real_run(command, *args, **kwargs)

            with (
                patch.object(screenshots, "ROOT", root),
                patch.object(screenshots, "shell", side_effect=shell),
                patch.object(screenshots, "run", side_effect=adb),
                patch.object(screenshots, "verify_apk"),
                patch.object(screenshots.subprocess, "run", side_effect=convert),
                patch("sys.argv", ["capture", "--adb", "unused", "--serial", "emulator-5554",
                                   "--app-apk", str(app), "--test-apk", str(app)]),
                patch("builtins.print"),
            ):
                screenshots.main()

            self.assertTrue(subprocess.check_output(["git", "status", "--porcelain"], cwd=root))
            for profile in screenshots.PROFILES:
                metadata = json.loads((root / "build/store-screenshots" / profile / "capture.json").read_text())
                self.assertEqual(metadata["gitCommit"], commit)
                self.assertEqual(metadata["workingTreeModified"], initially_dirty, profile)
                self.assertEqual(metadata["appSha256"], hashlib.sha256(app.read_bytes()).hexdigest())
                self.assertEqual(set(metadata["images"]), {f"{name}.png" for name in screenshots.IMAGES})
                self.assertEqual(set(metadata["images"].values()), {hashlib.sha256(image).hexdigest()})


class CaptureRestorationTest(unittest.TestCase):
    def test_media_package_checks_precede_installation(self):
        with patch.object(screenshots, "run") as run, patch.object(screenshots, "shell", return_value="0"):
            with self.assertRaises(ValueError), screenshots.emulator(None, "de.example.game"):
                self.fail("A production package cannot enter the capture session")
            with self.assertRaises(SystemExit), screenshots.emulator(None, "de.example.game.media.qa"):
                self.fail("A physical device cannot enter the capture session")
            with self.assertRaises(ValueError):
                screenshots.prepare_profile(None, "1080x1920", "420", "de.example.game")
            run.assert_not_called()

    def test_capture_and_cleanup_failures_still_restore_remaining_settings(self):
        commands = []
        failures = {("am", "force-stop", screenshots.PACKAGE), ("wm", "density", "320")}

        def shell(args, *command):
            commands.append(command)
            if command in failures:
                raise subprocess.CalledProcessError(1, command)
            return {
                ("getprop", "ro.kernel.qemu"): "1",
                ("wm", "size"): "Override size: 800x1280",
                ("wm", "density"): "Override density: 320",
                ("settings", "get", "system", "accelerometer_rotation"): "1",
                ("settings", "get", "system", "user_rotation"): "null",
                ("settings", "get", "global", "sysui_demo_allowed"): "0",
            }.get(command, "")

        with (
            patch.object(screenshots, "shell", side_effect=shell),
            patch.object(screenshots, "run"),
            patch.object(screenshots, "verify_apk"),
            patch.object(screenshots, "capture", side_effect=ValueError("capture failed")),
            patch.object(screenshots.subprocess, "check_output", side_effect=["test-commit", b""]),
            patch("sys.argv", ["capture", "--adb", "unused", "--serial", "emulator-5554"]),
        ):
            with self.assertRaises(RuntimeError) as raised:
                screenshots.main()

        self.assertIsInstance(raised.exception.__context__, ValueError)
        for command in failures:
            self.assertIn(" ".join(command), str(raised.exception))
        self.assertIn(("wm", "size", "800x1280"), commands)
        self.assertIn(("settings", "put", "system", "accelerometer_rotation", "1"), commands)
        self.assertIn(("settings", "delete", "system", "user_rotation"), commands)
        self.assertIn(("am", "broadcast", "-a", "com.android.systemui.demo", "--es", "command", "exit"), commands)
        self.assertEqual(commands[-1], ("settings", "put", "global", "sysui_demo_allowed", "0"))


if __name__ == "__main__":
    unittest.main()
