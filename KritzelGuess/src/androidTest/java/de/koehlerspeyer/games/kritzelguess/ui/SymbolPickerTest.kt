/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The symbol grid marks the chosen symbol and lets the player pick any other. */
class SymbolPickerTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun pickingMovesTheSelection() {
        val picks = mutableListOf<PlayerSymbol>()
        compose.activity.setContent {
            KritzelGuessTheme {
                var selected by remember { mutableStateOf(PlayerSymbol.PRETZEL) }
                SymbolGrid(name = "Anna", selected = selected) { symbol ->
                    picks += symbol
                    selected = symbol
                }
            }
        }
        compose.onNodeWithTag("symbol_pretzel").assertIsSelected()
        compose.onNodeWithTag("symbol_heart").assertIsNotSelected().performClick()
        compose.onNodeWithTag("symbol_heart").assertIsSelected()
        compose.onNodeWithTag("symbol_pretzel").assertIsNotSelected()
        compose.onNodeWithTag("symbol_castle").performClick()
        assertEquals(listOf(PlayerSymbol.HEART, PlayerSymbol.CASTLE), picks)
        compose.waitForIdle()
        val image = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        File(compose.activity.getExternalFilesDir(null), "family-symbols.png").outputStream().use { output ->
            image.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }

    @Test
    fun fiveShareRowInDialog() {
        compose.activity.setContent {
            KritzelGuessTheme {
                // The room the profile dialog leaves on a phone that is 360 dp wide.
                Box(Modifier.requiredWidth(288.dp)) { SymbolGrid(name = "Anna", selected = PlayerSymbol.HAT) {} }
            }
        }
        val tops = PICKER_ORDER.map {
            compose.onNodeWithTag("symbol_${it.name.lowercase()}").fetchSemanticsNode().positionInRoot.y
        }
        assertEquals(listOf(5, 5, 5, 3), tops.groupingBy { it }.eachCount().values.toList())
    }
}
