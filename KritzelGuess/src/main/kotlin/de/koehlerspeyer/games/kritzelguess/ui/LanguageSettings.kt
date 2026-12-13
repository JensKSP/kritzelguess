/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.AppLanguage

@Composable
internal fun LanguageSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = LocalActivity.current ?: return
    val tags = listOf("") + stringArrayResource(R.array.supported_language_tags)
    val names = listOf(stringResource(R.string.language_system)) + stringArrayResource(R.array.supported_language_names)
    val selectedIndex = tags.indexOf(AppLanguage.selected(context)).coerceAtLeast(0)
    var isExpanded by remember { mutableStateOf(false) }
    Column(modifier) {
        OutlinedButton(
            onClick = { isExpanded = true },
            modifier = Modifier.fillMaxWidth().testTag("language_setting"),
        ) {
            Text(stringResource(R.string.language_setting, names[selectedIndex]))
        }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            tags.forEachIndexed { index, tag ->
                DropdownMenuItem(
                    text = { Text(names[index]) },
                    onClick = {
                        isExpanded = false
                        AppLanguage.select(activity, tag)
                    },
                    modifier = Modifier.testTag("language_" + tag.ifEmpty { "system" }),
                )
            }
        }
    }
}
