/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/** Every symbol with the player's own initial; symbols other players in the lobby wear show their name instead. */
@Composable
internal fun SymbolDialog(
    lobby: MultiplayerLobbyState,
    seat: Int,
    onPick: (PlayerSymbol) -> Unit,
    onDismiss: () -> Unit,
) {
    DoodleDialog(
        title = stringResource(R.string.mp_symbol_title),
        onDismiss = onDismiss,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_symbols"),
            horizontalArrangement = Arrangement.spacedBy(space = 2.dp, alignment = Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = SYMBOLS_PER_ROW,
        ) {
            PlayerSymbol.entries.forEach { symbol ->
                SymbolOption(lobby = lobby, seat = seat, symbol = symbol, modifier = Modifier.weight(1f)) {
                    onPick(symbol)
                }
            }
        }
        TextButton(onClick = onDismiss, modifier = Modifier.testTag("multiplayer_symbols_close")) {
            Text(stringResource(R.string.close))
        }
    }
}

@Composable
private fun SymbolOption(
    lobby: MultiplayerLobbyState,
    seat: Int,
    symbol: PlayerSymbol,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val owner = lobby.takenSymbols[symbol]
    val isSelected = symbol == lobby.ownSymbol
    val label = symbolName(symbol)
    val description = owner?.let { stringResource(R.string.mp_symbol_taken, label, it) } ?: label
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier
            .testTag("symbol_${symbol.name.lowercase()}")
            .clip(shape)
            .border(
                width = 2.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shape = shape,
            )
            .selectable(selected = isSelected, enabled = owner == null, role = Role.RadioButton, onClick = onPick)
            .clearAndSetSemantics {
                contentDescription = description
                selected = isSelected
            }
            .alpha(if (owner == null) 1f else TAKEN_ALPHA)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerAvatar(name = lobby.nickname, seat = seat, symbol = symbol, status = null, size = 52.dp)
        Text(
            text = owner ?: label,
            modifier = Modifier.padding(top = 4.dp),
            // Long single words such as Lebkuchenherz break at a syllable rather than mid-letter.
            style = MaterialTheme.typography.labelSmall.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun symbolName(symbol: PlayerSymbol): String =
    stringResource(
        when (symbol) {
            PlayerSymbol.HAT -> R.string.mp_symbol_hat
            PlayerSymbol.TREE -> R.string.mp_symbol_tree
            PlayerSymbol.PRETZEL -> R.string.mp_symbol_pretzel
            PlayerSymbol.CHOCOLATE -> R.string.mp_symbol_chocolate
            PlayerSymbol.HEART -> R.string.mp_symbol_heart
            PlayerSymbol.EDELWEISS -> R.string.mp_symbol_edelweiss
            PlayerSymbol.STAG -> R.string.mp_symbol_stag
            PlayerSymbol.MAYPOLE -> R.string.mp_symbol_maypole
        },
    )

private const val SYMBOLS_PER_ROW = 4
private const val TAKEN_ALPHA = 0.4f
