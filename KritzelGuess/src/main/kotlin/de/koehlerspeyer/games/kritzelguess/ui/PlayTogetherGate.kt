/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccess
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository
import de.koehlerspeyer.games.kritzelguess.data.isPlayTogetherAge
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Features behind the age check. Play together also asks every player to accept its rules once. */
internal enum class GatedFeature {
    PLAY_TOGETHER,
    SHARING,
}

private enum class GateStep {
    BIRTH_DATE,
    RULES,
    UNAVAILABLE,
}

/**
 * [request] opens the feature, asking first for whatever this device has not answered yet. [isPending] is true while
 * one of the gate's dialogs is open.
 */
@Stable internal data class FeatureGate(val isOffered: Boolean, val isPending: Boolean, val request: () -> Unit)

/**
 * Keeps Google Nearby, Bluetooth and outgoing drawings away from children. The first request asks for a date of birth
 * in a neutral way: nothing is preset and no screen names the age that unlocks the feature. Only the outcome is stored,
 * so a younger player cannot retry with another date.
 */
@Composable
internal fun rememberFeatureGate(feature: GatedFeature, onAllowed: () -> Unit): FeatureGate {
    val context = LocalContext.current
    val repository = remember(context) { PlayTogetherAccessRepository(context) }
    var access by remember(repository) { mutableStateOf(repository.load()) }
    var step by rememberSaveable(feature) { mutableStateOf<GateStep?>(null) }
    val open by rememberUpdatedState(onAllowed)
    val proceed = {
        step = if (feature == GatedFeature.PLAY_TOGETHER && !repository.isRulesAccepted()) GateStep.RULES else null
        if (step == null) open()
    }
    when (step) {
        GateStep.BIRTH_DATE ->
            BirthDateDialog(onDismiss = { step = null }) { birth ->
                val isAllowed = isPlayTogetherAge(birth, LocalDate.now())
                repository.saveAgeCheck(isAllowed)
                access = repository.load()
                if (isAllowed) proceed() else step = GateStep.UNAVAILABLE
            }
        GateStep.RULES ->
            PlayTogetherRulesDialog(onDismiss = { step = null }) {
                repository.acceptRules()
                proceed()
            }
        GateStep.UNAVAILABLE -> UnavailableDialog { step = null }
        null -> Unit
    }
    return FeatureGate(isOffered = access != PlayTogetherAccess.UNAVAILABLE, isPending = step != null) {
        access = repository.load()
        when (access) {
            PlayTogetherAccess.UNCHECKED -> step = GateStep.BIRTH_DATE
            PlayTogetherAccess.UNAVAILABLE -> step = GateStep.UNAVAILABLE
            PlayTogetherAccess.ALLOWED -> proceed()
        }
    }
}

@Composable
private fun BirthDateDialog(onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val today = remember { LocalDate.now() }
    // Date pickers report UTC midnight, so compare in UTC and convert back without a time zone shift.
    val latest = remember(today) { today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = null,
            yearRange = today.year - OLDEST_BIRTH_YEAR_SPAN..today.year,
            initialDisplayMode = DisplayMode.Input,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= latest

                    override fun isSelectableYear(year: Int) = year <= today.year
                },
        )
    val selected = state.selectedDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("age_check"),
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let { onConfirm(Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()) }
                },
                enabled = selected != null,
                modifier = Modifier.testTag("age_check_confirm"),
            ) {
                Text(stringResource(R.string.age_check_continue))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.mp_cancel)) } },
    ) {
        DatePicker(
            state = state,
            title = {
                Column(
                    Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(stringResource(R.string.age_check_title), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.age_check_body), style = MaterialTheme.typography.bodySmall)
                }
            },
        )
    }
}

@Composable
private fun PlayTogetherRulesDialog(onDismiss: () -> Unit, onAccept: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("play_together_rules"),
        title = { Text(stringResource(R.string.play_together_rules_title)) },
        text = {
            Text(stringResource(R.string.play_together_rules_body), Modifier.verticalScroll(rememberScrollState()))
        },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag("play_together_rules_accept")) {
                Text(stringResource(R.string.play_together_rules_accept))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.mp_cancel)) } },
    )
}

@Composable
private fun UnavailableDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("feature_unavailable"),
        title = { Text(stringResource(R.string.feature_unavailable_title)) },
        text = { Text(stringResource(R.string.feature_unavailable_body)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

// Wide enough for any living player; the picker rejects years outside this range.
private const val OLDEST_BIRTH_YEAR_SPAN = 120
