/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

internal object NearbyPermissions {
    fun required(): Array<String> = buildList {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        if (Build.VERSION.SDK_INT >= NearbyLimits.LOCAL_NETWORK_API) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
        .toTypedArray()

    fun granted(context: Context): Boolean =
        required().all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }

    @SuppressLint("MissingPermission")
    fun suggestedDeviceName(context: Context): String {
        val isBluetoothReadable =
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        val bluetoothName =
            try {
                if (isBluetoothReadable) context.getSystemService(BluetoothManager::class.java)?.adapter?.name else null
            } catch (_: SecurityException) {
                null
            }
        val systemName =
            try {
                Settings.Global.getString(context.contentResolver, "device_name")
            } catch (_: SecurityException) {
                null
            }
        return LobbyWire.safeName(
            value = bluetoothName ?: systemName ?: Build.MODEL,
            maxBytes = NearbyLimits.NAME_BYTES,
            maxCharacters = NearbyLimits.LOBBY_CHARACTERS,
        )
    }
}
