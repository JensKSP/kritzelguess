/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.DrawingTally
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.collected
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal data class CollectionFilter(
    val difficulty: DrawingDifficulty? = null,
    val isWonOnly: Boolean = false,
    val query: String = "",
)

internal fun CollectionFilter.results(
    catalogs: Map<DrawingDifficulty, List<String>>,
    drawings: Map<String, DrawingTally>,
    displayName: (String) -> String,
): List<String> {
    val ids = difficulty?.let { catalogs.getValue(it) } ?: catalogs.values.flatten()
    val search = query.trim().uppercase()
    if (!isWonOnly && search.isEmpty()) return ids
    return ids.filter { id ->
        // Wins from earlier versions count even if they have no saved picture.
        val recognized = drawings[id]?.recognized ?: 0
        (!isWonOnly || recognized > 0) && (search.isEmpty() || displayName(id).uppercase().contains(search))
    }
}

private val FilterSaver =
    listSaver<CollectionFilter, String>(
        save = { listOf(it.difficulty?.name.orEmpty(), it.isWonOnly.toString(), it.query) },
        restore = { (level, won, query) ->
            CollectionFilter(DrawingDifficulty.entries.firstOrNull { it.name == level }, won.toBoolean(), query)
        },
    )

@Composable
internal fun rememberCollectionFilter() =
    rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(CollectionFilter()) }

@Composable
internal fun CollectionControls(
    filter: CollectionFilter,
    stats: PlayerStats,
    modifier: Modifier = Modifier,
    onFilter: (CollectionFilter) -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DrawingSearch(filter.query) { onFilter(filter.copy(query = it)) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val options = listOf(null) + DrawingDifficulty.entries
            options.forEach { option ->
                FilterChip(
                    selected = option == filter.difficulty,
                    onClick = {
                        focus.clearFocus()
                        onFilter(filter.copy(difficulty = option))
                    },
                    label = {
                        Text(
                            text = stringResource(option?.label ?: R.string.stats_all),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    modifier = Modifier.testTag("collection_tab_${option?.run { name.lowercase() } ?: "all"}"),
                )
            }
            FilterChip(
                selected = filter.isWonOnly,
                onClick = {
                    focus.clearFocus()
                    onFilter(filter.copy(isWonOnly = !filter.isWonOnly))
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
                label = { Text(stringResource(R.string.drawings_won_only)) },
                modifier = Modifier.testTag("collection_won_only"),
            )
            val total = filter.difficulty?.classCount ?: DrawingDifficulty.entries.sumOf { it.classCount }
            Text(
                text = stringResource(R.string.badge_progress, stats.collected(filter.difficulty), total),
                modifier = Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun DrawingSearch(query: String, onQuery: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth().testTag("collection_search"),
        label = { Text(stringResource(R.string.drawings_search)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon =
            if (query.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = { onQuery("") }, modifier = Modifier.testTag("collection_clear")) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear))
                    }
                }
            },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}
