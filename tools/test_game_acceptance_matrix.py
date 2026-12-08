#!/usr/bin/env python3
"""Pure orchestration regressions: no ADB, devices, emulators, or model substitutions."""

from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import run_game_acceptance_matrix as matrix


def arguments(**overrides):
    values = dict(devices=["H", "G1", "G2", "G3"], phase="all", mode_filter="all", smoke=False,
                  skip_edges=False, include_capacity=False, skip_install=True, plan=True,
                  app_apk=Path("/does-not-exist/app.apk"), test_apk=Path("/does-not-exist/test.apk"))
    values.update(overrides)
    return SimpleNamespace(**values)


class MatrixPlanTest(unittest.TestCase):
    def test_exactly_32_normal_cells(self):
        normal, edges, lanes = matrix.make_plan(arguments())
        self.assertEqual(32, len(normal))
        self.assertEqual(32, len({row["id"] for row in normal}))
        for players in range(1, 5):
            selected = [row for row in normal if row["players"] == players]
            self.assertEqual(5, sum(row["format"] == "points" for row in selected))
            self.assertEqual(3, sum(row["format"] == "survival" for row in selected))
        self.assertEqual(11, len(edges))
        self.assertEqual(4, len(lanes))

    def test_parallel_first_lanes_are_disjoint(self):
        _, _, lanes = matrix.make_plan(arguments())
        solo = {serial for job in lanes["solo"] for serial in job.serials}
        three = {serial for job in lanes["three"] for serial in job.serials}
        self.assertEqual({"G1"}, solo)
        self.assertEqual({"H", "G2", "G3"}, three)
        self.assertFalse(solo & three)

    def test_smoke_is_eight_normals_not_full_coverage(self):
        normal, edges, lanes = matrix.make_plan(arguments(smoke=True, skip_edges=True))
        self.assertEqual(8, sum(row["status"] == "pending" for row in normal))
        self.assertEqual(24, sum(row["status"] == "not_selected" for row in normal))
        self.assertEqual(8, sum(map(len, lanes.values())))
        self.assertTrue(all(row["status"] != "pending" for row in edges))

    def test_capacity_never_passes_without_fifth_device(self):
        _, edges, lanes = matrix.make_plan(arguments(include_capacity=True))
        capacity = next(row for row in edges if row["scenario"] == "capacity")
        self.assertEqual("unavailable", capacity["status"])
        self.assertIsNone(capacity["passed"])
        self.assertFalse(any(job.scenario == "capacity" for job in lanes["four"]))

    def test_survival_random_is_not_fabricated(self):
        normal, _, lanes = matrix.make_plan(arguments(phase="three", mode_filter="random", skip_edges=True))
        jobs = lanes["three"]
        self.assertEqual(["P3-points-random"], [job.id for job in jobs])
        self.assertEqual(32, len(normal))

    def test_child_cannot_prove_different_group(self):
        _, _, lanes = matrix.make_plan(arguments())
        job = lanes["three"][0]
        wrong = dict(case="normal-points", mode="easy", admittedPlayers=3, states={"host": {}, "guest": {}})
        with self.assertRaises(RuntimeError):
            matrix.validate_child(job, wrong)

    def test_failure_blocks_only_its_lane(self):
        with TemporaryDirectory() as output:
            run = matrix.MatrixRun(arguments(output=Path(output)))
            def fail(job):
                run.update(job, status="failed", passed=False)
                return False
            with patch.object(run, "run_job", side_effect=fail) as execute:
                self.assertFalse(run.run_lane("solo"))
            self.assertEqual(1, execute.call_count)
            self.assertEqual(7, sum(row["status"] == "blocked" for row in run.report["normalCells"]))
            self.assertTrue(all(run.rows[job.id]["status"] == "pending" for job in run.lanes["three"]))
            self.assertFalse(run.report["normalCoverageComplete"])
            self.assertFalse(run.report["selectedPassed"])


if __name__ == "__main__":
    unittest.main()
