/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import de.koehlerspeyer.games.kritzelguess.ui.theme.DarkColors
import de.koehlerspeyer.games.kritzelguess.ui.theme.DarkDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.LightColors
import de.koehlerspeyer.games.kritzelguess.ui.theme.LightDoodlePalette
import org.junit.Assert.assertTrue
import org.junit.Test

/** A pin not earned yet is the only sign of its button on the badge grid, so it needs 3:1 contrast to the page. */
class BadgePinContrastTest {
    @Test
    fun unearnedPinsStandOut() {
        val themes = mapOf("light" to (LightColors to LightDoodlePalette), "dark" to (DarkColors to DarkDoodlePalette))
        val problems = themes.flatMap { (name, theme) ->
            val (scheme, palette) = theme
            listOf(scheme.background, scheme.surface).mapNotNull { page ->
                val ratio = contrast(first = unearnedPinColor(palette.outline).compositeOver(page), second = page)
                "$name: $ratio".takeIf { ratio < MIN_CONTRAST }
            }
        }
        assertTrue(problems.joinToString(), problems.isEmpty())
    }

    private fun contrast(first: Color, second: Color): Float {
        val (light, dark) = listOf(first.luminance(), second.luminance()).sortedDescending()
        return (light + LUMINANCE_OFFSET) / (dark + LUMINANCE_OFFSET)
    }

    private companion object {
        const val MIN_CONTRAST = 3f
        const val LUMINANCE_OFFSET = .05f
    }
}
