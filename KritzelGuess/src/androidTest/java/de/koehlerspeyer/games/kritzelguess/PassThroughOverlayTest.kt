/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.passThroughPointerInput
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PassThroughOverlayTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun overlayPassesTouches() {
        var hasCanvasReceivedTap = false
        compose.setContent {
            Box(Modifier.size(240.dp)) {
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTapGestures { hasCanvasReceivedTap = true }
                    },
                )
                Box(
                    Modifier.align(Alignment.Center)
                        .size(120.dp)
                        .passThroughPointerInput()
                        .background(Color.Yellow)
                        .testTag("overlay"),
                )
            }
        }
        compose.onNodeWithTag("overlay").performTouchInput { click() }
        compose.runOnIdle { assertTrue(hasCanvasReceivedTap) }
    }
}
