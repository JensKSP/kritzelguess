/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/** Every symbol with the player's own initial, in Player 1's seat colour, with the chosen one outlined. */
@Composable
internal fun SymbolGrid(name: String, selected: PlayerSymbol, onPick: (PlayerSymbol) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup().testTag("profile_symbols"),
        horizontalArrangement = Arrangement.spacedBy(space = 2.dp, alignment = Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = SYMBOLS_PER_ROW,
    ) {
        PlayerSymbol.entries.forEach { symbol ->
            SymbolOption(
                name = name,
                symbol = symbol,
                isSelected = symbol == selected,
                modifier = Modifier.weight(1f),
            ) {
                onPick(symbol)
            }
        }
    }
}

@Composable
private fun SymbolOption(
    name: String,
    symbol: PlayerSymbol,
    isSelected: Boolean,
    modifier: Modifier,
    onPick: () -> Unit,
) {
    val label = symbolName(symbol)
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
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onPick)
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
            }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerAvatar(name = name, seat = 0, symbol = symbol, status = null, size = 52.dp)
        Text(
            text = label,
            modifier = Modifier.padding(top = 4.dp),
            // Long single words such as Lebkuchenherz break at a syllable rather than mid-letter.
            style = MaterialTheme.typography.labelSmall.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph),
            textAlign = TextAlign.Center,
            maxLines = SYMBOL_LABEL_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A [PlayerAvatar] that TalkBack reads as its symbol, not as the drawn initial of the name shown beside it. */
@Composable
internal fun SymbolAvatar(name: String, seat: Int, symbol: PlayerSymbol, status: SeatStatus?, size: Dp) {
    val label = symbolName(symbol)
    Box(Modifier.clearAndSetSemantics { contentDescription = label }) {
        PlayerAvatar(name = name, seat = seat, symbol = symbol, status = status, size = size)
    }
}

@Composable internal fun symbolName(symbol: PlayerSymbol): String = stringResource(symbolLabel(symbol))

@StringRes
internal fun symbolLabel(symbol: PlayerSymbol): Int =
    when (symbol) {
        PlayerSymbol.HAT -> R.string.mp_symbol_hat
        PlayerSymbol.TREE -> R.string.mp_symbol_tree
        PlayerSymbol.PRETZEL -> R.string.mp_symbol_pretzel
        PlayerSymbol.CHOCOLATE -> R.string.mp_symbol_chocolate
        PlayerSymbol.HEART -> R.string.mp_symbol_heart
        PlayerSymbol.EDELWEISS -> R.string.mp_symbol_edelweiss
        PlayerSymbol.STAG -> R.string.mp_symbol_stag
        PlayerSymbol.MAYPOLE -> R.string.mp_symbol_maypole
    }

private const val SYMBOLS_PER_ROW = 4

// A hyphenated word such as Ginger-bread heart needs three lines in the narrow profile dialog.
private const val SYMBOL_LABEL_LINES = 3
