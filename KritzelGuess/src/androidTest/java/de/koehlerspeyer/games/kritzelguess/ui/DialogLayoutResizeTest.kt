/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * A dialog lays its card out anew when the window changes between short and tall, as when the keyboard opens and closes
 * on the name field of the profile editor. Short windows scroll the whole card, taller ones only the body.
 */
class DialogLayoutResizeTest {
    @get:Rule val compose = createComposeRule()

    private var height by mutableStateOf(TALL)
    private var name by mutableStateOf("")

    // The keyboard makes the window short, Player 1 scrolls the card down, then the keyboard closes. The title and the
    // field are back where they were, not still scrolled away by the short layout, and the body scrolls on its own.
    @Test
    fun grownWindowDropsCardScroll() {
        showDialog()
        val title = top(title())
        val field = top(field())
        height = SHORT
        lastLine().performScrollTo()
        assertTrue("the card did not scroll", top(title()) < title - TOLERANCE)
        height = TALL
        assertEquals("the title after the window grew", title, top(title()), TOLERANCE)
        assertEquals("the field after the window grew", field, top(field()), TOLERANCE)
        lastLine().performScrollTo()
        assertTrue("the body did not scroll", top(field()) < field - TOLERANCE)
        assertEquals("the title after the body scrolled", title, top(title()), TOLERANCE)
    }

    // The other way round: Player 1 scrolls the body of the tall dialog down, then the keyboard makes the window short.
    // The card starts at its top, with the title and the field where they were before, and scrolls as a whole.
    @Test
    fun shrunkWindowDropsBodyScroll() {
        showDialog()
        val title = top(title())
        val field = top(field())
        lastLine().performScrollTo()
        assertTrue("the body did not scroll", top(field()) < field - TOLERANCE)
        height = SHORT
        assertEquals("the title after the window shrank", title, top(title()), TOLERANCE)
        assertEquals("the field after the window shrank", field, top(field()), TOLERANCE)
        lastLine().performScrollTo()
        assertTrue("the card did not scroll", top(title()) < title - TOLERANCE)
    }

    // A dialog card with a name field above a long body, in a window of the height above.
    private fun showDialog() {
        compose.setContent {
            KritzelGuessTheme {
                Box(Modifier.height(height)) {
                    StickerCard {
                        DialogLayout(
                            isShort = height < ShortDialogHeight,
                            title = TITLE,
                            parts = DialogParts(buttons = { DialogCloseButton(text = "Save", onClick = {}) }),
                            icon = null,
                        ) {
                            OutlinedTextField(value = name, onValueChange = { name = it }, Modifier.testTag(FIELD))
                            repeat(LINES) { Text("Line $it", Modifier.testTag("line_$it")) }
                        }
                    }
                }
            }
        }
    }

    private fun title() = compose.onNode(hasText(TITLE))

    private fun field() = compose.onNodeWithTag(FIELD)

    private fun lastLine() = compose.onNodeWithTag("line_${LINES - 1}")

    private fun top(node: SemanticsNodeInteraction): Float {
        compose.waitForIdle()
        return node.fetchSemanticsNode().positionInRoot.y
    }

    private companion object {
        const val TITLE = "Profile"
        const val FIELD = "name"
        const val LINES = 40
        const val TOLERANCE = 1f
        val SHORT = 300.dp
        val TALL = 640.dp
    }
}
