/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lebkuchen
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Zuckerguss
import kotlin.math.atan

private const val TITLE_LINE_HEIGHT = 1.1f
private const val DOODLE_TILT_DEGREES = -8f
private const val DOODLE_MARK_SCALE = 1.35f
private const val HEART_TILT_DEGREES = 12f
private val HEART_OFFSET_X = 78.dp
private val HEART_OFFSET_Y = (-20).dp

private const val MIN_PENNANTS = 5
private const val PENNANT_GAP = 1.3f
private const val HALF = 0.5f
private const val ICING_SCALE = 0.84f
private const val ICING_DASH = 7f
private const val ICING_SPACE = 5f
private val BUNTING_HEIGHT = 52.dp
private val BUNTING_SAG = 12.dp
private val PENNANT_WIDTH = 26.dp
private val PENNANT_HEIGHT = 30.dp
private val HEART_SHADOW = 3.dp
private const val HEART_UNITS = 100f

// A classic two-lobed heart in a 100 × 100 box, leaving room at the bottom for the shadow.
private val HeartOutline =
    PathParser()
        .parsePathString(
            "M50,19C50,6 37,0 25,0C10,0 0,11 0,28C0,53 26,71 50,94" +
                "C74,71 100,53 100,28C100,11 90,0 75,0C63,0 50,6 50,19Z",
        )
        .toPath()

/**
 * A festive string of white-blue pennants sagging across the top of a screen; [scale] shrinks it for a slimmer garland
 * above the multiplayer lobby.
 */
@Composable
internal fun Bunting(modifier: Modifier = Modifier, scale: Float = 1f) {
    val palette = LocalDoodlePalette.current
    Canvas(modifier.fillMaxWidth().height(BUNTING_HEIGHT * scale)) {
        val line = 2.dp.toPx()
        val sag = BUNTING_SAG.toPx() * scale
        val pennant = Size(width = PENNANT_WIDTH.toPx() * scale, height = PENNANT_HEIGHT.toPx() * scale)
        val pennantWidth = pennant.width
        val string =
            Path().apply {
                moveTo(x = 0f, y = line)
                quadraticTo(x1 = size.width / 2, y1 = line + 2 * sag, x2 = size.width, y2 = line)
            }
        drawPath(string, palette.outline, style = Stroke(width = line, cap = StrokeCap.Round))
        val count = (size.width / (pennantWidth * PENNANT_GAP)).toInt().coerceAtLeast(MIN_PENNANTS)
        repeat(count) { index ->
            // The string's control point sits mid-width, so x is linear in t and y a simple parabola.
            val t = (index + HALF) / count
            val anchor = Offset(x = t * size.width, y = line + 4 * sag * t * (1 - t))
            val slope = 4 * sag * (1 - 2 * t) / size.width
            rotateRad(atan(slope), pivot = anchor) {
                drawPennant(
                    anchor = anchor,
                    size = pennant,
                    fill = if (index % 2 == 0) Himmelblau else RautenWeiss,
                    outline = palette.outline,
                )
            }
        }
    }
}

private fun DrawScope.drawPennant(anchor: Offset, size: Size, fill: Color, outline: Color) {
    val halfWidth = size.width / 2
    val pennant =
        Path().apply {
            moveTo(x = anchor.x - halfWidth, y = anchor.y)
            lineTo(x = anchor.x + halfWidth, y = anchor.y)
            lineTo(x = anchor.x, y = anchor.y + size.height)
            close()
        }
    drawPath(pennant, fill)
    drawPath(pennant, outline, style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round))
}

/** A gingerbread heart from the fair with an icing border and a sugary greeting piped across it. */
@Composable
internal fun GingerbreadHeart(text: String, modifier: Modifier = Modifier) {
    val shadow = LocalDoodlePalette.current.shadow
    Box(modifier.size(width = 104.dp, height = 92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val heart = heartPath(size)
            val offset = HEART_SHADOW.toPx()
            translate(left = offset, top = offset) { drawPath(heart, shadow) }
            drawPath(heart, Lebkuchen)
            scale(ICING_SCALE, pivot = center) {
                drawPath(
                    path = heart,
                    color = Zuckerguss,
                    style =
                        Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect =
                                PathEffect.dashPathEffect(
                                    floatArrayOf(ICING_DASH.dp.toPx(), ICING_SPACE.dp.toPx()),
                                ),
                        ),
                )
            }
        }
        Text(
            text = text,
            modifier = Modifier.padding(bottom = 14.dp),
            style = MaterialTheme.typography.titleMedium,
            color = Zuckerguss,
        )
    }
}

private fun heartPath(size: Size): Path {
    val scale = Matrix()
    scale.scale(x = size.width / HEART_UNITS, y = size.height / HEART_UNITS)
    return Path().apply {
        addPath(HeartOutline)
        transform(scale)
    }
}

@Composable
internal fun CompactHomeTitle() {
    Row(
        Modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DoodleMark(Modifier.size(46.dp))
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.markerUnderline(MaterialTheme.colorScheme.secondaryContainer),
            style = MaterialTheme.typography.headlineLarge,
        )
    }
}

/** How big the home hero is drawn: phones, tablets, and large windows such as a desktop or a big tablet. */
internal enum class HeroSize(val mark: Dp, val title: TextUnit, val bunting: Dp, val gap: Dp) {
    Small(mark = 108.dp, title = 40.sp, bunting = 400.dp, gap = 8.dp),
    Large(mark = 152.dp, title = 56.sp, bunting = 520.dp, gap = 12.dp),
    Huge(mark = 208.dp, title = 72.sp, bunting = 640.dp, gap = 16.dp),
}

/** Bunting, logo and name; centered in whatever height it gets, so it lines up with the menu beside it. */
@Composable
internal fun HomeHero(size: HeroSize, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(size.gap, Alignment.CenterVertically),
    ) {
        Bunting(Modifier.widthIn(max = size.bunting))
        Box(Modifier.padding(bottom = 8.dp)) {
            DoodleMark(Modifier.size(size.mark))
            GingerbreadHeart(
                text = stringResource(R.string.home_greeting),
                modifier =
                    Modifier.align(Alignment.TopEnd)
                        .offset(x = HEART_OFFSET_X, y = HEART_OFFSET_Y)
                        .rotate(HEART_TILT_DEGREES),
            )
        }
        Text(
            text = stringResource(R.string.app_name),
            // Mustard on paper; the darker container keeps chalk text readable on the slate.
            modifier = Modifier.markerUnderline(MaterialTheme.colorScheme.secondaryContainer),
            style =
                MaterialTheme.typography.displayLarge.copy(
                    fontSize = size.title,
                    lineHeight = size.title * TITLE_LINE_HEIGHT,
                ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

/** The launcher icon as a tilted sticker with an ink outline and a comic shadow. */
@Composable
internal fun DoodleMark(modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier.rotate(DOODLE_TILT_DEGREES).comicShadow(shape, LocalDoodlePalette.current.shadow, 5.dp),
        shape = shape,
        color = colorResource(R.color.icon_background),
        border = inkBorder(3.dp),
    ) {
        // Both adaptive-icon layers, cropped to the launcher's visible area like on the home screen.
        Image(
            painterResource(R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(DOODLE_MARK_SCALE),
        )
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(DOODLE_MARK_SCALE),
        )
    }
}
