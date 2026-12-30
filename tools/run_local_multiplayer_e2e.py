#!/usr/bin/env python3
"""Run real Nearby/ONNX instrumentation on two distinct devices or emulators using only the QA app."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
import io
import json
from pathlib import Path
import re
import shlex
import subprocess
import tarfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "de.koehlerspeyer.games.kritzelguess.qa"
TEST_PACKAGE = PACKAGE + ".test"
RUNNER = TEST_PACKAGE + "/de.koehlerspeyer.games.kritzelguess.KritzelGuessTestRunner"
TEST_CLASS = "de.koehlerspeyer.games.kritzelguess.LocalNetworkMultiplayerTest"
DEFAULT_ADB = Path("/tmp/kritzelguess-android-sdk/platform-tools/adb")
WIFI_SECONDS = 30
READABLE_RESTRICTION_API = 35
WIRELESS_SERVICE = re.compile(r"adb-(?P<hardware>.+)-[^-.]+\._adb-tls-connect\._tcp\.?")


def adb(args, serial, *command, timeout=30, check=True, binary=False):
    result = subprocess.run(
        [str(args.adb), "-s", serial, *command], capture_output=True,
        text=not binary, timeout=timeout, check=False,
    )
    if check and result.returncode:
        detail = result.stderr if not binary else result.stderr.decode(errors="replace")
        raise RuntimeError(f"ADB {serial}: {detail.strip()}")
    return result.stdout


def device_info(args, serial):
    def prop(name):
        return adb(args, serial, "shell", "getprop", name).strip()
    is_emulator = prop("ro.boot.qemu") == "1"
    return {
        "adbSerial": serial,
        # All emulators share one serial number. Their AVD name also unmasks a second ADB address.
        "hardwareSerial": prop("ro.boot.qemu.avd_name") if is_emulator else prop("ro.serialno") or prop("ro.boot.serialno"),
        "isEmulator": is_emulator,
        "model": prop("ro.product.model"),
        "manufacturer": prop("ro.product.manufacturer"),
        "apiLevel": int(prop("ro.build.version.sdk")),
        "googlePlayServices": bool(adb(args, serial, "shell", "pm", "path", "com.google.android.gms").strip()),
    }


def wireless_hardware_id(serial):
    """Return the hardware ID inside a wireless ADB service name, or None for other serials."""
    match = WIRELESS_SERVICE.fullmatch(serial)
    return match["hardware"] if match else None


def select_serial(role, requested, serials):
    """Pick the requested serial, or the one wireless service with its exact hardware ID."""
    if requested in serials:
        return requested
    hardware_id = wireless_hardware_id(requested)
    matches = [serial for serial in serials if hardware_id and wireless_hardware_id(serial) == hardware_id]
    if len(matches) > 1:
        raise RuntimeError(f"{role} hardware ID {hardware_id} matches several services: {matches}")
    if not matches:
        raise RuntimeError(f"{role} device {requested} is not connected; available: {serials}")
    return matches[0]


def resolve_devices(args):
    output = subprocess.check_output([str(args.adb), "devices"], text=True)
    serials = [line.split()[0] for line in output.splitlines()[1:] if line.endswith("\tdevice")]
    result = {}
    for role, requested in (("host", args.host), ("guest", args.guest)):
        result[role] = device_info(args, select_serial(role, requested, serials))
    identities = [device["hardwareSerial"] for device in result.values()]
    if any(not value or value.lower() == "unknown" for value in identities):
        raise RuntimeError("Cannot verify two devices without their hardware serials or AVD names")
    if len(set(identities)) != 2:
        raise RuntimeError("Both ADB endpoints refer to the SAME device")
    return result


def verify_apk(args, path, expected):
    if not path.is_file():
        raise RuntimeError(f"Missing APK: {path}; build the isolatedGameTest variant first")
    sdk = args.adb.parent.parent
    tools = sorted((sdk / "build-tools").glob("*/aapt2"), reverse=True)
    if not tools:
        raise RuntimeError("aapt2 is required to verify QA package IDs before installation")
    output = subprocess.check_output([str(tools[0]), "dump", "badging", str(path)], text=True)
    match = re.search(r"package: name='([^']+)'", output)
    if not match or match.group(1) != expected:
        raise RuntimeError(f"Refusing to install {path}: expected isolated package {expected}")


@contextmanager
def wifi_direct_forbidden(args, devices):
    """Keep Nearby on emulators away from Wi-Fi Direct. The setting outlives the test, so put it back."""
    def forbid(serial, value):
        adb(args, serial, "shell", "su", "0", "pm", "set-user-restriction", "no_wifi_direct", value)
    emulators = [info for info in devices.values() if info["isEmulator"]]
    old = [info["adbSerial"] for info in emulators if info["apiLevel"] < READABLE_RESTRICTION_API]
    if old:
        raise RuntimeError(f"Emulators need API {READABLE_RESTRICTION_API} or newer to restore Wi-Fi Direct: {', '.join(old)}")
    changed = []
    try:
        for serial in (info["adbSerial"] for info in emulators):
            if adb(args, serial, "shell", "pm", "get-user-restriction", "no_wifi_direct").strip() != "true":
                changed.append(serial)
                forbid(serial, "1")
        yield
    finally:
        failed = []
        for serial in changed:
            try:
                forbid(serial, "0")
            except (RuntimeError, subprocess.TimeoutExpired):
                failed.append(serial)
        if failed:
            raise RuntimeError(f"Wi-Fi Direct is still forbidden on {', '.join(failed)}")


def reset_emulator_radio(args, info):
    """Give each case a working virtual Wi-Fi; a hotspot that Nearby left behind keeps it switched off."""
    serial = info["adbSerial"]
    adb(args, serial, "shell", "am", "force-stop", "com.google.android.gms")
    for state in ("disable", "enable"):
        adb(args, serial, "shell", "svc", "wifi", state)
    deadline = time.monotonic() + WIFI_SECONDS
    while "Wifi is connected" not in adb(args, serial, "shell", "cmd", "wifi", "status", check=False):
        if time.monotonic() >= deadline:
            raise RuntimeError(f"The virtual Wi-Fi of {serial} did not connect within {WIFI_SECONDS} seconds")
        time.sleep(.5)


def prepare_devices(args, devices):
    """Prepare all devices at the same time and report the first failure."""
    def prepare(info):
        prepare_device(args, info)
        if info["isEmulator"]:
            reset_emulator_radio(args, info)
    with ThreadPoolExecutor(max_workers=len(devices)) as pool:
        list(pool.map(prepare, devices.values()))


def describe_devices(devices):
    count = sum(info["isEmulator"] for info in devices.values())
    return f"{len(devices) - count} physical devices and {count} emulators"


def prepare_device(args, info):
    serial = info["adbSerial"]
    if not args.skip_install:
        verify_apk(args, args.app_apk, PACKAGE)
        verify_apk(args, args.test_apk, TEST_PACKAGE)
        adb(args, serial, "install", "-r", "-d", str(args.app_apk), timeout=120)
        adb(args, serial, "install", "-r", "-d", str(args.test_apk), timeout=120)
    if not adb(args, serial, "shell", "pm", "path", PACKAGE).strip():
        raise RuntimeError(f"QA package is not installed on {serial}")
    adb(args, serial, "shell", "am", "force-stop", PACKAGE)
    # Reset only the dedicated QA application; never clear or uninstall the production app.
    output = adb(args, serial, "shell", "pm", "clear", PACKAGE)
    if "Success" not in output:
        raise RuntimeError(f"Could not clear QA-only data on {serial}: {output}")
    permissions = ["BLUETOOTH_SCAN", "BLUETOOTH_ADVERTISE", "BLUETOOTH_CONNECT"]
    if info["apiLevel"] <= 32:
        permissions += ["ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION"]
    else:
        permissions += ["NEARBY_WIFI_DEVICES", "POST_NOTIFICATIONS"]
    if info["apiLevel"] >= 37:
        permissions.append("ACCESS_LOCAL_NETWORK")
    for permission in permissions:
        adb(args, serial, "shell", "pm", "grant", PACKAGE, "android.permission." + permission)
    if info["apiLevel"] >= 33:
        adb(args, serial, "shell", "cmd", "locale", "set-app-locales", PACKAGE,
            "--user", "0", "--locales", "en")
    # Only the QA package locale changes; no system or production-app locale is changed.


def status_path(prefix, role):
    return f"files/e2e/{prefix}-{role}.json"


def read_status(args, info, prefix, role):
    raw = adb(args, info["adbSerial"], "exec-out", "run-as", PACKAGE, "cat", status_path(prefix, role), check=False)
    try:
        return json.loads(raw)
    except (ValueError, TypeError):
        return {}


def write_marker(args, info, prefix, name, value):
    path = f"files/e2e/{prefix}-{name}"
    command = "printf %s " + shlex.quote(value) + " > " + shlex.quote(path)
    remote = "run-as " + shlex.quote(PACKAGE) + " sh -c " + shlex.quote(command)
    adb(args, info["adbSerial"], "shell", remote)


def release_barriers(args, devices, prefix, states, released):
    host, guest = states.get("host", {}), states.get("guest", {})
    milestones = [set(state.get("milestones", [])) for state in (host, guest)]
    if "drop" not in released and all("reconnect_observer_ready" in events for events in milestones):
        for info in devices.values():
            write_marker(args, info, prefix, "drop", "observers-ready")
        released.add("drop")
    if "configure" not in released and all("reconnected" in events for events in milestones):
        for info in devices.values():
            write_marker(args, info, prefix, "configure", "recovered")
        released.add("configure")
    paired_markers = {
        "pause-drop": "pause_observer_ready",
        "pause-check": "pause_observed",
        "pause-release": "pause_frozen",
        "pause-complete": "pause_resumed",
        "isolate": "isolation_ready",
        "defeat": "defeated",
    }
    for marker, milestone in paired_markers.items():
        if marker not in released and all(milestone in events for events in milestones):
            for info in devices.values():
                write_marker(args, info, prefix, marker, "checked")
            released.add(marker)
    if "results" not in released and all("results_checked" in events for events in milestones):
        for info in devices.values():
            write_marker(args, info, prefix, "results", "checked")
        released.add("results")
    removal_checked = "host_alone" in milestones[0] and "removed_without_rejoin" in milestones[1]
    if "removal" not in released and removal_checked:
        for info in devices.values():
            write_marker(args, info, prefix, "removal", "checked")
        released.add("removal")
    if host.get("round") == guest.get("round") and host.get("round") and host.get("matchId") == guest.get("matchId"):
        if host.get("targetId") != guest.get("targetId"):
            raise AssertionError("Devices received different targets in the same round")


def collect_artifacts(args, info, prefix, role, directory, state):
    destination = directory / role
    destination.mkdir(parents=True, exist_ok=True)
    raw = adb(args, info["adbSerial"], "exec-out", "run-as", PACKAGE, "tar", "-C", "files/e2e", "-cf", "-", ".", check=False, binary=True)
    if raw:
        try:
            with tarfile.open(fileobj=io.BytesIO(raw)) as archive:
                for member in archive:
                    name = Path(member.name).name
                    if member.isfile() and name.startswith(prefix) and member.size <= 32 * 1024 * 1024:
                        stream = archive.extractfile(member)
                        if stream is not None:
                            (destination / name).write_bytes(stream.read())
        except tarfile.TarError as error:
            (destination / "artifact-error.txt").write_text(str(error))
    pid = state.get("processId")
    if pid:
        logs = adb(args, info["adbSerial"], "logcat", "-d", "--pid", str(pid), "-t", "2000", check=False)
        (destination / "logcat.txt").write_text(logs)


def collect_attempt_artifacts(args, devices, prefix, directory, processes, logs, states):
    errors = {}
    for role, info in devices.items():
        try:
            state = read_status(args, info, prefix, role)
            states[role] = state or states.get(role, {})
            collect_artifacts(args, info, prefix, role, directory, states[role])
        except (OSError, RuntimeError, subprocess.SubprocessError) as error:
            errors[role] = str(error)
        process = processes.get(role)
        if process and process.poll() is None:
            try:
                adb(args, info["adbSerial"], "shell", "am", "force-stop", PACKAGE, check=False)
            except (OSError, subprocess.SubprocessError) as error:
                errors[role] = str(error)
            process.terminate()
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                process.kill()
    for stream in logs.values():
        stream.close()
    return errors


def run_case(args, devices, scenario):
    run_id = uuid.uuid4().hex[:8]
    prefix = f"{run_id}-{scenario}"
    directory = args.output / prefix
    directory.mkdir(parents=True)
    processes, logs, states, released = {}, {}, {}, set()
    failure = None
    is_setup_complete = False
    try:
        prepare_devices(args, devices)
        # Installing the second APK can outlast the first device's short display timeout.
        for info in devices.values():
            adb(args, info["adbSerial"], "shell", "input", "keyevent", "KEYCODE_WAKEUP")
            adb(args, info["adbSerial"], "shell", "wm", "dismiss-keyguard", check=False)
        is_setup_complete = True
        for role, info in devices.items():
            log = (directory / f"{role}-instrumentation.txt").open("w")
            logs[role] = log
            command = [str(args.adb), "-s", info["adbSerial"], "shell", "am", "instrument", "-w", "-r",
                       "-e", "class", TEST_CLASS, "-e", "role", role, "-e", "case", scenario,
                       "-e", "runId", run_id, RUNNER]
            processes[role] = subprocess.Popen(command, stdout=log, stderr=subprocess.STDOUT)
        deadline, last_progress = time.monotonic() + args.timeout, None
        while time.monotonic() < deadline:
            states = {role: read_status(args, info, prefix, role) for role, info in devices.items()}
            release_barriers(args, devices, prefix, states, released)
            progress = tuple((role, state.get("stage"), state.get("waitingFor"), state.get("round"), state.get("localPhase"), state.get("recognizedCount"))
                             for role, state in states.items())
            if progress != last_progress:
                print(json.dumps({"case": scenario, "progress": progress}), flush=True)
                last_progress = progress
            failed = {role: state.get("error") for role, state in states.items() if state.get("stage") == "failed"}
            if failed:
                raise AssertionError(json.dumps(failed, indent=2))
            if all(process.poll() is not None for process in processes.values()):
                break
            time.sleep(.5)
        else:
            raise TimeoutError(f"{scenario} exceeded {args.timeout} seconds")
        states = {role: read_status(args, info, prefix, role) for role, info in devices.items()}
        for log in logs.values():
            log.flush()
        for role, process in processes.items():
            output = (directory / f"{role}-instrumentation.txt").read_text()
            if process.returncode or not re.search(r"OK \(1 test\)", output):
                raise AssertionError(f"{role} instrumentation failed:\n{output[-8000:]}")
            if "done" not in states.get(role, {}).get("milestones", []):
                raise AssertionError(f"{role} did not complete all real-device assertions")
    except (AssertionError, OSError, RuntimeError, TimeoutError, subprocess.SubprocessError) as error:
        failure = str(error)
    finally:
        artifact_errors = collect_attempt_artifacts(args, devices, prefix, directory, processes, logs, states)
        if failure is None and artifact_errors:
            failure = "Artifact collection failed: " + json.dumps(artifact_errors)
    report = {"case": scenario, "runId": run_id, "passed": failure is None, "failure": failure,
              "setupCompleted": is_setup_complete, "artifactErrors": artifact_errors,
              "devices": devices, "barriersReleased": sorted(released), "states": states,
              "internetDisabledByRunner": False,
              "scope": f"{describe_devices(devices)}: real Nearby, drawing input APIs, bundled ONNX, replay transfer and UI; external internet availability is unchanged."}
    (directory / "report.json").write_text(json.dumps(report, indent=2))
    print(f"{scenario}: {'PASS' if failure is None else 'FAIL'}; report: {directory / 'report.json'}", flush=True)
    return report


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", type=Path, default=DEFAULT_ADB)
    parser.add_argument("--host", required=True, help="Host ADB serial or wireless service name")
    parser.add_argument("--guest", required=True, help="Guest ADB serial of another device or emulator")
    parser.add_argument("--case", choices=("all", "points", "survival", "isolation"), default="all")
    parser.add_argument("--skip-install", action="store_true", help="Use already installed QA APKs")
    parser.add_argument("--app-apk", type=Path, default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/debug/KritzelGuess-debug.apk")
    parser.add_argument("--test-apk", type=Path, default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/androidTest/debug/KritzelGuess-debug-androidTest.apk")
    parser.add_argument("--output", type=Path, default=Path("/tmp/kritzelguess-multiplayer-e2e"))
    parser.add_argument("--timeout", type=float, default=600, help="Maximum seconds per case")
    return parser.parse_args()


def main():
    args = parse_args()
    if not args.skip_install:
        verify_apk(args, args.app_apk, PACKAGE)
        verify_apk(args, args.test_apk, TEST_PACKAGE)
    devices = resolve_devices(args)
    print(json.dumps({"devices": devices}, indent=2), flush=True)
    args.output.mkdir(parents=True, exist_ok=True)
    cases = ("points", "survival", "isolation") if args.case == "all" else (args.case,)
    reports = [run_case(args, devices, scenario) for scenario in cases]
    (args.output / "summary.json").write_text(json.dumps(reports, indent=2))
    raise SystemExit(0 if all(report["passed"] for report in reports) else 1)


if __name__ == "__main__":
    main()
