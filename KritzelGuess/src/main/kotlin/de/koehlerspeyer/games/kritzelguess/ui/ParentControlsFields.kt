/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PARENT_PIN_LENGTH

@Composable
internal fun ParentBirthdateFields(form: ParentControlForm) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ParentNumberField(
            value = form.year,
            onValue = { form.year = it },
            spec = ParentNumberSpec(label = R.string.parent_year, tag = "parent_year", length = 4),
            modifier = Modifier.weight(1f),
        )
        ParentNumberField(
            value = form.month,
            onValue = { form.month = it },
            spec = ParentNumberSpec(label = R.string.parent_month, tag = "parent_month", length = 2),
            modifier = Modifier.weight(1f),
        )
        ParentNumberField(
            value = form.day,
            onValue = { form.day = it },
            spec = ParentNumberSpec(label = R.string.parent_day, tag = "parent_day", length = 2),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ParentNumberField(value: String, onValue: (String) -> Unit, spec: ParentNumberSpec, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= spec.length && it.all { digit -> digit in '0'..'9' }) onValue(it) },
        label = { Text(stringResource(spec.label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier.testTag(spec.tag),
    )
}

@Composable
internal fun ParentPinFields(form: ParentControlForm, hasParentPin: Boolean) {
    ParentPinField(form = form, isConfirmation = false)
    if (!hasParentPin) {
        ParentPinField(form = form, isConfirmation = true)
    }
}

@Composable
private fun ParentPinField(form: ParentControlForm, isConfirmation: Boolean) {
    OutlinedSecureTextField(
        state = if (isConfirmation) form.confirmationState else form.pinState,
        inputTransformation =
            InputTransformation {
                if (length > PARENT_PIN_LENGTH || asCharSequence().any { it !in '0'..'9' }) revertAllChanges()
            },
        label = { Text(stringResource(if (isConfirmation) R.string.parent_pin_confirm else R.string.parent_pin)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth().testTag(if (isConfirmation) "parent_pin_confirm" else "parent_pin"),
    )
}
