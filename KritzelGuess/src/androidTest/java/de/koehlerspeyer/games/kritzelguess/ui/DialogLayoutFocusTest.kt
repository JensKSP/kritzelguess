/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DialogLayoutFocusTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun shortWindowsKeepTheField() {
        var isShort by mutableStateOf(false)
        var name by mutableStateOf("")
        compose.setContent {
            KritzelGuessTheme {
                Column {
                    DialogLayout(isShort = isShort, title = "Profile", parts = DialogParts(), icon = null) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, Modifier.testTag("name"))
                    }
                }
            }
        }
        compose.onNodeWithTag("name").performClick()
        compose.onNodeWithTag("name").performTextInput("Mi")
        // The keyboard takes so much room that the dialog switches to its scrolling layout.
        compose.runOnIdle { isShort = true }
        compose.onNodeWithTag("name").assertIsFocused().performTextInput("a")
        compose.runOnIdle { isShort = false }
        compose.onNodeWithTag("name").assertIsFocused()
        compose.runOnIdle { assertEquals("Mia", name) }
    }
}
