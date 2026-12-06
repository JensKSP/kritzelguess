/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.cos
import kotlin.math.sin

// Every doodle is drawn in a 200 × 160 sketch box and scaled to fit the card.
private const val SKETCH_WIDTH = 200f
private const val SKETCH_HEIGHT = 160f
private const val LINE = 4f
private const val MARK_SCALE = 1.7f
private const val TICKS = 12
private const val DEGREES_PER_TICK = 30f
private const val QUARTER = 3
private const val SPEED_LINES = 3
private val Rose = Color(0xFFF28BA0)

/** A hand-drawn picture for each How to Play step; only large cards have room for it. */
@Composable
internal fun HelpIllustration(step: Int, modifier: Modifier = Modifier) {
    if (step == 1) {
        // Drawing: the app's own pretzel sketch with the pencil still on the paper.
        Box(modifier, contentAlignment = Alignment.Center) {
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().scale(MARK_SCALE),
            )
        }
        return
    }
    val outline = LocalDoodlePalette.current.outline
    Canvas(modifier) {
        val fit = (size.width / SKETCH_WIDTH).coerceAtMost(size.height / SKETCH_HEIGHT)
        translate(left = (size.width - SKETCH_WIDTH * fit) / 2, top = (size.height - SKETCH_HEIGHT * fit) / 2) {
            scale(fit, pivot = Offset.Zero) {
                when (step) {
                    0 -> drawPlayers(outline)
                    2 -> drawStopwatch(outline)
                    else -> drawTrophy(outline)
                }
            }
        }
    }
}

private val inkLine = Stroke(width = LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.outlined(path: Path, fill: Color, outline: Color) {
    drawPath(path, fill)
    drawPath(path, outline, style = inkLine)
}

// Four cheerful players taking turns, heads bobbing at different heights.
private fun DrawScope.drawPlayers(outline: Color) {
    listOf(Himmelblau, Senf, Rose, RautenWeiss).forEachIndexed { index, color ->
        val x = 34f + index * 44f
        val y = if (index % 2 == 0) 80f else 70f
        val shoulders =
            Path().apply {
                moveTo(x = x - 22f, y = 146f)
                quadraticTo(x1 = x, y1 = y + 8f, x2 = x + 22f, y2 = 146f)
                close()
            }
        outlined(shoulders, color, outline)
        drawCircle(color = color, radius = 19f, center = Offset(x = x, y = y))
        drawCircle(color = outline, radius = 19f, center = Offset(x = x, y = y), style = inkLine)
        drawCircle(color = outline, radius = 2.5f, center = Offset(x = x - 6f, y = y - 3f))
        drawCircle(color = outline, radius = 2.5f, center = Offset(x = x + 6f, y = y - 3f))
        val smile =
            Path().apply {
                moveTo(x = x - 7f, y = y + 6f)
                quadraticTo(x1 = x, y1 = y + 13f, x2 = x + 7f, y2 = y + 6f)
            }
        drawPath(smile, outline, style = inkLine)
    }
}

// A stopwatch racing on: the mustard wedge is the time already gone, speed lines show the hurry.
private fun DrawScope.drawStopwatch(outline: Color) {
    val center = Offset(x = 108f, y = 92f)
    val radius = 54f
    val crown =
        Path().apply {
            addRect(Rect(left = 96f, top = 22f, right = 120f, bottom = 34f))
        }
    outlined(crown, Senf, outline)
    drawLine(color = outline, start = Offset(x = 108f, y = 34f), end = Offset(x = 108f, y = 40f), strokeWidth = LINE)
    drawCircle(color = Paper, radius = radius, center = center)
    drawArc(
        color = Senf,
        startAngle = -90f,
        sweepAngle = 130f,
        useCenter = true,
        topLeft = Offset(x = center.x - 44f, y = center.y - 44f),
        size = Size(width = 88f, height = 88f),
    )
    drawCircle(color = outline, radius = radius, center = center, style = Stroke(width = LINE + 1f))
    repeat(TICKS) { tick ->
        val angle = Math.toRadians((tick * DEGREES_PER_TICK - 90f).toDouble())
        val inner = if (tick % QUARTER == 0) 40f else 46f
        drawLine(
            color = outline,
            start = Offset(x = center.x + inner * cos(angle).toFloat(), y = center.y + inner * sin(angle).toFloat()),
            end = Offset(x = center.x + 50f * cos(angle).toFloat(), y = center.y + 50f * sin(angle).toFloat()),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
    }
    val hand = Math.toRadians(40.0)
    drawLine(
        color = outline,
        start = center,
        end = Offset(x = center.x + 38f * cos(hand).toFloat(), y = center.y + 38f * sin(hand).toFloat()),
        strokeWidth = LINE + 1f,
        cap = StrokeCap.Round,
    )
    drawCircle(color = outline, radius = 5f, center = center)
    repeat(SPEED_LINES) { index ->
        val y = 70f + index * 22f
        val start = 14f + index * 6f
        drawLine(
            color = outline,
            start = Offset(x = start, y = y),
            end = Offset(x = start + 22f, y = y),
            strokeWidth = LINE,
            cap = StrokeCap.Round,
        )
    }
}

// A comically big trophy for the best doodler, with a little star and sparkles.
private fun DrawScope.drawTrophy(outline: Color) {
    val cup =
        Path().apply {
            moveTo(x = 62f, y = 26f)
            lineTo(x = 138f, y = 26f)
            lineTo(x = 138f, y = 58f)
            quadraticTo(x1 = 138f, y1 = 102f, x2 = 100f, y2 = 108f)
            quadraticTo(x1 = 62f, y1 = 102f, x2 = 62f, y2 = 58f)
            close()
        }
    val handles =
        Path().apply {
            moveTo(x = 62f, y = 40f)
            quadraticTo(x1 = 34f, y1 = 40f, x2 = 38f, y2 = 62f)
            quadraticTo(x1 = 42f, y1 = 80f, x2 = 66f, y2 = 80f)
            moveTo(x = 138f, y = 40f)
            quadraticTo(x1 = 166f, y1 = 40f, x2 = 162f, y2 = 62f)
            quadraticTo(x1 = 158f, y1 = 80f, x2 = 134f, y2 = 80f)
        }
    drawPath(handles, outline, style = inkLine)
    val stem = Path().apply { addRect(Rect(left = 92f, top = 108f, right = 108f, bottom = 124f)) }
    outlined(stem, Senf, outline)
    val base = Path().apply { addRect(Rect(left = 68f, top = 124f, right = 132f, bottom = 144f)) }
    outlined(base, Himmelblau, outline)
    outlined(cup, Senf, outline)
    val star =
        Path().apply {
            moveTo(x = 100f, y = 44f)
            lineTo(x = 106f, y = 58f)
            lineTo(x = 121f, y = 59f)
            lineTo(x = 109f, y = 68f)
            lineTo(x = 113f, y = 83f)
            lineTo(x = 100f, y = 74f)
            lineTo(x = 87f, y = 83f)
            lineTo(x = 91f, y = 68f)
            lineTo(x = 79f, y = 59f)
            lineTo(x = 94f, y = 58f)
            close()
        }
    outlined(star, RautenWeiss, outline)
    listOf(Offset(x = 30f, y = 24f), Offset(x = 172f, y = 30f), Offset(x = 24f, y = 116f), Offset(x = 176f, y = 120f))
        .forEach { spark ->
            for (arm in listOf(Offset(x = 7f, y = 0f), Offset(x = 0f, y = 7f))) {
                drawLine(
                    color = outline,
                    start = spark - arm,
                    end = spark + arm,
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }
}
