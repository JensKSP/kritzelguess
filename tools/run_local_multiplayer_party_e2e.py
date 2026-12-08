#!/usr/bin/env python3
"""Run real multi-device Nearby matches and connection boundaries on isolated QA apps."""

import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import uuid

import run_local_multiplayer_e2e as paired

ROLES = ("host", "guest1", "guest2", "guest3", "overflow")
TEST_CLASS = "de.koehlerspeyer.games.kritzelguess.LocalPartyMultiplayerTest"


def marker(args, devices, prefix, name, roles, value="checked"):
    for role in roles:
        paired.write_marker(args, devices[role], prefix, name, value)


def milestones(states, role):
    return set(states.get(role, {}).get("milestones", []))


def release_barriers(args, devices, prefix, states, released):
    roles = tuple(devices)
    members = tuple(role for role in devices if role != "overflow")
    if "join-guest1" not in released and all("lobby_created" in milestones(states, role) for role in members):
        marker(args, devices, prefix, "join-guest1", ("guest1",))
        released.add("join-guest1")
    for index, role in enumerate(members[1:], 1):
        confirmation = "confirm-" + role
        codes = [states.get(peer, {}).get("verificationCodes", {}).get(role, "") for peer in ("host", role)]
        if confirmation not in released and all(codes):
            if codes[0] != codes[1] or not re.fullmatch(r"\d{4}", codes[0]):
                raise AssertionError(f"Actual host/{role} verification codes differ: {codes}")
            marker(args, devices, prefix, confirmation, ("host", role), codes[0])
            released.add(confirmation)
            print(f"Verified physical host/{role} code {codes[0]}", flush=True)
        if index < len(members) - 1:
            next_join = "join-" + members[index + 1]
            if next_join not in released and all(f"joined_{role}" in milestones(states, peer) for peer in ("host", role)):
                marker(args, devices, prefix, next_join, (members[index + 1],))
                released.add(next_join)
    if "overflow" in devices:
        is_overflow_ready = "lobby_created" in milestones(states, "overflow")
        if "overflow-join" not in released and is_overflow_ready and all(
            "party_joined" in milestones(states, role) for role in members
        ):
            marker(args, devices, prefix, "overflow-join", ("overflow",))
            released.add("overflow-join")
        if "capacity" not in released and "capacity_rejected" in milestones(states, "overflow"):
            marker(args, devices, prefix, "capacity", roles)
            released.add("capacity")
        if "capacity-complete" not in released and all("capacity_checked" in milestones(states, role) for role in roles):
            marker(args, devices, prefix, "capacity-complete", roles)
            released.add("capacity-complete")
    stage_barriers = {
        "active-drop": "active_loss_ready",
        "active-freeze": "active_loss_paused",
        "host-drop": "host_loss_ready",
        "host-done": "host_loss_defeated",
        "spectator-next": "spectator_eliminated",
        "spectator-drop": "spectator_loss_ready",
        "settings_minimum": "settings_minimum",
        "settings_maximum": "settings_maximum",
        "settings_final": "settings_final",
        "settings_running": "settings_running",
        "normal-results": "normal_results",
        "normal-removed": "normal_removed",
    }
    for name, stage in stage_barriers.items():
        if name not in released and all(stage in milestones(states, role) for role in members):
            marker(args, devices, prefix, name, members)
            released.add(name)
    for number in range(1, 4):
        name = f"round-{number}"
        if name not in released and all(f"normal_round_checked_{number}" in milestones(states, role) for role in members):
            marker(args, devices, prefix, name, members)
            released.add(name)
    active_done = all("active_group_continued" in milestones(states, role) for role in (members[0], members[-1]))
    active_done &= all("active_victim_defeated" in milestones(states, role) for role in members[1:-1])
    if "active-done" not in released and active_done:
        marker(args, devices, prefix, "active-done", members)
        released.add("active-done")
    spectator_done = all("spectator_group_continued" in milestones(states, role) for role in members[:-1])
    spectator_done &= "spectator_defeated" in milestones(states, members[-1])
    if "spectator-done" not in released and spectator_done:
        marker(args, devices, prefix, "spectator-done", members)
        released.add("spectator-done")
    check_common_targets(states)


