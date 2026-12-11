/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.data.isValidParentPin
import kotlinx.coroutines.launch

@Composable
internal fun ParentControlsDialog(onClose: () -> Unit) {
    val repository = rememberParentRepository()
    val permissions by rememberParentPermissions(repository)
    val form = remember { ParentControlForm() }
    val scope = rememberCoroutineScope()
    val submit = {
        if (!form.isBusy) {
            form.isBusy = true
            scope.launch {
                submitParentControls(repository = repository, form = form, onClose = onClose)
                form.isBusy = false
            }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        modifier = Modifier.testTag("parent_controls"),
        title = { Text(stringResource(R.string.parent_controls_title)) },
        text = { ParentControlsContent(form = form, hasParentPin = permissions.hasParentPin) },
        confirmButton = {
            TextButton(
                onClick = submit,
                enabled = canSubmitParent(form, permissions.hasParentPin),
                modifier = Modifier.testTag("parent_confirm"),
            ) {
                Text(stringResource(if (form.isAuthenticated) R.string.parent_save else R.string.parent_continue))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.mp_cancel)) } },
    )
}

@Composable
private fun ParentControlsContent(form: ParentControlForm, hasParentPin: Boolean) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (form.isAuthenticated) {
            ParentPermissionChoices(form)
        } else {
            Text(
                stringResource(
                    if (hasParentPin) R.string.parent_enter_pin else R.string.parent_setup_body,
                ),
            )
            if (!hasParentPin) ParentBirthdateFields(form)
            ParentPinFields(form = form, hasParentPin = hasParentPin)
        }
        form.error?.let { errorResource ->
            Text(
                stringResource(errorResource),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("parent_error"),
            )
        }
    }
}

private fun canSubmitParent(form: ParentControlForm, hasParentPin: Boolean): Boolean =
    !form.isBusy &&
        (form.isAuthenticated ||
            isValidParentPin(form.pin) && (hasParentPin || form.pin == form.confirmation && form.birthdate() != null))

private suspend fun submitParentControls(
    repository: ParentControlsRepository,
    form: ParentControlForm,
    onClose: () -> Unit,
) {
    form.error = null
    if (form.isAuthenticated) {
        if (
            repository.save(
                pin = form.pin,
                isNearbyEnabled = form.isNearbyEnabled,
                isSharingEnabled = form.isSharingEnabled,
            )
        ) {
            onClose()
        } else {
            form.isAuthenticated = false
            form.pin = ""
            form.error = R.string.parent_pin_error
        }
    } else {
        val isAccepted =
            if (repository.read().hasParentPin) {
                repository.unlock(form.pin)
            } else {
                form.birthdate()?.let { repository.createPin(birthdate = it, pin = form.pin) } == true
            }
        if (isAccepted) {
            val permissions = repository.read()
            form.isNearbyEnabled = permissions.isNearbyEnabled
            form.isSharingEnabled = permissions.isSharingEnabled
            form.isAuthenticated = true
            form.year = ""
            form.month = ""
            form.day = ""
            form.confirmation = ""
        } else {
            form.error = if (repository.read().hasParentPin) R.string.parent_pin_error else R.string.parent_adult_only
        }
    }
}

@Composable
private fun ParentPermissionChoices(form: ParentControlForm) {
    Text(stringResource(R.string.parent_intro))
    Text(stringResource(R.string.parent_data_notice), style = MaterialTheme.typography.bodySmall)
    PrivacyPolicyButton(Modifier.fillMaxWidth())
    ParentPermissionSwitch(label = R.string.parent_nearby, tag = "parent_nearby", checked = form.isNearbyEnabled) {
        form.isNearbyEnabled = it
    }
    ParentPermissionSwitch(label = R.string.parent_sharing, tag = "parent_sharing", checked = form.isSharingEnabled) {
        form.isSharingEnabled = it
    }
    Text(stringResource(R.string.parent_pin_keep), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ParentPermissionSwitch(label: Int, tag: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked, modifier = Modifier.testTag(tag))
    }
}
