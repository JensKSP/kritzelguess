/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

/** Switches between the player's own drawing and the example. The tags of the two chips start with [tag]. */
@Composable
internal fun OwnOrExample(isExample: Boolean, tag: String, onExample: (Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        FilterChip(
            selected = !isExample,
            onClick = { onExample(false) },
            label = { Text(stringResource(R.string.drawings_mine)) },
            modifier = Modifier.testTag("${tag}_mine"),
        )
        FilterChip(
            selected = isExample,
            onClick = { onExample(true) },
            label = { Text(stringResource(R.string.drawings_example)) },
            modifier = Modifier.testTag("${tag}_example"),
        )
    }
}

/**
 * What a lost round was about: first the example and, one tap away, what the player drew. Without ink there is only the
 * example.
 */
@Composable
internal fun RoundPictures(target: String, size: Dp, drawing: () -> DrawingSnapshot) {
    val drawn = remember(target) { drawing() }
    if (drawn.strokes.isEmpty()) {
        ExpectedDoodle(target, size)
        return
    }
    var isExample by rememberSaveable(target) { mutableStateOf(true) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OwnOrExample(isExample, tag = "round") { isExample = it }
        if (isExample) {
            ExpectedDoodle(target, size, isCaptionShown = false)
        } else {
            val description = stringResource(R.string.drawings_mine)
            InkPicture(
                Modifier.size(size).testTag("round_own_picture").semantics {
                    contentDescription = description
                    role = Role.Image
                },
            ) {
                drawn
            }
        }
    }
}

/** The example for a recognized drawing, which is still on the paper. */
internal data class RoundExample(val target: String, val isShown: Boolean, val onShown: (Boolean) -> Unit)

/** The switch over the finished drawing. The example covers the drawing until the player switches back. */
@Composable
internal fun RoundExampleOverlay(example: RoundExample, modifier: Modifier) {
    BoxWithConstraints(modifier.testTag("round_pictures"), contentAlignment = Alignment.TopCenter) {
        val size = minOf(a = maxWidth, b = maxHeight - SwitchRoom, c = LargestExample)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = inkBorder(1.5.dp)) {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    OwnOrExample(example.isShown, tag = "round", onExample = example.onShown)
                }
            }
            if (example.isShown && size > SmallestExample) {
                Surface(shape = MaterialTheme.shapes.medium, color = Paper, border = inkBorder()) {
                    ExpectedDoodle(example.target, size, isCaptionShown = false)
                }
            }
        }
    }
}

private val SwitchRoom = 60.dp
private val SmallestExample = 60.dp
private val LargestExample = 420.dp

/** The player's strokes on a piece of paper, framed as on the drawing canvas. */
@Composable
internal fun InkPicture(modifier: Modifier = Modifier, drawing: () -> DrawingSnapshot) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = Paper,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                DrawingBitmapRenderer.drawInto(
                    canvas = canvas.nativeCanvas,
                    snapshot = drawing(),
                    size = size.minDimension,
                    color = Ink.toArgb(),
                )
            }
        }
    }
}
