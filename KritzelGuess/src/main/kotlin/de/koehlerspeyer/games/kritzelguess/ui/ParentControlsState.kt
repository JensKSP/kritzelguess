/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.data.ParentPermissions
import java.time.DateTimeException
import java.time.LocalDate

@Composable
internal fun rememberParentRepository(): ParentControlsRepository {
    val context = LocalContext.current.applicationContext
    return remember(context) { ParentControlsRepository(context) }
}

@Composable
internal fun rememberParentPermissions(repository: ParentControlsRepository): State<ParentPermissions> {
    val state = remember(repository) { mutableStateOf(repository.read()) }
    DisposableEffect(repository) {
        val observation = repository.observe { state.value = repository.read() }
        state.value = repository.read()
        onDispose { observation.close() }
    }
    return state
}

private const val BIRTH_YEAR_DIGITS = 4

/** Deliberately not saveable: birth date, PIN and unlocked controls do not survive recreation. */
internal class ParentControlForm {
    var year by mutableStateOf("")
    var month by mutableStateOf("")
    var day by mutableStateOf("")
    val pinState = TextFieldState()
    val confirmationState = TextFieldState()
    var pin: String
        get() = pinState.text.toString()
        set(value) {
            pinState.edit { replace(start = 0, end = length, text = value) }
        }

    var confirmation: String
        get() = confirmationState.text.toString()
        set(value) {
            confirmationState.edit { replace(start = 0, end = length, text = value) }
        }

    var isAuthenticated by mutableStateOf(false)
    var isBusy by mutableStateOf(false)
    var isNearbyEnabled by mutableStateOf(false)
    var isSharingEnabled by mutableStateOf(false)
    var error by mutableStateOf<Int?>(null)

    fun birthdate(): LocalDate? {
        val y = year.toIntOrNull()
        val m = month.toIntOrNull()
        val d = day.toIntOrNull()
        return if (listOf(y, m, d).any { it == null } || year.length != BIRTH_YEAR_DIGITS) {
            null
        } else {
            try {
                LocalDate.of(checkNotNull(y), checkNotNull(m), checkNotNull(d))
            } catch (_: DateTimeException) {
                null
            }
        }
    }
}

internal data class ParentNumberSpec(val label: Int, val tag: String, val length: Int)
