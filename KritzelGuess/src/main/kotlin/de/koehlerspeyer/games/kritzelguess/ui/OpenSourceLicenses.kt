/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.OpenSourceNotice
import de.koehlerspeyer.games.kritzelguess.data.loadOpenSourceNotices
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LICENSE_DIALOG_HEIGHT = .9f

@Composable
internal fun OpenSourceLicenses(modifier: Modifier = Modifier) {
    var isOpen by remember { mutableStateOf(false) }
    AboutLinkButton(
        icon = Icons.Rounded.Description,
        label = stringResource(R.string.show_licenses),
        onClick = { isOpen = true },
        modifier = modifier.testTag("licenses_button"),
    )
    if (isOpen) LicenseBrowser { isOpen = false }
}

@Composable
private fun LicenseBrowser(dispatcher: CoroutineDispatcher = Dispatchers.IO, onClose: () -> Unit) {
    val context = LocalContext.current
    val notices by
        produceState<List<OpenSourceNotice>?>(null, context) {
            value = withContext(dispatcher) { loadOpenSourceNotices(context) }
        }
    var selected by remember { mutableStateOf<OpenSourceNotice?>(null) }
    CountOpenDialog()
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(LICENSE_DIALOG_HEIGHT),
        ) {
            Column(
                Modifier.padding(20.dp).testTag("license_browser"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    selected?.title ?: stringResource(R.string.licenses_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (selected != null) {
                        TextButton(onClick = { selected = null }) { Text(stringResource(R.string.back)) }
                    }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
                }
                val notice = selected
                if (notice != null) {
                    LicenseText(notice, Modifier.weight(1f))
                } else {
                    LicenseList(notices, Modifier.weight(1f)) { selected = it }
                }
            }
        }
    }
}

@Composable
private fun LicenseText(notice: OpenSourceNotice, modifier: Modifier) {
    val paragraphs = remember(notice) { (notice.attribution + "\n\n" + notice.text).split(Regex("""\n\s*\n""")) }
    LazyColumn(modifier.testTag("license_text"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(paragraphs) { paragraph ->
            SelectionContainer { Text(paragraph, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun LicenseList(notices: List<OpenSourceNotice>?, modifier: Modifier, onSelect: (OpenSourceNotice) -> Unit) {
    if (notices == null) {
        CircularProgressIndicator()
    } else {
        LazyColumn(modifier.testTag("license_list"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(notices, key = { it.id }) { item ->
                Surface(
                    onClick = { onSelect(item) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().testTag("license_entry_${item.id}"),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        if (item.attribution.isNotEmpty()) {
                            Text(item.attribution, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
