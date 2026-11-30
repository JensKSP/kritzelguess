/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.turbodoodle.game.R
import com.turbodoodle.game.data.HighScoreEntry
import com.turbodoodle.game.data.HighScoreTable

/** Shows the leaderboard; [twoColumns] splits it into ranks 1–5 and 6–10 so wide screens need no scrolling. */
@Composable
fun HighScoresDialog(entries: List<HighScoreEntry>, twoColumns: Boolean, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        modifier = if (twoColumns) Modifier.width(800.dp) else Modifier,
        properties = DialogProperties(usePlatformDefaultWidth = !twoColumns),
        title = { Text(stringResource(R.string.high_scores)) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.high_score_explanation), style = MaterialTheme.typography.bodySmall)
                if (twoColumns) {
                    val half = ((entries.size + 1) / 2).coerceAtLeast(1)
                    Row(
                        Modifier.fillMaxWidth().weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        entries.chunked(half).forEachIndexed { column, chunk ->
                            HighScoreList(
                                chunk,
                                compact = false,
                                firstRank = column * half + 1,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    HighScoreList(
                        entries,
                        compact = false,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
fun HighScoreList(
    entries: List<HighScoreEntry>,
    compact: Boolean,
    modifier: Modifier = Modifier,
    firstRank: Int = 1,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 10.dp),
    ) {
        entries.forEachIndexed { index, entry ->
            val rank = firstRank + index
            Row(
                Modifier.fillMaxWidth().testTag("high_score_${rank - 1}"),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("$rank.", Modifier.widthIn(min = 28.dp), fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (!compact && entry.details.isNotBlank()) {
                        Text(
                            entry.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    entry.score.toString(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (!compact) HorizontalDivider()
        }
    }
}

@Composable
fun HighScoreNameDialog(score: Int, onSubmit: (String) -> Unit, onSkip: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.new_high_score)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.high_score_earned, score))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(HighScoreTable.MAX_NAME_LENGTH) },
                    label = { Text(stringResource(R.string.player_name)) },
                    supportingText = { Text("${name.length}/${HighScoreTable.MAX_NAME_LENGTH}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("high_score_name"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(name) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_high_score"),
            ) {
                Text(stringResource(R.string.save_high_score))
            }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text(stringResource(R.string.skip_name)) } },
    )
}
