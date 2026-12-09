/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.system.Os
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

/** Checks the installed, merged package so SDK updates cannot silently change the privacy contract. */
@RunWith(AndroidJUnit4::class)
class PrivacyContractTest {
    @Test
    fun disablesInferenceTelemetry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("1", Os.getenv("ORT_DISABLE_TELEMETRY"))
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS)
        assertFalse(info.providers.orEmpty().any { it.name == "ai.onnxruntime.TelemetryInitializer" })
    }

    @Test
    fun allowsOnlyLocalPlayPermissions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val localMultiplayerPermissions =
            setOf(
                "android.permission.INTERNET",
                "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.ACCESS_WIFI_STATE",
                "android.permission.CHANGE_WIFI_STATE",
                "android.permission.ACCESS_COARSE_LOCATION",
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.BLUETOOTH_SCAN",
                "android.permission.BLUETOOTH_ADVERTISE",
                "android.permission.BLUETOOTH_CONNECT",
                "android.permission.NEARBY_WIFI_DEVICES",
                "android.permission.ACCESS_LOCAL_NETWORK",
                "android.permission.FOREGROUND_SERVICE",
                "android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE",
                "android.permission.POST_NOTIFICATIONS",
                "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
            )
        // Nearby needs networking permissions for local links; reject unrelated additions from merged SDK manifests.
        assertEquals(emptySet<String>(), info.requestedPermissions.orEmpty().toSet() - localMultiplayerPermissions)
        assertFalse(context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }

    @Test
    fun excludesBackupsAndTransfers() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rules = mutableMapOf<String, MutableSet<String>>()
        var section = ""
        context.resources.getXml(R.xml.data_extraction_rules).use { xml ->
            while (xml.eventType != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG) {
                    when (xml.name) {
                        "cloud-backup",
                        "device-transfer" -> {
                            section = xml.name
                            rules[section] = mutableSetOf()
                        }
                        "exclude" -> {
                            assertEquals(".", xml.getAttributeValue(null, "path"))
                            rules.getValue(section).add(xml.getAttributeValue(null, "domain"))
                        }
                    }
                }
                xml.next()
            }
        }
        val domains =
            setOf(
                "root",
                "file",
                "database",
                "sharedpref",
                "external",
                "device_root",
                "device_file",
                "device_database",
                "device_sharedpref",
            )
        assertEquals(mapOf("cloud-backup" to domains, "device-transfer" to domains), rules)
    }
}
