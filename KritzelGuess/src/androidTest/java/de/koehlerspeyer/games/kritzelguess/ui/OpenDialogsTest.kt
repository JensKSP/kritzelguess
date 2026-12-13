/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** A badge ceremony waits for its app composition's dialogs from the frame they are asked for. */
class OpenDialogsTest {
    @get:Rule val compose = createComposeRule()

    private var isShown by mutableStateOf(false)

    @Test fun doodleDialogCounts() = verifyCounted { DoodleDialog(title = "Dialog", onDismiss = {}) { Text("Body") } }

    @Test
    fun accessCheckCounts() = verifyCounted { MultiplayerAccessScreen(step = GateStep.CHECKING, onDismiss = {}) {} }

    private fun verifyCounted(dialog: @Composable () -> Unit) {
        val dialogs = OpenDialogs()
        val elsewhere = OpenDialogs()
        compose.setContent {
            KritzelGuessTheme {
                CompositionLocalProvider(LocalOpenDialogs provides dialogs) { if (isShown) dialog() }
                // Another app composition's counter stays apart.
                CompositionLocalProvider(LocalOpenDialogs provides elsewhere) {}
            }
        }
        compose.runOnIdle { assertEquals(0, dialogs.count) }
        isShown = true
        compose.runOnIdle {
            assertEquals(1, dialogs.count)
            assertEquals(0, elsewhere.count)
        }
        isShown = false
        compose.runOnIdle { assertEquals(0, dialogs.count) }
    }
}
