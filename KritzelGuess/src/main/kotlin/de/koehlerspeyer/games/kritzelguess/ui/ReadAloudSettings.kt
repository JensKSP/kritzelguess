/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R

/**
 * The switch for reading the word aloud above the language, whose voice it speaks with. Where the language has no
 * voice, a note under the switch offers the speech engine's voice downloads.
 */
@Composable
internal fun LanguageAndVoiceSettings(preferences: HomePreferences) {
    SwitchRow(
        label = stringResource(R.string.read_aloud_setting),
        isOn = preferences.isReadAloudEnabled,
        onChange = preferences.onReadAloud,
        tag = "read_aloud_toggle",
    )
    if (preferences.isReadAloudEnabled && LocalPromptVoice.current.isMissing) NoVoiceNote()
    HorizontalDivider()
    LanguageSettings()
}

@Composable
private fun NoVoiceNote() {
    val voice = LocalPromptVoice.current
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.read_aloud_no_voice),
            modifier = Modifier.weight(1f).testTag("read_aloud_no_voice"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = {
                if (!voice.openInstaller(context)) {
                    Toast.makeText(context, R.string.read_aloud_no_installer, Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.testTag("install_voice"),
        ) {
            Text(stringResource(R.string.read_aloud_install_voice))
        }
    }
}
