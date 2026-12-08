/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEvent
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayPlayer
import de.koehlerspeyer.games.kritzelguess.drawing.ReplayStroke
import de.koehlerspeyer.games.kritzelguess.drawing.ViewportTransform

@Composable
internal fun MultiplayerReplayDrawing(replay: DrawingReplay, timeMs: Long, modifier: Modifier = Modifier) {
    val player = remember(replay) { DrawingReplayPlayer(replay) }
    val cache = remember(replay) { ReplayPathCache() }
    val description = stringResource(R.string.multiplayer_replay_canvas)
    Canvas(
        modifier.clipToBounds().background(Color.White).testTag("multiplayer_replay_canvas").semantics {
            contentDescription = description
        },
    ) {
        cache.advance(player, timeMs)
        val viewport = ViewportTransform(screenWidth = size.width, screenHeight = size.height, bounds = replay.bounds)
        translate(left = viewport.offsetX, top = viewport.offsetY) {
            scale(viewport.scale, viewport.scale, Offset.Zero) {
                player.visibleStrokes.forEach { stroke ->
                    val points = stroke.points
                    if (points.size == 1) {
                        drawCircle(Color.Black, replay.brushWidth / 2, Offset(x = points[0].x, y = points[0].y))
                    } else {
                        val cached = cache.path(stroke)
                        drawPath(
                            cached.path,
                            Color.Black,
                            style = Stroke(replay.brushWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawLine(
                            color = Color.Black,
                            start = cached.midpoint,
                            end = cached.lastPoint,
                            strokeWidth = replay.brushWidth,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

/** Completed geometry is retained; only newly revealed points extend an active path. */
private class ReplayPathCache {
    private val paths = mutableMapOf<Int, CachedReplayPath>()
    private var lastTime = -1L

    fun advance(player: DrawingReplayPlayer, timeMs: Long) {
        if (timeMs < lastTime) paths.clear()
        player.advanceTo(timeMs)
        val ids = player.visibleStrokes.mapTo(mutableSetOf()) { it.id }
        paths.keys.retainAll(ids)
        lastTime = timeMs
    }

    fun path(stroke: ReplayStroke): CachedReplayPath =
        paths.getOrPut(stroke.id) { CachedReplayPath(stroke.points.first()) }.apply { extend(stroke.points) }
}

private class CachedReplayPath(first: DrawingReplayEvent) {
    val path = Path().apply { moveTo(x = first.x, y = first.y) }
    private var count = 1
    var midpoint = Offset(x = first.x, y = first.y)
        private set

    var lastPoint = midpoint
        private set

    fun extend(points: List<DrawingReplayEvent>) {
        while (count < points.size) {
            val previous = points[count - 1]
            val current = points[count]
            midpoint = Offset(x = (previous.x + current.x) / 2, y = (previous.y + current.y) / 2)
            path.quadraticTo(x1 = previous.x, y1 = previous.y, x2 = midpoint.x, y2 = midpoint.y)
            lastPoint = Offset(x = current.x, y = current.y)
            count++
        }
    }
}
