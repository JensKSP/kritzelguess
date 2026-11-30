/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.drawing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.turbodoodle.game.R

@Composable
fun DrawingCanvas(
    document: DrawingDocument,
    enabled: Boolean,
    onBegin: (Float, Float) -> Unit,
    onPoint: (Float, Float) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val revision by document.version.collectAsStateWithLifecycle()
    var viewport by remember { mutableStateOf(ViewportTransform(1f, 1f, DrawingBounds())) }
    val description = stringResource(R.string.canvas_description)
    Canvas(
        modifier
            .clipToBounds()
            .background(Color.White)
            .testTag("drawing_canvas")
            .semantics { contentDescription = description }
            .onSizeChanged { viewport = ViewportTransform(it.width.toFloat(), it.height.toFloat(), document.bounds()) }
            .pointerInput(enabled, viewport) {
                if (!enabled) return@pointerInput
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        onBegin(viewport.logicalX(down.position.x), viewport.logicalY(down.position.y))
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            if (change.position != change.previousPosition) {
                                onPoint(viewport.logicalX(change.position.x), viewport.logicalY(change.position.y))
                            }
                            event.changes.forEach { it.consume() }
                        } while (true)
                        onFinish()
                    }
                } finally {
                    onFinish()
                }
            },
    ) {
        // Read revision in draw scope; timer ticks never duplicate the stroke lists.
        @Suppress("UNUSED_VARIABLE") val observedRevision = revision
        translate(viewport.offsetX, viewport.offsetY) {
            scale(viewport.scale, viewport.scale, pivot = Offset.Zero) {
                document.forEachStroke { points, width ->
                    if (points.size == 1) drawCircle(Color.Black, width / 2, Offset(points[0].x, points[0].y))
                    else {
                        val path = Path()
                        traceStroke(
                            points,
                            object : StrokePath {
                                override fun move(x: Float, y: Float) = path.moveTo(x, y)

                                override fun quadratic(cx: Float, cy: Float, x: Float, y: Float) =
                                    path.quadraticTo(cx, cy, x, y)

                                override fun line(x: Float, y: Float) = path.lineTo(x, y)
                            },
                        )
                        drawPath(
                            path,
                            Color.Black,
                            style = DrawStroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }
            }
        }
    }
}
