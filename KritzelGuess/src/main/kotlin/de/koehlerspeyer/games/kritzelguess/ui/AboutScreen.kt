/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import de.koehlerspeyer.games.kritzelguess.R

@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    var isCreditsOpen by rememberSaveable { mutableStateOf(false) }
    // The page fits one phone screen; long legal texts open in their own dialogs. The outer column
    // scrolls only as a fallback, and the inner one keeps lines at a readable length.
    FillingScrollColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Column(Modifier.widthIn(max = 880.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.back))
            }
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.headlineLarge)
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                // The title already names the app; the license paragraph lives in the credits dialog.
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                        modifier = Modifier.testTag("app_version"),
                    )
                    Text(
                        stringResource(
                            R.string.build_source,
                            stringResource(R.string.build_git_branch),
                            stringResource(R.string.build_git_tag),
                            stringResource(R.string.build_git_hash),
                        ),
                        modifier = Modifier.testTag("build_source"),
                    )
                    Text(stringResource(R.string.author), modifier = Modifier.testTag("app_author"))
                    Text(stringResource(R.string.author_email), modifier = Modifier.testTag("app_author_email"))
                    Text(stringResource(R.string.copyright))
                }
            }
            PrivacyPolicyButton()
            OutlinedButton(
                onClick = { isCreditsOpen = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("credits_button"),
            ) {
                Text(stringResource(R.string.oss_title))
            }
            OpenSourceLicenses()
        }
    }
    if (isCreditsOpen) CreditsDialog { isCreditsOpen = false }
}

@Composable
private fun CreditsDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.oss_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()).testTag("credits"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.app_license_notice), style = MaterialTheme.typography.bodyMedium)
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
                    title = stringResource(R.string.sketchformer_license_title),
                    body = stringResource(R.string.oss_sketchformer),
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
