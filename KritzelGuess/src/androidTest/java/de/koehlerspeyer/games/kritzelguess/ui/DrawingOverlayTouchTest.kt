/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The cards over the paper come and go while somebody draws. A line that starts on one goes on without it. */
class DrawingOverlayTouchTest {
    @get:Rule val compose = createComposeRule()

    private val document = DrawingDocument()
    private var isVisible by mutableStateOf(true)

    @Test fun lineOutlivesThePromptCard() = lineOutlives("prompt_flash") { PromptFlash(isVisible, "rabbit", it) }

    @Test
    fun lineOutlivesTheWrongGuess() = lineOutlives("wrong_guess_overlay") { WrongGuessFlash(isVisible, "Rabbit", it) }

    private fun lineOutlives(tag: String, overlay: @Composable (Modifier) -> Unit) {
        compose.setContent {
            KritzelGuessTheme {
                Box(Modifier.size(320.dp)) {
                    DrawingCanvas(
                        document = document,
                        enabled = true,
                        callbacks =
                            DrawingCallbacks(
                                onBegin = { x, y -> document.begin(x, y, 0) },
                                onPoint = { x, y -> document.append(x, y, 0) },
                                onFinish = document::finish,
                            ),
                        modifier = Modifier.fillMaxSize(),
                    )
                    overlay(Modifier.align(Alignment.Center))
                }
            }
        }
        val card = compose.onNodeWithTag(tag).assertIsDisplayed()
        card.performTouchInput { down(center) }
        compose.runOnIdle { isVisible = false }
        compose.onNodeWithTag(tag).assertDoesNotExist()
        val canvas = compose.onNodeWithTag("drawing_canvas")
        repeat(STEPS) { canvas.performTouchInput { moveBy(Offset(x = 4f, y = 2f)) } }
        canvas.performTouchInput { up() }
        compose.runOnIdle {
            val stroke = document.snapshot().strokes.single()
            assertEquals(STEPS + 1, stroke.points.size)
        }
    }

    private companion object {
        const val STEPS = 10
    }
}
