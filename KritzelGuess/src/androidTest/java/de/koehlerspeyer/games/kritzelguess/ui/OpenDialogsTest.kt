/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** A badge ceremony waits for the game's dialogs from the frame they are asked for. */
class OpenDialogsTest {
    @get:Rule val compose = createComposeRule()

    private var isShown by mutableStateOf(false)

    @Test
    fun dialogsCountWhileShown() {
        compose.setContent {
            KritzelGuessTheme { if (isShown) DoodleDialog(title = "Dialog", onDismiss = {}) { Text("Body") } }
        }
        val before = compose.runOnIdle { OpenDialogs.count }
        isShown = true
        compose.runOnIdle { assertEquals(before + 1, OpenDialogs.count) }
        isShown = false
        compose.runOnIdle { assertEquals(before, OpenDialogs.count) }
    }
}
