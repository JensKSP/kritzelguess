/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand colours shared by the vector mark, the launch theme and the store artwork.
/** Fountain-pen ink for outlines, comic shadows and text on light stickers. */
internal val Ink = Color(0xFF1C2740)

/** Bavarian sky blue of the lozenges and bunting. */
internal val Himmelblau = Color(0xFF2F8FDB)

/** The white of the lozenges, a touch cooler than the paper. */
internal val RautenWeiss = Color(0xFFF6FAFF)

/** Sweet Bavarian mustard for stickers, the timer and marker strokes. */
internal val Senf = Color(0xFFFFC93C)

/** Gingerbread heart from the fair, with sugar icing. */
internal val Lebkuchen = Color(0xFFA6532A)
internal val Zuckerguss = Color(0xFFFFF7EC)

/** The drawing paper stays light in both themes so ink always reads the same. */
internal val Paper = Color(0xFFFFFDF7)
internal val PaperGrid = Color(0xFFDCE7F3)

/**
 * Comic outline colours that Material's scheme has no role for. Light mode draws ink on paper; dark mode draws chalk on
 * the slate, with a near-black offset shadow in both.
 */
@Immutable internal data class DoodlePalette(val outline: Color, val shadow: Color)

internal val LightDoodlePalette = DoodlePalette(outline = Ink, shadow = Ink)
internal val DarkDoodlePalette = DoodlePalette(outline = Color(0xFFE9E2D0), shadow = Color(0xFF04070D))

internal val LocalDoodlePalette = staticCompositionLocalOf { LightDoodlePalette }
