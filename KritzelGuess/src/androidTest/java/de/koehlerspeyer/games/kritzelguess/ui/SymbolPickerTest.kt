/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyPlayer
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The symbol picker marks the own symbol and keeps symbols other players wear out of reach. */
class SymbolPickerTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun takenSymbolsStayLocked() {
        val picks = mutableListOf<PlayerSymbol>()
        val lobby =
            MultiplayerLobbyState(
                selfId = "anna",
                nickname = "Anna",
                role = LobbyRole.HOST,
                hostId = "anna",
                players =
                    listOf(
                        LobbyPlayer(id = "anna", name = "Anna", symbol = PlayerSymbol.PRETZEL),
                        LobbyPlayer(id = "ben", name = "Ben", symbol = PlayerSymbol.HEART),
                    ),
            )
        compose.activity.setContent { KritzelGuessTheme { SymbolDialog(lobby, seat = 0, onPick = { picks += it }) {} } }
        compose.onNodeWithTag("symbol_pretzel").assertIsSelected()
        compose.onNodeWithTag("symbol_heart").assertIsNotEnabled().assertIsNotSelected()
        compose.onNodeWithTag("symbol_heart").performClick()
        compose.onNodeWithTag("symbol_maypole").assertIsEnabled().performClick()
        compose.onNodeWithTag("symbol_tree").assertIsEnabled().performClick()
        compose.onNodeWithTag("symbol_chocolate").assertIsEnabled().performClick()
        assertEquals(listOf(PlayerSymbol.MAYPOLE, PlayerSymbol.TREE, PlayerSymbol.CHOCOLATE), picks)
        compose.waitForIdle()
        val image = requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        File(compose.activity.getExternalFilesDir(null), "family-symbols.png").outputStream().use { output ->
            image.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
    }
}
