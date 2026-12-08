#!/usr/bin/env python3
"""Complete real-model solo games on one device; install/reset only isolated QA application IDs."""

import argparse
import io
import json
from pathlib import Path
import subprocess
import tarfile
import time
import uuid

from run_local_multiplayer_e2e import (
    DEFAULT_ADB, PACKAGE, ROOT, RUNNER, TEST_PACKAGE, adb, device_info, verify_apk,
)

TEST_CLASS = "de.koehlerspeyer.games.kritzelguess.LocalSoloAcceptanceTest"
POINTS_MODES = ("EASY", "MEDIUM", "DIFFICULT", "RANDOM", "INCREASING")
STREAK_MODES = ("EASY", "MEDIUM", "DIFFICULT")


def prepare_device(args, serial):
    if not args.skip_install:
        verify_apk(args, args.app_apk, PACKAGE)
        verify_apk(args, args.test_apk, TEST_PACKAGE)
        adb(args, serial, "install", "-r", "-d", str(args.app_apk), timeout=120)
        adb(args, serial, "install", "-r", "-d", str(args.test_apk), timeout=120)
    if not adb(args, serial, "shell", "pm", "path", PACKAGE).strip():
        raise RuntimeError("The isolated QA package is not installed")
    adb(args, serial, "shell", "am", "force-stop", PACKAGE)
    cleared = adb(args, serial, "shell", "pm", "clear", PACKAGE)
    if "Success" not in cleared:
        raise RuntimeError("Could not reset isolated QA application data: " + cleared)


def collect_artifacts(args, prefix, directory):
    data = adb(args, args.serial, "exec-out", "run-as", PACKAGE, "tar", "-c", "-C", "files", "solo-e2e",
               check=False, binary=True)
    if data:
        with tarfile.open(fileobj=io.BytesIO(data)) as archive:
            for member in archive.getmembers():
                name = Path(member.name).name
                if member.isfile() and name.startswith(prefix):
                    source = archive.extractfile(member)
                    if source:
                        (directory / name).write_bytes(source.read())
    status = directory / f"{prefix}.json"
    try:
        pid = json.loads(status.read_text()).get("processId")
    except (OSError, ValueError):
        pid = None
    if isinstance(pid, int) and not isinstance(pid, bool) and pid > 0:
        logcat = adb(args, args.serial, "logcat", "-d", "--pid", str(pid), "-t", "2000", check=False)
        (directory / "logcat.txt").write_text(logcat)
    else:
        (directory / "logcat-unavailable.txt").write_text("No journaled QA process ID; no global logs collected.\n")


def run_case(args, device, game_format, mode):
    run_id = uuid.uuid4().hex[:8]
    prefix = f"{run_id}-solo-{game_format}-{mode.lower()}"
    directory = args.output / prefix
    directory.mkdir(parents=True, exist_ok=True)
    report = {
        "caseId": f"SOLO-{game_format.upper()}-{mode}", "runId": run_id,
        "device": device, "passed": False, "failure": None,
        "scope": "Real app UI, local ONNX, drawing document and unmodified wall clock; QA data only.",
        "covered": ["complete_game", "real_recognition", "undo_clear", "guess_history", "result_lock",
                    "real_timeout", "summary", "leaderboard_qualification", "play_again", "timer_30_120_settings",
                    "english_home_help_options_screenshots"],
        "notCovered": ["writing_detection", "every_possible_target", "120_second_wall_clock_timeout",
                       "process_death", "multiplayer", "auto_advance_enabled"],
    }
    began_at = time.monotonic()
    try:
        prepare_device(args, args.serial)
        command = [str(args.adb), "-s", args.serial, "shell", "am", "instrument", "-w", "-r",
                   "-e", "class", TEST_CLASS, "-e", "role", "solo", "-e", "solo", "1",
                   "-e", "soloFormat", game_format, "-e", "soloMode", mode,
                   "-e", "runId", run_id, RUNNER]
        with (directory / "instrumentation.txt").open("w") as log:
            result = subprocess.run(command, stdout=log, stderr=subprocess.STDOUT, timeout=args.timeout, check=False)
        collect_artifacts(args, prefix, directory)
        status = json.loads((directory / f"{prefix}.json").read_text())
        report["status"] = status
        output = (directory / "instrumentation.txt").read_text()
        if result.returncode or "FAILURES!!!" in output or status.get("stage") != "done":
            raise AssertionError(status.get("error") or output[-8000:])
        report["passed"] = True
    except (OSError, ValueError, RuntimeError, AssertionError, subprocess.SubprocessError, tarfile.TarError) as error:
        report["failure"] = str(error)
        adb(args, args.serial, "shell", "am", "force-stop", PACKAGE, check=False)
        try:
            collect_artifacts(args, prefix, directory)
        except (OSError, subprocess.SubprocessError, tarfile.TarError):
            pass
    report["elapsedSeconds"] = round(time.monotonic() - began_at, 2)
    (directory / "report.json").write_text(json.dumps(report, indent=2))
    print(f"{report['caseId']}: {'PASS' if report['passed'] else 'FAIL'}; {directory / 'report.json'}", flush=True)
    return report


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", type=Path, default=DEFAULT_ADB)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--format", choices=("all", "points", "survival"), default="all")
    parser.add_argument("--mode", choices=("all", *POINTS_MODES), default="all")
    parser.add_argument("--skip-install", action="store_true")
    parser.add_argument("--app-apk", type=Path,
                        default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/debug/KritzelGuess-debug.apk")
    parser.add_argument("--test-apk", type=Path,
                        default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/androidTest/debug/KritzelGuess-debug-androidTest.apk")
    parser.add_argument("--output", type=Path, default=Path("/tmp/kritzelguess-solo-acceptance"))
    parser.add_argument("--timeout", type=float, default=240)
    return parser.parse_args()


def main():
    args = parse_args()
    device = device_info(args, args.serial)
    args.output.mkdir(parents=True, exist_ok=True)
    formats = ("points", "survival") if args.format == "all" else (args.format,)
    cases = [(game_format, mode) for game_format in formats
             for mode in (POINTS_MODES if game_format == "points" else STREAK_MODES)
             if args.mode == "all" or mode == args.mode]
    if not cases:
        raise SystemExit("The selected mode is unavailable in this game format")
    reports = [run_case(args, device, game_format, mode) for game_format, mode in cases]
    (args.output / "summary.json").write_text(json.dumps(reports, indent=2))
    raise SystemExit(0 if all(report["passed"] for report in reports) else 1)


if __name__ == "__main__":
    main()
