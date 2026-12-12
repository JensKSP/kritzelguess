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

/** Sweet Bavarian mustard for stickers, the timer and marker strokes; the ochre of painted facades. */
internal val Senf = Color(0xFFE8B23A)

/** Gingerbread heart from the fair, with sugar icing. */
internal val Lebkuchen = Color(0xFFA6532A)
internal val Zuckerguss = Color(0xFFFFF7EC)

// Village colours: painted facades, Tracht and window boxes. Art keeps them in both themes, like a printed picture.
/** Loden green of felt hats, jackets and window shutters. */
internal val Lodengruen = Color(0xFF4F6146)

/** Red geraniums in the window boxes, and the red icing on fair hearts. */
internal val Geranienrot = Color(0xFFC7372F)

/** Dark wood of balconies and flower boxes. */
internal val Holzbraun = Color(0xFF7B4A2D)

/** The wine red of a Dirndl bodice, for small Bavarian asides. */
internal val DirndlRot = Color(0xFF7C2438)

/** Sage of frescoed house walls. */
internal val Freskosalbei = Color(0xFFB9C6AE)

/** Pastel facades of the old towns on the Inn. */
internal val Butter = Color(0xFFF3DD8E)
internal val Aprikose = Color(0xFFF0B488)

/** Meadow green under the maypole. */
internal val Wiese = Color(0xFF9DBB72)

/** The drawing paper stays light in both themes so ink always reads the same. */
internal val Paper = Color(0xFFFFFDF7)
internal val PaperGrid = Color(0xFFDCE7F3)

/**
 * Comic outline colours that Material's scheme has no role for. Light mode draws ink on paper; dark mode draws chalk on
 * the slate, with a near-black offset shadow in both.
 */
@Immutable internal data class DoodlePalette(val outline: Color, val shadow: Color, val aside: Color)

internal val LightDoodlePalette = DoodlePalette(outline = Ink, shadow = Ink, aside = DirndlRot)
internal val DarkDoodlePalette =
    DoodlePalette(outline = Color(0xFFE9E2D0), shadow = Color(0xFF04070D), aside = Color(0xFFF4B6C2))

internal val LocalDoodlePalette = staticCompositionLocalOf { LightDoodlePalette }
