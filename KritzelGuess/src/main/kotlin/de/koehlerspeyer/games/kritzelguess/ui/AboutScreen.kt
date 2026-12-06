/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import de.koehlerspeyer.games.kritzelguess.R

@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    // The outer column scrolls across the full width; the inner one keeps lines at a readable length.
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 880.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.back))
            }
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.headlineLarge)
            PrivacyPolicyButton()
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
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
                    Text(stringResource(R.string.app_license_notice))
                }
            }
            Text(stringResource(R.string.oss_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.oss_intro), style = MaterialTheme.typography.bodyLarge)
            NoticeCard(title = stringResource(R.string.libraries_title), body = stringResource(R.string.oss_components))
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
            OpenSourceLicenses()
            Spacer(Modifier.height(20.dp))
        }
    }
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
