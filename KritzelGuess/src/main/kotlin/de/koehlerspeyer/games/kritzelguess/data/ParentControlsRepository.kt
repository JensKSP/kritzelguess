/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class ParentPermissions(
    val hasParentPin: Boolean,
    val isNearbyEnabled: Boolean,
    val isSharingEnabled: Boolean,
)

/** Feature permission belongs to the grown-up; legacy manual age answers never grant it. */
// Await durable background writes and check failures; KTX edit discards the commit result.
@SuppressLint("ApplySharedPref", "UseKtx")
internal class ParentControlsRepository(
    context: Context,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val storageDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, 0)

    fun read(): ParentPermissions {
        val hasPin = preferences.contains(KEY_PIN)
        return ParentPermissions(
            hasParentPin = hasPin,
            isNearbyEnabled = hasPin && preferences.getBoolean(KEY_NEARBY, false),
            isSharingEnabled = hasPin && preferences.getBoolean(KEY_SHARING, false),
        )
    }

    suspend fun createPin(birthdate: LocalDate, pin: String): Boolean =
        withContext(workerDispatcher) {
            authenticationLock.withLock {
                if (read().hasParentPin || !isAdultBirthdate(birthdate) || !isValidParentPin(pin)) {
                    false
                } else {
                    preferences
                        .edit()
                        .putString(KEY_PIN, ParentPin.create(pin))
                        .putBoolean(KEY_NEARBY, false)
                        .putBoolean(KEY_SHARING, false)
                        .commit()
                }
            }
        }

    suspend fun unlock(pin: String): Boolean =
        withContext(workerDispatcher) {
            authenticationLock.withLock {
                val now = nowMillis()
                val record = preferences.getString(KEY_PIN, null)
                if (record == null || preferences.getLong(KEY_LOCKED_UNTIL, 0) > now) {
                    false
                } else if (ParentPin.matches(pin = pin, record = record)) {
                    preferences.edit().remove(KEY_FAILURES).remove(KEY_LOCKED_UNTIL).commit()
                } else {
                    val failures = preferences.getInt(KEY_FAILURES, 0) + 1
                    preferences
                        .edit()
                        .putInt(KEY_FAILURES, failures)
                        .putLong(KEY_LOCKED_UNTIL, if (failures >= MAX_ATTEMPTS) now + LOCK_MS else 0)
                        .commit()
                    false
                }
            }
        }

    suspend fun save(pin: String, isNearbyEnabled: Boolean, isSharingEnabled: Boolean): Boolean {
        return if (unlock(pin)) {
            withContext(storageDispatcher) {
                preferences
                    .edit()
                    .putBoolean(KEY_NEARBY, isNearbyEnabled)
                    .putBoolean(KEY_SHARING, isSharingEnabled)
                    .commit()
            }
        } else {
            false
        }
    }

    fun observe(onChange: () -> Unit): AutoCloseable {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return AutoCloseable { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    companion object {
        private val authenticationLock = Mutex()
        const val PREFERENCES = "parent_controls"
        private const val KEY_PIN = "pin_v1"
        private const val KEY_NEARBY = "nearby_allowed"
        private const val KEY_SHARING = "sharing_allowed"
        private const val KEY_FAILURES = "failed_attempts"
        private const val KEY_LOCKED_UNTIL = "locked_until_ms"
        private const val MAX_ATTEMPTS = 5
        private const val LOCK_MS = 30_000L
    }
}
