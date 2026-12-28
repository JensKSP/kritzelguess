/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.PaperGrid
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach

private val GRID_SPACING = 22.dp

/**
 * Decides which [visiblePart] of the paper a screen of a given size shows. When the [freeArea] changes because a panel
 * over the paper grows, the paper fits again as soon as the pen lifts.
 */
internal data class PaperFit(val freeArea: () -> Any? = { null }, val visiblePart: (IntSize) -> DrawingBounds)

/** A sheet of paper to draw on. */
@Composable
internal fun DrawingCanvas(
    document: DrawingDocument,
    enabled: Boolean,
    callbacks: DrawingCallbacks,
    modifier: Modifier = Modifier,
    fit: PaperFit = PaperFit { document.bounds() },
) {
    val revision by document.version.collectAsStateWithLifecycle()
    var viewport by remember { mutableStateOf(ViewportTransform(1f, 1f, DrawingBounds())) }
    val currentFit by rememberUpdatedState(fit)
    // A new viewport ends the stroke that is being drawn, so only a new size or document may change it at once.
    val fitPaper =
        remember(document) {
            { size: IntSize ->
                viewport =
                    ViewportTransform(
                        screenWidth = size.width.toFloat(),
                        screenHeight = size.height.toFloat(),
                        bounds = currentFit.visiblePart(size),
                    )
                document.setViewportBounds(
                    DrawingBounds(
                        left = viewport.toLogicalX(0f),
                        top = viewport.toLogicalY(0f),
                        right = viewport.toLogicalX(size.width.toFloat()),
                        bottom = viewport.toLogicalY(size.height.toFloat()),
                    ),
                )
            }
        }
    LaunchedEffect(document) {
        // Once the last stroke is gone, the paper is like a new sheet again.
        val emptied = document.version.map { document.isEmpty }.distinctUntilChanged().filter { it }
        val covered = snapshotFlow {
            currentFit.freeArea()
        }
            .drop(1)
        // Undo may bring back ink that this view of the new sheet does not show.
        merge(emptied, covered, document.inkReturns.drop(1))
            .onEach { document.version.first { !document.hasActiveStroke } }
            .filter { viewport.screenWidth > 1f }
            .collect {
                fitPaper(IntSize(width = viewport.screenWidth.toInt(), height = viewport.screenHeight.toInt()))
            }
    }
    val description = stringResource(R.string.canvas_description)
    Canvas(
        modifier
            .clipToBounds()
            .background(Paper)
            .testTag("drawing_canvas")
            .semantics { contentDescription = description }
            .onSizeChanged(fitPaper)
            .pointerInput(enabled, viewport) {
                if (enabled) collectDrawingGestures(viewport, callbacks)
            },
    ) {
        // Read revision in draw scope; timer ticks never duplicate the stroke lists.
        @Suppress("UNUSED_VARIABLE") val observedRevision = revision
        drawSquaredPaper()
        drawDocument(document, viewport)
        document.eraserSpot?.let { drawEraser(it, viewport) }
    }
}

// Shows what the finger rubs out, which hides the lines under it.
private fun DrawScope.drawEraser(spot: PaperSpot, viewport: ViewportTransform) {
    val center =
        Offset(
            x = spot.x * viewport.scale + viewport.offsetX,
            y = spot.y * viewport.scale + viewport.offsetY,
        )
    val radius = ERASER_RADIUS * viewport.scale
    drawCircle(color = Paper.copy(alpha = ERASER_ALPHA), radius = radius, center = center)
    drawCircle(color = Ink, radius = radius, center = center, style = DrawStroke(ERASER_EDGE.toPx()))
}

private const val ERASER_ALPHA = .8f
private val ERASER_EDGE = 2.dp

private suspend fun PointerInputScope.collectDrawingGestures(
    viewport: ViewportTransform,
    callbacks: DrawingCallbacks,
) {
    try {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            callbacks.onBegin(viewport.toLogicalX(down.position.x), viewport.toLogicalY(down.position.y))
            do {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) break
                if (change.position != change.previousPosition) {
                    callbacks.onPoint(viewport.toLogicalX(change.position.x), viewport.toLogicalY(change.position.y))
                }
                event.changes.forEach { it.consume() }
            } while (true)
            callbacks.onFinish()
        }
    } finally {
        callbacks.onFinish()
    }
}

// Faint school-notebook squares in screen space. Only the display shows them: the classifier
// renders strokes itself on a plain white bitmap.
private fun DrawScope.drawSquaredPaper() {
    val step = GRID_SPACING.toPx()
    var x = step
    while (x < size.width) {
        drawLine(
            color = PaperGrid,
            start = Offset(x = x, y = 0f),
            end = Offset(x = x, y = size.height),
            strokeWidth = DrawStroke.HairlineWidth,
        )
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(
            color = PaperGrid,
            start = Offset(x = 0f, y = y),
            end = Offset(x = size.width, y = y),
            strokeWidth = DrawStroke.HairlineWidth,
        )
        y += step
    }
}

private fun DrawScope.drawDocument(document: DrawingDocument, viewport: ViewportTransform) {
    translate(left = viewport.offsetX, top = viewport.offsetY) {
        scale(viewport.scale, viewport.scale, pivot = Offset.Zero) {
            document.forEachStroke { points, width ->
                if (points.size == 1) {
                    drawCircle(Ink, width / 2, Offset(x = points[0].x, y = points[0].y))
                } else {
                    val path = Path()
                    traceStroke(
                        points,
                        object : StrokePath {
                            override fun move(x: Float, y: Float) = path.moveTo(x, y)

                            override fun quadratic(cx: Float, cy: Float, x: Float, y: Float) =
                                path.quadraticTo(x1 = cx, y1 = cy, x2 = x, y2 = y)

                            override fun line(x: Float, y: Float) = path.lineTo(x, y)
                        },
                    )
                    drawPath(
                        path,
                        Ink,
                        style = DrawStroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}
