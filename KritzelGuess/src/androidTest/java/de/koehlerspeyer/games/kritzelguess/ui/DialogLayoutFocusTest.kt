/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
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

    // A reader scrolled down a badge's long details keeps their place when the window turns short and back, though the
    // layouts differ: one scrolls the heading with the body above pinned buttons, the other scrolls everything. So too
    // when the window grows until everything fits, which leaves nothing to scroll, and shrinks again.
    @Test
    fun switchesKeepTheReadersPlace() {
        var isShort by mutableStateOf(false)
        var height by mutableStateOf(SHORT)
        compose.setContent {
            KritzelGuessTheme {
                Column(Modifier.height(height)) {
                    DialogLayout(
                        isShort = isShort,
                        title = "Badge",
                        parts = DialogParts(isHeadingScrolling = true),
                        icon = null,
                    ) {
                        repeat(LINES) { Text("Line $it", Modifier.testTag("line_$it")) }
                    }
                }
            }
        }
        compose.onNodeWithTag(READ).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { isShort = true }
        compose.onNodeWithTag(READ).assertIsDisplayed()
        compose.runOnIdle { isShort = false }
        compose.onNodeWithTag(READ).assertIsDisplayed()
        compose.runOnIdle { height = TALL }
        compose.runOnIdle { height = SHORT }
        compose.onNodeWithTag(READ).assertIsDisplayed()
    }

    private companion object {
        const val LINES = 30
        const val READ = "line_20"
        val SHORT = 300.dp
        val TALL = 3000.dp
    }
}
