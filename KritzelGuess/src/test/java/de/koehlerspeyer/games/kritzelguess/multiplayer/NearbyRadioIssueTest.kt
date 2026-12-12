/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearbyRadioIssueTest {
    @Test
    fun reportsDisabledSwitches() {
        assertNull(NearbyRadioIssue.from(isBluetoothEnabled = true, isWifiEnabled = true))
        assertEquals(
            NearbyRadioIssue.BLUETOOTH_OFF,
            NearbyRadioIssue.from(isBluetoothEnabled = false, isWifiEnabled = true),
        )
        assertEquals(NearbyRadioIssue.WIFI_OFF, NearbyRadioIssue.from(isBluetoothEnabled = true, isWifiEnabled = false))
        assertEquals(
            NearbyRadioIssue.BOTH_OFF,
            NearbyRadioIssue.from(isBluetoothEnabled = false, isWifiEnabled = false),
        )
    }

    @Test
    fun waitForSwitchesToSettle() {
        val check = NearbyRadioCheck()
        val wifi = NearbyRadioIssue.WIFI_OFF
        val bluetooth = NearbyRadioIssue.BLUETOOTH_OFF
        assertNull(check.update(previous = null, observed = null, nowMs = 0))
        assertEquals(wifi, check.update(previous = null, observed = wifi, nowMs = 10))
        assertEquals(wifi, check.update(previous = wifi, observed = null, nowMs = 100))
        assertEquals(wifi, check.update(previous = wifi, observed = null, nowMs = 200))
        assertEquals(bluetooth, check.update(previous = wifi, observed = bluetooth, nowMs = 300))
        assertEquals(bluetooth, check.update(previous = bluetooth, observed = null, nowMs = 1_000))
        check.reset()
        assertEquals(bluetooth, check.update(previous = bluetooth, observed = null, nowMs = 2_000))
        assertNull(check.update(previous = bluetooth, observed = null, nowMs = 3_000))
    }

    @Test
    fun missingHardwareHasNoSwitch() {
        assertNull(NearbyRadioIssue.from(isBluetoothEnabled = null, isWifiEnabled = true))
        assertNull(NearbyRadioIssue.from(isBluetoothEnabled = true, isWifiEnabled = null))
        assertEquals(NearbyRadioIssue.WIFI_OFF, NearbyRadioIssue.from(isBluetoothEnabled = null, isWifiEnabled = false))
        assertEquals(
            NearbyRadioIssue.BLUETOOTH_OFF,
            NearbyRadioIssue.from(isBluetoothEnabled = false, isWifiEnabled = null),
        )
        assertEquals(
            NearbyRadioIssue.UNAVAILABLE,
            NearbyRadioIssue.from(isBluetoothEnabled = null, isWifiEnabled = null),
        )
    }
}
