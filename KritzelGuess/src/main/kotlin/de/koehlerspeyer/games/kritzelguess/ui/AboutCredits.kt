/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R

@Composable
internal fun CreditsDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.oss_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()).testTag("credits"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.app_license_notice), style = MaterialTheme.typography.bodyMedium)
                NoticeCard(
                    title = stringResource(R.string.creation_tools_title),
                    body = stringResource(R.string.creation_tools_notice),
                )
                Text(stringResource(R.string.oss_intro), style = MaterialTheme.typography.bodyMedium)
                NoticeCard(
                    title = stringResource(R.string.libraries_title),
                    body = stringResource(R.string.oss_components),
                )
                NoticeCard(title = stringResource(R.string.models_title), body = stringResource(R.string.oss_models))
                NoticeCard(
                    title = stringResource(R.string.font_license_title),
                    body = stringResource(R.string.font_license_notice),
                )
                NoticeCard(
                    title = stringResource(R.string.dataset_license_title),
                    body = stringResource(R.string.dataset_attribution),
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun NoticeCard(title: String, body: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
