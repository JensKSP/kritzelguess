/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager

/**
 * Android can briefly report both switches on when one is turning off as the other turns on. After a prompt, confirm
 * readiness on a later check before letting Nearby start.
 */
internal class NearbyRadioCheck {
    private var readySince: Long? = null

    fun update(previous: NearbyRadioIssue?, observed: NearbyRadioIssue?, nowMs: Long): NearbyRadioIssue? {
        if (previous == null || observed != null) {
            reset()
            return observed
        }
        val since = readySince ?: nowMs.also { readySince = it }
        return previous.takeIf { nowMs - since < SETTLE_MS }
    }

    fun reset() {
        readySince = null
    }

    private companion object {
        const val SETTLE_MS = 500L
    }
}

internal enum class NearbyRadioIssue {
    BLUETOOTH_OFF,
    WIFI_OFF,
    BOTH_OFF,
    UNAVAILABLE;

    companion object {
        /** Check switches after permission approval. Wi-Fi can be on without a network connection. */
        fun check(context: Context): NearbyRadioIssue? {
            val bluetooth = context.getSystemService(BluetoothManager::class.java)?.adapter
            val wifi =
                if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)) {
                    context.applicationContext.getSystemService(WifiManager::class.java)
                } else {
                    null
                }
            return from(isBluetoothEnabled = bluetooth?.isEnabled, isWifiEnabled = wifi?.isWifiEnabled)
        }

        /** A missing adapter is optional. Only offer settings for radios the device actually has. */
        fun from(isBluetoothEnabled: Boolean?, isWifiEnabled: Boolean?): NearbyRadioIssue? =
            when {
                isBluetoothEnabled == null && isWifiEnabled == null -> UNAVAILABLE
                isBluetoothEnabled == false && isWifiEnabled == false -> BOTH_OFF
                isBluetoothEnabled == false -> BLUETOOTH_OFF
                isWifiEnabled == false -> WIFI_OFF
                else -> null
            }
    }
}
