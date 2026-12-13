/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
import androidx.compose.ui.test.SemanticsMatcher.Companion.keyIsDefined
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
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
    // layouts differ: one scrolls the icon and heading with the body above pinned buttons, the other leaves the icon
    // out and scrolls the heading, body and buttons. The line at the top of their view stays where it was. So too when
    // the window grows until everything fits, which leaves nothing to scroll, and shrinks again. The test sets its
    // own height, which may be more than the device's window.
    @Test
    fun switchesKeepTheReadersPlace() {
        var isShort by mutableStateOf(true)
        var height by mutableStateOf(SHORT)
        compose.setContent {
            KritzelGuessTheme {
                Column(Modifier.requiredHeight(height)) {
                    DialogLayout(
                        isShort = isShort,
                        title = "Badge",
                        parts = DialogParts(isHeadingScrolling = true, buttons = { Box(Modifier.size(PIN)) }),
                        icon = { Box(Modifier.size(PIN)) },
                    ) {
                        repeat(LINES) { Text("Line $it", Modifier.testTag("line_$it")) }
                    }
                }
            }
        }
        compose.onNodeWithTag(FURTHER).performScrollTo()
        val place = top(READ)
        compose.runOnIdle { isShort = false }
        assertEquals("the place after the icon came", place, top(READ), TOLERANCE)
        compose.runOnIdle { isShort = true }
        assertEquals("the place after the icon went", place, top(READ), TOLERANCE)
        compose.runOnIdle {
            height = TALL
            isShort = false
        }
        val range = compose.onNode(keyIsDefined(VerticalScrollAxisRange)).fetchSemanticsNode().config
        assertEquals("the room to scroll where everything fits", 0f, range[VerticalScrollAxisRange].maxValue(), 0f)
        compose.runOnIdle {
            height = SHORT
            isShort = true
        }
        assertEquals("the place after everything fit", place, top(READ), TOLERANCE)
    }

    // A keyboard's focus on a dialog's second button stays there as the window turns short, which lets the buttons
    // scroll with the rest, and tall again, which pins them below it. A link in the body could take the focus where
    // the button loses it, and so could the first button.
    @Test
    fun buttonKeepsFocusAcrossLayouts() {
        var isShort by mutableStateOf(false)
        var inputModes: InputModeManager? = null
        compose.setContent {
            KritzelGuessTheme {
                inputModes = LocalInputModeManager.current
                Column(Modifier.requiredHeight(SHORT)) {
                    DialogLayout(
                        isShort = isShort,
                        title = "Badge",
                        parts =
                            DialogParts(
                                isHeadingScrolling = true,
                                buttons = {
                                    DialogButtons(
                                        confirm = DialogAction("OK", onClick = {}, tag = CONFIRM),
                                        dismiss = DialogAction("Cancel", onClick = {}),
                                    )
                                },
                            ),
                        icon = { Box(Modifier.size(PIN)) },
                    ) {
                        TextButton(onClick = {}) { Text("Rules") }
                        repeat(LINES) { Text("Line $it") }
                    }
                }
            }
        }
        compose.runOnIdle { inputModes?.requestInputMode(InputMode.Keyboard) }
        compose.onNodeWithTag(CONFIRM).requestFocus().assertIsFocused()
        compose.runOnIdle { isShort = true }
        compose.onNodeWithTag(CONFIRM).assertIsFocused()
        compose.runOnIdle { isShort = false }
        compose.onNodeWithTag(CONFIRM).assertIsFocused()
    }

    private fun top(tag: String): Float = compose.onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

    private companion object {
        const val LINES = 30
        const val READ = "line_20"
        const val FURTHER = "line_24"
        const val TOLERANCE = 1f
        const val CONFIRM = "confirm"
        val PIN = 72.dp
        val SHORT = 300.dp
        val TALL = 3000.dp
    }
}
