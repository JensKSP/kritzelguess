# Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Device selection and preparation regressions for the paired runner: no ADB or devices needed."""

import argparse
import unittest
from unittest.mock import patch

import run_local_multiplayer_e2e as paired
import run_local_multiplayer_party_e2e as party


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


class FakeAdb:
    """Answers the commands of the runner like a device with the given properties."""

    def __init__(self, properties, wifi_states=("Wifi is connected to \"AndroidWifi\"",)):
        self.properties = properties
        self.wifi_states = list(wifi_states)
        self.commands = []

    def __call__(self, _args, _serial, *command, **_options):
        self.commands.append(" ".join(command))
        if command[1] == "getprop":
            return self.properties.get(command[2], "") + "\n"
        if command[1:] == ("cmd", "wifi", "status"):
            return self.wifi_states.pop(0) if len(self.wifi_states) > 1 else self.wifi_states[0]
        return ""


def emulator(name):
    return {"ro.serialno": "EMULATOR37X", "ro.boot.qemu": "1", "ro.boot.qemu.avd_name": name, "ro.build.version.sdk": "36"}


class DeviceIdentityTest(unittest.TestCase):
    def info(self, serial, properties):
        with patch.object(paired, "adb", FakeAdb(properties)):
            return paired.device_info(argparse.Namespace(), serial)

    def test_tells_emulators_apart_by_their_avd(self):
        first, second = self.info("emulator-5602", emulator("party1")), self.info("emulator-5604", emulator("party2"))
        self.assertTrue(first["isEmulator"])
        self.assertNotEqual(first["hardwareSerial"], second["hardwareSerial"])

    def test_recognizes_one_emulator_behind_two_addresses(self):
        first, second = self.info("emulator-5602", emulator("party1")), self.info("127.0.0.1:5603", emulator("party1"))
        self.assertEqual(first["hardwareSerial"], second["hardwareSerial"])

    def test_keeps_the_hardware_serial_of_a_physical_device(self):
        info = self.info("ABC", {"ro.serialno": "ABC123", "ro.build.version.sdk": "36"})
        self.assertEqual(("ABC123", False), (info["hardwareSerial"], info["isEmulator"]))


class PrepareDevicesTest(unittest.TestCase):
    def prepare(self, adb, is_emulator):
        devices = {"host": {"adbSerial": "serial", "isEmulator": is_emulator}}
        with patch.object(paired, "adb", adb), patch.object(paired, "prepare_device"), patch.object(paired.time, "sleep"):
            paired.prepare_devices(argparse.Namespace(), devices)
        return adb.commands

    def test_leaves_the_radios_of_physical_devices_alone(self):
        self.assertEqual([], self.prepare(FakeAdb({}), is_emulator=False))

    def test_restarts_the_emulator_wifi_and_waits_for_it(self):
        adb = FakeAdb({}, wifi_states=("Wifi is not connected", "Wifi is connected to \"AndroidWifi\""))
        commands = self.prepare(adb, is_emulator=True)
        self.assertLess(commands.index("shell svc wifi disable"), commands.index("shell svc wifi enable"))
        self.assertEqual(2, commands.count("shell cmd wifi status"))

    def test_reports_wifi_that_stays_off(self):
        adb = FakeAdb({}, wifi_states=("Wifi is not connected",))
        with patch.object(paired, "WIFI_SECONDS", 0), self.assertRaisesRegex(RuntimeError, "did not connect"):
            self.prepare(adb, is_emulator=True)


class WifiDirectTest(unittest.TestCase):
    """The restriction is a lasting setting of the device, so every way out has to put it back."""

    def setUp(self):
        self.restrictions = {"free": "false", "forbidden": "true", "phone": "false"}
        self.broken = set()
        self.devices = {
            "host": {"adbSerial": "free", "isEmulator": True, "apiLevel": 36},
            "guest1": {"adbSerial": "forbidden", "isEmulator": True, "apiLevel": 35},
            "guest2": {"adbSerial": "phone", "isEmulator": False, "apiLevel": 26},
        }
        self.enterContext(patch.object(paired, "adb", self.adb))

    def adb(self, _args, serial, *command):
        if "get-user-restriction" in command:
            return self.restrictions[serial] + "\n"
        if serial in self.broken:
            raise RuntimeError("device is gone")
        self.restrictions[serial] = "true" if command[-1] == "1" else "false"
        return ""

    def test_forbids_it_on_emulators_only_while_running(self):
        before = dict(self.restrictions)
        with paired.wifi_direct_forbidden(argparse.Namespace(), self.devices):
            self.assertEqual({"free": "true", "forbidden": "true", "phone": "false"}, self.restrictions)
        self.assertEqual(before, self.restrictions)

    def test_puts_it_back_after_a_failure(self):
        before = dict(self.restrictions)
        with self.assertRaises(KeyboardInterrupt), paired.wifi_direct_forbidden(argparse.Namespace(), self.devices):
            raise KeyboardInterrupt
        self.assertEqual(before, self.restrictions)

    def test_changes_nothing_when_one_emulator_is_too_old(self):
        before = dict(self.restrictions)
        self.devices["guest1"]["apiLevel"] = 34
        with self.assertRaisesRegex(RuntimeError, "API 35 or newer.*: forbidden$"):
            with paired.wifi_direct_forbidden(argparse.Namespace(), self.devices):
                self.fail("must not start")
        self.assertEqual(before, self.restrictions)

    def test_names_a_device_that_kept_it(self):
        self.restrictions["forbidden"] = "false"
        with self.assertRaisesRegex(RuntimeError, "still forbidden on free$"):
            with paired.wifi_direct_forbidden(argparse.Namespace(), self.devices):
                self.broken.add("free")
        self.assertEqual("false", self.restrictions["forbidden"])


class ParticipantsTest(unittest.TestCase):
    def roles(self, players, *cases):
        return list(party.participants(argparse.Namespace(players=players), dict.fromkeys(party.ROLES), cases))

    def test_leaves_unused_devices_out(self):
        self.assertEqual(["host", "guest1"], self.roles(2, "normal-points", "host-loss"))

    def test_includes_the_fifth_device_for_capacity_only(self):
        self.assertEqual(4, len(self.roles(4, "normal-points")))
        self.assertEqual("overflow", self.roles(4, "normal-points", "capacity")[-1])


if __name__ == "__main__":
    unittest.main()
