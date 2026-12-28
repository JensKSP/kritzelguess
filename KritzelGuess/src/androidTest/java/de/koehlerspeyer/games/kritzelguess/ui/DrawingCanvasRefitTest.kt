/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.LOGICAL_SIZE
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The paper shows all the ink, also when undo brings it back after the paper was blank. */
class DrawingCanvasRefitTest {
    @get:Rule val compose = createComposeRule()

    private val document = DrawingDocument()
    private val touches = mutableListOf<Float>()

    @Test
    fun undoShowsAllTheInkAgain() {
        // As after turning the device: the line reaches far beyond a new sheet.
        document.begin(x = 0f, y = 100f, time = 0)
        document.append(x = FAR, y = 100f, time = 1)
        document.finish()
        val callbacks = DrawingCallbacks(onBegin = { x, _ -> touches += x }, onPoint = { _, _ -> }, onFinish = {})
        compose.setContent {
            DrawingCanvas(document = document, enabled = true, callbacks = callbacks, modifier = Modifier.size(300.dp))
        }
        val whole = widthShown()
        assertEquals(FAR, whole, FAR / 20)
        compose.runOnIdle {
            document.selectEraser(true)
            document.begin(x = 0f, y = 100f, time = 2)
            document.append(x = FAR, y = 100f, time = 3)
            document.finish()
        }
        assertEquals("a new sheet", LOGICAL_SIZE, widthShown(), LOGICAL_SIZE / 20)
        compose.runOnIdle { document.undo() }
        assertEquals(whole, widthShown(), 1f)
    }

    // What a touch at the right edge means on the paper.
    private fun widthShown(): Float {
        compose.waitForIdle()
        compose.onNodeWithTag("drawing_canvas").performTouchInput { click(Offset(x = right - 1f, y = centerY)) }
        return compose.runOnIdle { touches.last() }
    }

    private companion object {
        const val FAR = 3_000f
    }
}
