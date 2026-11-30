/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.turbodoodle.game.R
import com.turbodoodle.game.data.OpenSourceNotice
import com.turbodoodle.game.data.loadOpenSourceNotices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun OpenSourceLicenses() {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("licenses_button"),
    ) {
        Text(stringResource(R.string.show_licenses))
    }
    if (open) LicenseBrowser { open = false }
}

@Composable
private fun LicenseBrowser(onClose: () -> Unit) {
    val context = LocalContext.current
    val notices by
        produceState<List<OpenSourceNotice>?>(null, context) {
            value = withContext(Dispatchers.IO) { loadOpenSourceNotices(context) }
        }
    var selected by remember { mutableStateOf<OpenSourceNotice?>(null) }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Column(
                Modifier.padding(20.dp).testTag("license_browser"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    selected?.title ?: stringResource(R.string.licenses_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (selected != null)
                        TextButton(onClick = { selected = null }) { Text(stringResource(R.string.back)) }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
                }
                val notice = selected
                if (notice != null) {
                    val paragraphs =
                        remember(notice) { (notice.attribution + "\n\n" + notice.text).split(Regex("\\n\\s*\\n")) }
                    LazyColumn(
                        Modifier.weight(1f).testTag("license_text"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(paragraphs) { paragraph ->
                            SelectionContainer { Text(paragraph, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                } else {
                    val loaded = notices
                    if (loaded == null) {
                        CircularProgressIndicator()
                    } else {
                        LazyColumn(
                            Modifier.weight(1f).testTag("license_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(loaded, key = { it.id }) { item ->
                                Surface(
                                    onClick = { selected = item },
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth().testTag("license_entry_${item.id}"),
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                                        if (item.attribution.isNotEmpty())
                                            Text(item.attribution, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
