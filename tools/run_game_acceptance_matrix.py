#!/usr/bin/env python3
"""Track 32 complete game cells plus separate boundaries on four distinct QA devices."""

import argparse
from concurrent.futures import ThreadPoolExecutor
from dataclasses import asdict, dataclass
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import threading
import uuid

import run_local_multiplayer_e2e as paired

ROOT = Path(__file__).resolve().parents[1]
POINTS_MODES = ("easy", "medium", "difficult", "increasing", "random")
SURVIVAL_MODES = POINTS_MODES[:3]
PHASES = {1: "solo", 2: "two", 3: "three", 4: "four"}
UNCOVERED = [
    "Writing detection and intentional cheating inputs",
    "Process kill/relaunch and Android permission revocation during a live game",
    "A complete 120-second wall-clock timeout (solo checks the 25% and 200% settings endpoints)",
    "Large fonts, display scaling, every supported language and accessibility services",
    "Every model target, every drawing/undo/clear ordering and every network failure timing",
    "Solo automatic advance enabled and cancellation across lifecycle transitions",
]


@dataclass(frozen=True)
class Job:
    id: str
    kind: str
    players: int
    format: str
    mode: str
    scenario: str
    lane: str
    serials: tuple


def selected_modes(args):
    if args.smoke:
        return {"easy"}
    requested = {mode.strip() for mode in args.mode_filter.lower().split(",")}
    if requested == {"all"}:
        return set(POINTS_MODES)
    if not requested or not requested <= set(POINTS_MODES):
        raise ValueError("--mode-filter expects comma-separated easy,medium,difficult,increasing,random or all")
    return requested


def make_plan(args):
    host, guest1, guest2, guest3 = args.devices[:4]
    groups = {1: (guest1,), 2: (host, guest1), 3: (host, guest2, guest3),
              4: (host, guest1, guest2, guest3)}
    modes = selected_modes(args)
    selected_phases = set(PHASES.values()) if args.phase == "all" else {args.phase}
    normal, edges = [], []
    lanes = {phase: [] for phase in PHASES.values()}
    for players, lane in PHASES.items():
        for game_format, choices in (("points", POINTS_MODES), ("survival", SURVIVAL_MODES)):
            for mode in choices:
                job = Job(f"P{players}-{game_format}-{mode}", "normal", players, game_format, mode,
                          "solo" if players == 1 else f"normal-{game_format}", lane, groups[players])
                is_selected = lane in selected_phases and mode in modes
                normal.append(record(job, "pending" if is_selected else "not_selected"))
                if is_selected:
                    lanes[lane].append(job)
        if players > 1:
            scenarios = ["host-loss", "host-elimination"]
            if players >= 3:
                scenarios += ["active-loss", "spectator"]
            for scenario in scenarios:
                job = Job(f"E{players}-{scenario}-easy", "edge", players, "boundary", "easy", scenario,
                          lane, groups[players])
                is_selected = lane in selected_phases and not args.skip_edges
                edges.append(record(job, "pending" if is_selected else "not_selected"))
                if is_selected:
                    lanes[lane].append(job)
    capacity = Job("E5-capacity-easy", "edge", 5, "boundary", "easy", "capacity", "four", tuple(args.devices))
    capacity_status = "not_requested"
    if args.include_capacity and "four" in selected_phases:
        capacity_status = "pending" if len(args.devices) == 5 else "unavailable"
        if capacity_status == "pending":
            lanes["four"].append(capacity)
    edges.append(record(capacity, capacity_status))
    return normal, edges, lanes


def record(job, status):
    return {**asdict(job), "status": status, "passed": None, "failure": None, "artifactReport": None}


def validate_child(job, child):
    if job.players == 1:
        expected = f"SOLO-{job.format.upper()}-{job.mode.upper()}"
        if child.get("caseId") != expected:
            raise RuntimeError(f"Child report does not prove {job.id}")
    else:
        expected_players = min(job.players, 4)
        is_match = child.get("case") == job.scenario and child.get("mode") == job.mode
        is_group = child.get("admittedPlayers") == expected_players and len(child.get("states", {})) == job.players
        if not is_match or not is_group:
            raise RuntimeError(f"Child report does not prove {job.id} with {job.players} actual devices")


def utc_now():
    return datetime.now(timezone.utc).isoformat()


def apk_hash(path):
    if not path.is_file():
        return None
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


