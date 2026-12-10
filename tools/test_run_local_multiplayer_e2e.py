# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Device selection regressions for the paired runner: no ADB or devices needed."""

import unittest

import run_local_multiplayer_e2e as paired


def service(hardware, suffix):
    return f"adb-{hardware}-{suffix}._adb-tls-connect._tcp"


class WirelessHardwareIdTest(unittest.TestCase):
    def test_reads_hardware_id_from_service_names(self):
        self.assertEqual("ABC123", paired.wireless_hardware_id(service("ABC123", "x1Y2z3")))
        self.assertEqual("AB-12", paired.wireless_hardware_id(service("AB-12", "x1Y2z3")))

    def test_ignores_other_serials(self):
        self.assertIsNone(paired.wireless_hardware_id("emulator-5554"))
        self.assertIsNone(paired.wireless_hardware_id("10.0.0.2:5555"))
        self.assertIsNone(paired.wireless_hardware_id("ABC123"))


class SelectSerialTest(unittest.TestCase):
    def test_prefers_the_exact_requested_serial(self):
        self.assertEqual("ABC", paired.select_serial("host", "ABC", ["XABC", "ABC"]))

    def test_follows_a_changed_suffix_by_exact_hardware_id(self):
        serials = [service("XABC", "new111"), service("ABC", "new222")]
        selected = paired.select_serial("guest", service("ABC", "old000"), serials)
        self.assertEqual(service("ABC", "new222"), selected)

    def test_rejects_a_hardware_id_that_only_matches_as_a_substring(self):
        with self.assertRaisesRegex(RuntimeError, "not connected"):
            paired.select_serial("guest", service("ABC", "old000"), [service("XABC", "new111")])

    def test_rejects_several_services_with_the_same_hardware_id(self):
        serials = [service("ABC", "one111"), service("ABC", "two222")]
        with self.assertRaisesRegex(RuntimeError, "several services"):
            paired.select_serial("host", service("ABC", "old000"), serials)

    def test_reports_a_missing_device(self):
        with self.assertRaisesRegex(RuntimeError, "not connected"):
            paired.select_serial("host", "ABC", ["DEF"])


if __name__ == "__main__":
    unittest.main()
