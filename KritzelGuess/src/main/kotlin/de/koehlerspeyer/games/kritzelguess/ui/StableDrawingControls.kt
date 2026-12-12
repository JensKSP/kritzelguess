/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp

/**
 * Measure the existing tools, then replace them in place: success takes no more drawing space than the tools did. Only
 * when large text or a long translation makes the result taller does the panel grow, so its way on is never cut off;
 * beyond the available height the result scrolls.
 */
@Composable
internal fun StableDrawingControls(result: (@Composable () -> Unit)?, controls: @Composable () -> Unit) {
    Layout(
        contents =
            listOf(
                controls,
                {
                    if (result != null) {
                        // A scroll container clips at its content's edge, so the content keeps room for the comic
                        // shadow under the Next button.
                        Box(Modifier.verticalScroll(rememberScrollState()).padding(bottom = ShadowRoom)) { result() }
                    }
                },
            ),
    ) { (toolSlot, resultSlot), constraints ->
        val tools = toolSlot.map { it.measure(constraints) }
        val toolsHeight = tools.maxOfOrNull { it.height } ?: 0
        val width = tools.maxOfOrNull { it.width } ?: constraints.minWidth
        val results = resultSlot.map { it.measure(constraints.copy(minWidth = width, maxWidth = width)) }
        val height = (results.map { it.height } + toolsHeight).max()
        layout(width = width, height = height) {
            // Unplaced controls are neither drawn nor exposed to touch or accessibility.
            if (result == null) tools.forEach { it.placeRelative(x = 0, y = 0) }
            results.forEach { it.placeRelative(x = 0, y = 0) }
        }
    }
}

// The default offset of comicShadow.
private val ShadowRoom = 4.dp