def check_common_targets(states):
    groups = {}
    for state in states.values():
        key = state.get("matchId"), state.get("round")
        target = state.get("targetId")
        if all(key) and target:
            groups.setdefault(key, set()).add(target)
    if any(len(targets) > 1 for targets in groups.values()):
        raise AssertionError("Devices received different real targets for the same match/round")


def read_states(args, devices, prefix):
    return {role: paired.read_status(args, info, prefix, role) for role, info in devices.items()}


def should_start_overflow(case, devices, states, processes):
    members = tuple(role for role in devices if role != "overflow")
    return (case == "capacity" and "overflow" in devices and "overflow" not in processes
            and all("party_joined" in milestones(states, role) for role in members))


def run_case(args, all_devices, case):
    participants = 5 if case == "capacity" else args.players
    devices = dict(tuple(all_devices.items())[:participants])
    run_id = uuid.uuid4().hex[:8]
    prefix = f"{run_id}-party-{case}"
    directory = args.output / prefix
    directory.mkdir(parents=True)
    processes, logs, states, released = {}, {}, {}, set()
    failure = None
    is_setup_complete = False
    def start_role(role):
        if role in processes:
            raise RuntimeError(f"Instrumentation already started for {role}")
        info = devices[role]
        logs[role] = (directory / f"{role}-instrumentation.txt").open("w")
        command = [str(args.adb), "-s", info["adbSerial"], "shell", "am", "instrument", "-w", "-r",
                   "-e", "class", TEST_CLASS, "-e", "party", "1", "-e", "role", role,
                   "-e", "case", case, "-e", "runId", run_id,
                   "-e", "players", str(4 if case == "capacity" else args.players),
                   "-e", "mode", args.mode, paired.RUNNER]
        processes[role] = subprocess.Popen(command, stdout=logs[role], stderr=subprocess.STDOUT)

    try:
        for info in devices.values():
            paired.prepare_device(args, info)
        for role, info in devices.items():
            if case == "capacity" and role == "overflow":
                continue
            paired.adb(args, info["adbSerial"], "shell", "input", "keyevent", "KEYCODE_WAKEUP")
            paired.adb(args, info["adbSerial"], "shell", "wm", "dismiss-keyguard", check=False)
        is_setup_complete = True
        for role in devices:
            if case != "capacity" or role != "overflow":
                start_role(role)
        deadline, previous = time.monotonic() + args.timeout, None
        while time.monotonic() < deadline:
            states = read_states(args, devices, prefix)
            if should_start_overflow(case, devices, states, processes):
                info = devices["overflow"]
                paired.adb(args, info["adbSerial"], "shell", "input", "keyevent", "KEYCODE_WAKEUP")
                paired.adb(args, info["adbSerial"], "shell", "wm", "dismiss-keyguard", check=False)
                start_role("overflow")
                print("Full admitted group ready; started overflow instrumentation once", flush=True)
            release_barriers(args, devices, prefix, states, released)
            progress = tuple((role, state.get("stage"), state.get("waitingFor"), state.get("round"),
                              state.get("localPhase"), state.get("recognizedCount")) for role, state in states.items())
            if progress != previous:
                print(json.dumps({"case": case, "progress": progress}), flush=True)
                previous = progress
            errors = {role: state.get("error") for role, state in states.items() if state.get("stage") == "failed"}
            if errors:
                raise AssertionError(json.dumps(errors, indent=2))
            if all(process.poll() is not None for process in processes.values()):
                break
            time.sleep(.5)
        else:
            raise TimeoutError(f"{case} exceeded {args.timeout} seconds")
        states = read_states(args, devices, prefix)
        for stream in logs.values():
            stream.flush()
        if set(processes) != set(devices):
            raise AssertionError("Not every required physical role started instrumentation")
        for role, process in processes.items():
            text = (directory / f"{role}-instrumentation.txt").read_text()
            if process.returncode or not re.search(r"OK \(1 test\)", text):
                raise AssertionError(f"{role} instrumentation failed:\n{text[-8000:]}")
            if "done" not in milestones(states, role):
                raise AssertionError(f"{role} did not complete its real-device assertions")
    except (AssertionError, OSError, RuntimeError, TimeoutError, subprocess.SubprocessError) as error:
        failure = str(error)
    finally:
        artifact_errors = paired.collect_attempt_artifacts(args, devices, prefix, directory, processes, logs, states)
        if failure is None and artifact_errors:
            failure = "Artifact collection failed: " + json.dumps(artifact_errors)
    report = {"case": case, "runId": run_id, "mode": args.mode, "admittedPlayers": 4 if case == "capacity" else args.players, "passed": failure is None, "failure": failure,
              "setupCompleted": is_setup_complete, "artifactErrors": artifact_errors,
              "devices": devices, "barriersReleased": sorted(released), "states": states,
              "internetDisabledByRunner": False,
              "scope": "Real physical Nearby games and connection boundaries; optional settings endpoints or fifth admission."}
    (directory / "report.json").write_text(json.dumps(report, indent=2))
    print(f"{case}: {'PASS' if failure is None else 'FAIL'}; report: {directory / 'report.json'}", flush=True)
    return report


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--devices", nargs="+", required=True, help="Distinct ADB serials, host first; optional fifth overflow")
    parser.add_argument("--players", type=int, choices=(2, 3, 4), help="Admitted group size, default up to four supplied devices")
    parser.add_argument("--mode", choices=("easy", "medium", "difficult", "increasing", "random"), default="easy")
    parser.add_argument("--case", choices=("all", "normal-points", "normal-survival", "host-elimination",
                                           "active-loss", "host-loss", "spectator", "capacity", "settings"), default="all")
    parser.add_argument("--adb", type=Path, default=paired.DEFAULT_ADB)
    parser.add_argument("--skip-install", action="store_true")
    parser.add_argument("--app-apk", type=Path, default=paired.ROOT / "build/game-qa/KritzelGuess/outputs/apk/debug/KritzelGuess-debug.apk")
    parser.add_argument("--test-apk", type=Path, default=paired.ROOT / "build/game-qa/KritzelGuess/outputs/apk/androidTest/debug/KritzelGuess-debug-androidTest.apk")
    parser.add_argument("--output", type=Path, default=Path("/tmp/kritzelguess-party-e2e"))
    parser.add_argument("--timeout", type=float, default=600)
    return parser.parse_args()