class MatrixRun:
    def __init__(self, args):
        self.args = args
        normal, edges, self.lanes = make_plan(args)
        self.rows = {row["id"]: row for row in normal + edges}
        self.lock = threading.Lock()
        self.active_serials = set()
        self.run_id = uuid.uuid4().hex[:8]
        self.directory = args.output / self.run_id
        self.directory.mkdir(parents=True, exist_ok=True)
        self.report = {
            "runId": self.run_id, "createdAt": utc_now(), "phase": args.phase,
            "isPlanOnly": args.plan, "modeFilter": sorted(selected_modes(args)),
            "normalCells": normal, "edges": edges, "uncovered": UNCOVERED,
            "deviceOrder": ["H", "G1 (solo)", "G2", "G3", "optional overflow"][:len(args.devices)],
            "devices": args.devices, "installation": "existing QA packages" if args.skip_install else "once per used device",
            "appApkSha256": apk_hash(args.app_apk), "testApkSha256": apk_hash(args.test_apk),
            "capacityNote": "Admission capacity is untested without a fifth physical device and explicit --include-capacity.",
        }
        self.save()

    def save(self):
        with self.lock:
            self.save_locked()

    def save_locked(self):
        normal = self.report["normalCells"]
        requested = [row for row in self.rows.values() if row["status"] not in ("not_selected", "not_requested")]
        self.report["updatedAt"] = utc_now()
        self.report["normalCounts"] = {status: sum(row["status"] == status for row in normal)
                                       for status in ("pending", "running", "passed", "failed", "blocked", "not_selected")}
        self.report["normalCoverageComplete"] = len(normal) == 32 and all(row["status"] == "passed" for row in normal)
        self.report["selectedPassed"] = bool(requested) and all(row["status"] == "passed" for row in requested)
        text = json.dumps(self.report, indent=2)
        for path in (self.args.output / "report.json", self.directory / "report.json"):
            temporary = path.with_suffix(".tmp")
            temporary.write_text(text)
            temporary.replace(path)

    def update(self, job, **fields):
        with self.lock:
            self.rows[job.id].update(fields)
            self.save_locked()

    def prepare_devices(self):
        infos = [paired.device_info(self.args, serial) for serial in self.args.devices]
        identities = [info["hardwareSerial"] for info in infos]
        if any(not value or value.lower() == "unknown" for value in identities) or len(set(identities)) != len(identities):
            raise RuntimeError("Device hardware serials must prove distinct physical devices; ADB aliases do not count")
        if len(infos) > 1 and any(info["isEmulator"] for info in infos):
            raise RuntimeError("The multiplayer matrix records physical devices; use the party runner for emulators")
        self.report["devices"] = infos
        selected = {serial for jobs in self.lanes.values() for job in jobs for serial in job.serials}
        if not self.args.skip_install:
            paired.verify_apk(self.args, self.args.app_apk, paired.PACKAGE)
            paired.verify_apk(self.args, self.args.test_apk, paired.TEST_PACKAGE)
        for serial in self.args.devices:
            if serial not in selected:
                continue
            if not self.args.skip_install:
                paired.adb(self.args, serial, "install", "-r", "-d", str(self.args.app_apk), timeout=120)
                paired.adb(self.args, serial, "install", "-r", "-d", str(self.args.test_apk), timeout=120)
            for package in (paired.PACKAGE, paired.TEST_PACKAGE):
                if not paired.adb(self.args, serial, "shell", "pm", "path", package).strip():
                    raise RuntimeError(f"Missing isolated QA package {package} on {serial}")
        self.save()

    def command(self, job, directory):
        common = ["--adb", str(self.args.adb), "--app-apk", str(self.args.app_apk),
                  "--test-apk", str(self.args.test_apk), "--skip-install", "--output", str(directory / "artifacts"),
                  "--timeout", str(self.args.case_timeout)]
        if job.players == 1:
            return [sys.executable, str(ROOT / "tools/run_solo_acceptance_e2e.py"),
                    "--serial", job.serials[0], "--format", job.format, "--mode", job.mode.upper(), *common]
        return [sys.executable, str(ROOT / "tools/run_local_multiplayer_party_e2e.py"),
                "--devices", *job.serials, "--players", str(min(job.players, 4)),
                "--case", job.scenario, "--mode", job.mode, *common]

    def run_job(self, job):
        directory = self.directory / job.id
        directory.mkdir(parents=True, exist_ok=True)
        with self.lock:
            if self.active_serials.intersection(job.serials):
                raise RuntimeError(f"Device overlap prevented for {job.id}")
            self.active_serials.update(job.serials)
        stdout = directory / "stdout.txt"
        self.update(job, status="running", startedAt=utc_now(), stdout=str(stdout))
        print(f"START {job.id}; {stdout}", flush=True)
        try:
            with stdout.open("w") as log:
                process = subprocess.run(self.command(job, directory), stdout=log, stderr=subprocess.STDOUT,
                                         timeout=self.args.case_timeout + 300, check=False)
            summary_path = directory / "artifacts/summary.json"
            children = json.loads(summary_path.read_text())
            if process.returncode or len(children) != 1 or not children[0].get("passed"):
                raise RuntimeError(f"Case failed; read {stdout} and {summary_path}")
            child = children[0]
            validate_child(job, child)
            self.update(job, status="passed", passed=True, finishedAt=utc_now(),
                        artifactReport=str(summary_path), childRunId=child.get("runId"))
            print(f"PASS {job.id}", flush=True)
            return True
        except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
            self.update(job, status="failed", passed=False, failure=str(error), finishedAt=utc_now())
            # A local ADB timeout must not leave remote QA instrumentation occupying a later lane.
            for serial in job.serials:
                try:
                    paired.adb(self.args, serial, "shell", "am", "force-stop", paired.PACKAGE, check=False)
                except (OSError, subprocess.SubprocessError):
                    pass
            print(f"FAIL {job.id}: {error}", flush=True)
            return False
        finally:
            with self.lock:
                self.active_serials.difference_update(job.serials)

    def run_lane(self, lane):
        jobs = self.lanes[lane]
        for index, job in enumerate(jobs):
            if not self.run_job(job):
                for pending in jobs[index + 1:]:
                    self.update(pending, status="blocked", failure=f"Lane stopped after {job.id}")
                return False
        return True

    def execute(self):
        if self.args.plan:
            print(json.dumps({lane: [job.id for job in jobs] for lane, jobs in self.lanes.items()}, indent=2))
            return True
        self.prepare_devices()
        if self.args.phase == "all":
            # G1 is reserved for solo while H/G2/G3 exercise the three-player group.
            with ThreadPoolExecutor(max_workers=2) as pool:
                futures = [pool.submit(self.run_lane, lane) for lane in ("solo", "three")]
                results = [future.result() for future in futures]
            results += [self.run_lane("four"), self.run_lane("two")]
        else:
            results = [self.run_lane(self.args.phase)]
        self.save()
        return all(results) and self.report["selectedPassed"]


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--devices", nargs="+", required=True, help="H G1 G2 G3, optionally a fifth overflow device")
    parser.add_argument("--phase", choices=("all", "solo", "two", "three", "four"), default="all")
    parser.add_argument("--mode-filter", default="all", help="Comma-separated modes, or all")
    parser.add_argument("--smoke", action="store_true", help="Easy normal games plus selected phase's Easy boundaries")
    parser.add_argument("--skip-edges", action="store_true", help="Run only normal full-game cells")
    parser.add_argument("--include-capacity", action="store_true", help="Request actual fifth-player admission evidence")
    parser.add_argument("--skip-install", action="store_true", help="Use already installed QA APKs")
    parser.add_argument("--plan", action="store_true", help="Write the exact plan/report without any ADB calls")
    parser.add_argument("--adb", type=Path, default=paired.DEFAULT_ADB)
    parser.add_argument("--app-apk", type=Path,
                        default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/debug/KritzelGuess-debug.apk")
    parser.add_argument("--test-apk", type=Path,
                        default=ROOT / "build/game-qa/KritzelGuess/outputs/apk/androidTest/debug/KritzelGuess-debug-androidTest.apk")
    parser.add_argument("--case-timeout", type=float, default=600)
    parser.add_argument("--output", type=Path, default=Path("/tmp/kritzelguess-acceptance-matrix"))
    args = parser.parse_args()
    if len(args.devices) not in (4, 5) or len(set(args.devices)) != len(args.devices):
        parser.error("Supply four distinct device endpoints, plus an optional distinct fifth")
    if args.case_timeout <= 0:
        parser.error("--case-timeout must be positive")
    try:
        selected_modes(args)
    except ValueError as error:
        parser.error(str(error))
    return args


def main():
    run = MatrixRun(parse_args())
    try:
        is_passed = run.execute()
    except (OSError, ValueError, RuntimeError, subprocess.SubprocessError) as error:
        run.report["fatalError"] = str(error)
        run.save()
        raise SystemExit(str(error)) from error
    print(f"Matrix report: {run.args.output / 'report.json'}", flush=True)
    raise SystemExit(0 if is_passed else 1)


if __name__ == "__main__":
    main()
