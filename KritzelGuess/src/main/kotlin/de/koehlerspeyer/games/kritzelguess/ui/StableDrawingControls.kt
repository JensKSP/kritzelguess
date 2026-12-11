/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout

/** Measure the existing tools, then replace them in place: success never takes more drawing space. */
@Composable
internal fun StableDrawingControls(result: (@Composable () -> Unit)?, controls: @Composable () -> Unit) {
    Box {
        Box(
            Modifier.layout { measurable, constraints ->
                val tools = measurable.measure(constraints)
                layout(width = tools.width, height = tools.height) {
                    // Unplaced controls are neither drawn nor exposed to touch or accessibility.
                    if (result == null) tools.placeRelative(0, 0)
                }
            },
        ) {
            controls()
        }
        if (result != null) {
            Box(Modifier.matchParentSize().clipToBounds().verticalScroll(rememberScrollState())) { result() }
        }
    }
}
