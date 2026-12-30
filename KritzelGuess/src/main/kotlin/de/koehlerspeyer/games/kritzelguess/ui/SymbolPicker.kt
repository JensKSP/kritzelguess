/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/**
 * Every symbol with the player's own initial, in Player 1's seat colour, with the chosen one outlined. The pictures
 * speak for themselves; only TalkBack reads their names.
 */
@Composable
internal fun SymbolGrid(name: String, selected: PlayerSymbol, onPick: (PlayerSymbol) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup().testTag("profile_symbols"),
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = SYMBOLS_PER_ROW,
    ) {
        PICKER_ORDER.forEach { symbol ->
            SymbolOption(name = name, symbol = symbol, isSelected = symbol == selected) { onPick(symbol) }
        }
    }
}

@Composable
private fun SymbolOption(name: String, symbol: PlayerSymbol, isSelected: Boolean, onPick: () -> Unit) {
    val label = symbolName(symbol)
    val shape = MaterialTheme.shapes.medium
    Box(
        Modifier.testTag("symbol_${symbol.name.lowercase()}")
            .clip(shape)
            .border(
                width = 2.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onPick)
            .clearAndSetSemantics {
                contentDescription = label
                selected = isSelected
            }
            .padding(3.dp),
    ) {
        PlayerAvatar(name = name, seat = 0, symbol = symbol, status = null, size = 50.dp)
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
@Suppress("CyclomaticComplexMethod") // A flat list; the compiler checks that every symbol has its name.
internal fun symbolLabel(symbol: PlayerSymbol): Int =
    when (symbol) {
        PlayerSymbol.HAT -> R.string.mp_symbol_hat
        PlayerSymbol.TREE -> R.string.mp_symbol_tree
        PlayerSymbol.PRETZEL -> R.string.mp_symbol_pretzel
        PlayerSymbol.SQUIRREL -> R.string.mp_symbol_squirrel
        PlayerSymbol.HEART -> R.string.mp_symbol_heart
        PlayerSymbol.EDELWEISS -> R.string.mp_symbol_edelweiss
        PlayerSymbol.STAG -> R.string.mp_symbol_stag
        PlayerSymbol.CASTLE -> R.string.mp_symbol_castle
        PlayerSymbol.CAROUSEL_HORSE -> R.string.mp_symbol_carousel_horse
        PlayerSymbol.LION -> R.string.mp_symbol_lion
        PlayerSymbol.COW -> R.string.mp_symbol_cow
        PlayerSymbol.DRAGON -> R.string.mp_symbol_dragon
        PlayerSymbol.DIRNDL -> R.string.mp_symbol_dirndl
        PlayerSymbol.LEDERHOSEN -> R.string.mp_symbol_lederhosen
        PlayerSymbol.HEDGEHOG -> R.string.mp_symbol_hedgehog
        PlayerSymbol.SWAN -> R.string.mp_symbol_swan
        PlayerSymbol.DACHSHUND -> R.string.mp_symbol_dachshund
        PlayerSymbol.FAWN -> R.string.mp_symbol_fawn
    }

/** A colourful mix from the first row on. [PlayerSymbol] itself lists the symbols in the order of hand-out. */
internal val PICKER_ORDER =
    listOf(
        PlayerSymbol.DIRNDL,
        PlayerSymbol.LEDERHOSEN,
        PlayerSymbol.SQUIRREL,
        PlayerSymbol.CAROUSEL_HORSE,
        PlayerSymbol.LION,
        PlayerSymbol.HEDGEHOG,
        PlayerSymbol.COW,
        PlayerSymbol.DRAGON,
        PlayerSymbol.SWAN,
        PlayerSymbol.FAWN,
        PlayerSymbol.DACHSHUND,
        PlayerSymbol.CASTLE,
        PlayerSymbol.HAT,
        PlayerSymbol.TREE,
        PlayerSymbol.PRETZEL,
        PlayerSymbol.HEART,
        PlayerSymbol.EDELWEISS,
        PlayerSymbol.STAG,
    )

private const val SYMBOLS_PER_ROW = 5