def main():
    args = parse_args()
    if not 2 <= len(args.devices) <= 5:
        raise SystemExit("Two to five physically distinct devices are required")
    args.players = args.players or min(4, len(args.devices))
    if args.players > len(args.devices):
        raise SystemExit("Not enough physical devices for the admitted player count")
    if args.case == "settings" and args.players != 2:
        raise SystemExit("The settings endpoint case requires exactly two admitted players")
    if args.case == "capacity" and len(args.devices) != 5:
        raise SystemExit("The fifth-player capacity case requires five physical devices")
    if args.case in ("active-loss", "spectator") and args.players < 3:
        raise SystemExit("A surviving host group/spectator case needs at least three admitted players")
    survival_cases = ("normal-survival", "host-elimination", "spectator")
    if args.mode in ("random", "increasing") and args.case in survival_cases:
        raise SystemExit("The production Survival UI supports only fixed difficulty modes")
    if not args.skip_install:
        paired.verify_apk(args, args.app_apk, paired.PACKAGE)
        paired.verify_apk(args, args.test_apk, paired.TEST_PACKAGE)
    devices = {role: paired.device_info(args, serial) for role, serial in zip(ROLES, args.devices)}
    ids = [info["hardwareSerial"] for info in devices.values()]
    if any(not value or value.lower() == "unknown" for value in ids) or len(set(ids)) != len(ids):
        raise SystemExit("Hardware serials must prove distinct physical devices; wireless/TCP aliases do not count")
    print(json.dumps({"physicalDevices": devices}, indent=2), flush=True)
    args.output.mkdir(parents=True, exist_ok=True)
    cases = [args.case]
    if args.case == "all":
        cases = ["normal-points", "host-loss"]
        if args.players == 2:
            cases.append("settings")
        if args.players >= 3:
            cases.append("active-loss")
        if args.mode not in ("random", "increasing"):
            cases.extend(["normal-survival", "host-elimination"])
            if args.players >= 3:
                cases.append("spectator")
        if len(devices) == 5:
            cases.append("capacity")
    reports = []
    for case in cases:
        report = run_case(args, devices, case)
        reports.append(report)
        if not report["passed"]:
            break
    (args.output / "summary.json").write_text(json.dumps(reports, indent=2))
    raise SystemExit(0 if all(report["passed"] for report in reports) else 1)


if __name__ == "__main__":
    main()
