/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.Aprikose
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import de.koehlerspeyer.games.kritzelguess.ui.theme.Wiese
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val PoleBlue = Color(0xFF0B62AD)
private val Tuft = Color(0xFF6B6357)
private val Edge = DoodlePen(1.4f)
private val Thin = DoodlePen(0.9f)

private const val AVATAR_UNITS = 48f
private const val COW_WIDTH = 48f
private const val COW_HEIGHT = 34f
private const val POLE_WIDTH = 32f
private const val POLE_HEIGHT = 100f

// Maypole timer: the bar takes the middle of the strip, the fir tree on the end is as wide as the strip is tall.
/** The height of the [MaypoleTimer]. */
internal val TimerHeight = 18.dp
private const val BAR_TOP = .22f
private const val BAR_SHARE = .56f
private const val STRIPE_SLANT = .7f
private const val STRIPE_SHARE = .9f
private const val WREATH_SHARE = .9f
private const val WREATH_TWIG = .55f
private const val WREATH_BUD = .3f
private const val WREATH_FLOWERS = 3
private const val FIR_SPLIT = .55f
private const val FIR_OVERLAP = .3f
private const val TRACK_ALPHA = .5f

/** The guesser: a friendly robot in a loden felt hat with a chamois tuft, on a mustard sticker. */
@Composable
internal fun GuesserAvatar(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    DoodleArt(Robot, Size(width = AVATAR_UNITS, height = AVATAR_UNITS), modifier.size(size))
}

/**
 * The winner's maypole: blue-white spiral, fir top, a wreath with ribbons and two trade signs, a pencil and a robot.
 */
@Composable
internal fun MaypoleArt(modifier: Modifier = Modifier) {
    DoodleArt(Maypole, Size(width = POLE_WIDTH, height = POLE_HEIGHT), modifier)
}

/** A cow in a flower crown, home from the alpine pasture, peeking in to cheer. */
@Composable
internal fun CowFace(modifier: Modifier = Modifier) {
    DoodleArt(Cow, Size(width = COW_WIDTH, height = COW_HEIGHT), modifier)
}

/**
 * The round's clock as a maypole that shrinks toward its fir-tree top: the blue-white pole is the time left, the wreath
 * marks where it ends. The digits beside the prompt stay the readable clock; this strip is decoration.
 */
@Composable
internal fun MaypoleTimer(fraction: Float, modifier: Modifier = Modifier) {
    val outline = LocalDoodlePalette.current.outline
    Canvas(modifier.fillMaxWidth().height(TimerHeight)) {
        val bar =
            Rect(
                offset = Offset(x = 0f, y = size.height * BAR_TOP),
                size = Size(width = size.width - size.height, height = size.height * BAR_SHARE),
            )
        val radius = CornerRadius(bar.height / 2)
        val line = Stroke(width = 1.5.dp.toPx())
        drawRoundRect(
            color = Color.White.copy(alpha = TRACK_ALPHA),
            topLeft = bar.topLeft,
            size = bar.size,
            cornerRadius = radius,
        )
        val poleWidth = bar.width * fraction.coerceIn(minimumValue = 0f, maximumValue = 1f)
        if (poleWidth > bar.height / 2) {
            val pole =
                Path().apply { addRoundRect(RoundRect(rect = bar.copy(right = poleWidth), cornerRadius = radius)) }
            clipPath(pole) {
                drawRect(Color.White)
                drawSpiral(bar.copy(right = poleWidth))
            }
            drawPath(pole, outline, style = line)
        }
        drawRoundRect(color = outline, topLeft = bar.topLeft, size = bar.size, cornerRadius = radius, style = line)
        drawFir(left = bar.right, outline = outline)
        if (poleWidth > bar.height / 2) {
            drawWreath(Offset(x = poleWidth, y = bar.center.y), bar.height * WREATH_SHARE)
        }
    }
}

@Composable
private fun DoodleArt(layers: List<DoodleLayer>, box: Size, modifier: Modifier) {
    Canvas(modifier) {
        val unit = min(a = size.width / box.width, b = size.height / box.height)
        translate(left = (size.width - box.width * unit) / 2, top = (size.height - box.height * unit) / 2) {
            scale(scale = unit, pivot = Offset.Zero) { layers.forEach { drawLayer(it) } }
        }
    }
}

/** A closed outline through [points], for shutters, fir tiers and pole stripes. */
internal fun polygon(points: List<Offset>): Path =
    Path().apply {
        moveTo(x = points.first().x, y = points.first().y)
        points.drop(1).forEach { lineTo(x = it.x, y = it.y) }
        close()
    }

// Blue bands slanting across the white pole, so it reads as the painted spiral of a maypole.
private fun DrawScope.drawSpiral(pole: Rect) {
    val stripe = pole.height * STRIPE_SHARE
    // A collapsed pole has no stripe width to step by, and the loop below would never end.
    if (stripe <= 0f || pole.width <= 0f) return
    val slant = pole.height * STRIPE_SLANT
    var x = pole.left - slant
    while (x < pole.right) {
        val band =
            polygon(
                listOf(
                    Offset(x = x, y = pole.bottom),
                    Offset(x = x + slant, y = pole.top),
                    Offset(x = x + slant + stripe, y = pole.top),
                    Offset(x = x + stripe, y = pole.bottom),
                ),
            )
        drawPath(band, PoleBlue)
        x += stripe * 2
    }
}

// A ring of fir twigs with three red flowers, hung where the pole ends.
private fun DrawScope.drawWreath(center: Offset, radius: Float) {
    drawCircle(color = Lodengruen, radius = radius, center = center, style = Stroke(width = radius * WREATH_TWIG))
    repeat(WREATH_FLOWERS) { flower ->
        val angle = (flower * 2 * PI / WREATH_FLOWERS - PI / 2).toFloat()
        val bud = Offset(x = center.x + radius * cos(angle), y = center.y + radius * sin(angle))
        drawCircle(color = Geranienrot, radius = radius * WREATH_BUD, center = bud)
    }
}

private fun DrawScope.drawFir(left: Float, outline: Color) {
    val width = size.height
    val middle = left + width / 2
    listOf(0f to size.height * FIR_SPLIT, size.height * FIR_OVERLAP to size.height).forEach { (top, bottom) ->
        val tier =
            polygon(
                listOf(
                    Offset(x = middle, y = top),
                    Offset(x = left + width, y = bottom),
                    Offset(x = left, y = bottom),
                ),
            )
        drawPath(tier, Lodengruen)
        drawPath(tier, outline, style = Stroke(width = 1.2.dp.toPx()))
    }
}

// A circle as path data, for dots and flowers in the doodle units below.
private fun dot(x: Float, y: Float, r: Float): String {
    val across = 2 * r
    return "M${x - r},$y a$r,$r 0 1,0 $across,0 a$r,$r 0 1,0 ${-across},0 Z"
}

private val Robot: List<DoodleLayer> by lazy {
    listOf(DoodleLayer(dot(x = 24f, y = 24f, r = 22.5f), fill = Senf, pen = DoodlePen(1.6f))) + RobotHead
}

// The head without the sticker behind it.
private val RobotHead: List<DoodleLayer> by lazy { RobotFace + RobotHat }

/** The face below the hat. */
internal val RobotFace: List<DoodleLayer> by lazy {
    listOf(
        DoodleLayer(
            "M13,22 H35 Q37,22 37,24 V35 Q37,38 34,38 H14 Q11,38 11,35 V24 Q11,22 13,22 Z",
            fill = Color.White,
            pen = Edge,
        ),
        DoodleLayer(dot(x = 19f, y = 29f, r = 2.2f), fill = Ink, pen = null),
        DoodleLayer(dot(x = 29f, y = 29f, r = 2.2f), fill = Ink, pen = null),
        DoodleLayer("M20.5,33.5 Q24,36 27.5,33.5", pen = DoodlePen(1.3f)),
    )
}

/** The hat with its tuft. */
internal val RobotHat: List<DoodleLayer> by lazy {
    listOf(
        DoodleLayer("M28.6,12.5 Q30,6.5 33.5,3.4", pen = DoodlePen(1.6f, Tuft)),
        DoodleLayer("M29.2,12.6 Q32.5,7.5 37,5.8", pen = DoodlePen(1.6f, Tuft)),
        DoodleLayer("M28.2,12.4 Q28.6,7 31,4", pen = DoodlePen(1.6f, Tuft)),
        DoodleLayer("M17,22 L19.2,11.5 Q24,9.6 28.8,11.5 L31,22 Z", fill = Lodengruen, pen = Edge),
        DoodleLayer("M8.5,22.5 Q24,18.5 39.5,22.5 Q24,25 8.5,22.5 Z", fill = Lodengruen, pen = Edge),
        DoodleLayer("M18.2,17.6 Q24,16.2 29.8,17.6", pen = DoodlePen(1.6f, Geranienrot)),
    )
}

private val Cow: List<DoodleLayer> by lazy {
    listOf(
        DoodleLayer("M15,6 Q12.5,1.5 15.5,1", pen = DoodlePen(1.4f)),
        DoodleLayer("M33,6 Q35.5,1.5 32.5,1", pen = DoodlePen(1.4f)),
        DoodleLayer("M11,12 Q3,9 1.5,13.5 Q5,17 11,16 Z", fill = Color.White, pen = Edge),
        DoodleLayer("M37,12 Q45,9 46.5,13.5 Q43,17 37,16 Z", fill = Color.White, pen = Edge),
        DoodleLayer(
            "M11,14 Q11,4.5 20,4.5 H28 Q37,4.5 37,14 V22 Q37,29 30,29 H18 Q11,29 11,22 Z",
            fill = Color.White,
            pen = Edge,
        ),
        DoodleLayer("M28,6 Q34,5.5 35.5,11 Q31,13 28,6 Z", fill = Holzbraun, pen = null),
        DoodleLayer("M12.5,17 Q16,16 16,20.5 Q13,22 12.5,17 Z", fill = Holzbraun, pen = null),
        DoodleLayer(
            "M14,25 Q14,19.5 24,19.5 Q34,19.5 34,25 Q34,32.5 24,32.5 Q14,32.5 14,25 Z",
            fill = Aprikose,
            pen = Edge,
        ),
        DoodleLayer(dot(x = 20.5f, y = 26f, r = 1.3f), fill = Ink, pen = null),
        DoodleLayer(dot(x = 27.5f, y = 26f, r = 1.3f), fill = Ink, pen = null),
        DoodleLayer(dot(x = 18.5f, y = 14f, r = 1.7f), fill = Ink, pen = null),
        DoodleLayer(dot(x = 29.5f, y = 14f, r = 1.7f), fill = Ink, pen = null),
        DoodleLayer("M12.5,6.5 Q24,1.5 35.5,6.5", pen = DoodlePen(1.3f, Lodengruen)),
        DoodleLayer(dot(x = 15f, y = 5.5f, r = 2.6f), fill = Geranienrot, pen = Thin),
        DoodleLayer(dot(x = 19.5f, y = 4f, r = 2.6f), fill = Butter, pen = Thin),
        DoodleLayer(dot(x = 24f, y = 3.4f, r = 2.6f), fill = Himmelblau, pen = Thin),
        DoodleLayer(dot(x = 28.5f, y = 4f, r = 2.6f), fill = Geranienrot, pen = Thin),
        DoodleLayer(dot(x = 33f, y = 5.5f, r = 2.6f), fill = Butter, pen = Thin),
    )
}

private val Maypole: List<DoodleLayer> by lazy {
    listOf(
        DoodleLayer("M2,99 Q16,91 30,99 Z", fill = Wiese, pen = Edge),
        DoodleLayer("M14,16 H18 V96 H14 Z", fill = Color.White, pen = null),
        DoodleLayer(
            "M14,22 L18,18 L18,22.5 L14,26.5 Z M14,31 L18,27 L18,31.5 L14,35.5 Z " +
                "M14,40 L18,36 L18,40.5 L14,44.5 Z M14,49 L18,45 L18,49.5 L14,53.5 Z " +
                "M14,58 L18,54 L18,58.5 L14,62.5 Z M14,67 L18,63 L18,67.5 L14,71.5 Z " +
                "M14,76 L18,72 L18,76.5 L14,80.5 Z M14,85 L18,81 L18,85.5 L14,89.5 Z",
            fill = PoleBlue,
            pen = null,
        ),
        DoodleLayer("M14,16 H18 V96 H14 Z", pen = Edge),
        DoodleLayer("M16,1 L21.5,10 L10.5,10 Z", fill = Lodengruen, pen = Edge),
        DoodleLayer("M16,5.5 L23,16 L9,16 Z", fill = Lodengruen, pen = Edge),
        DoodleLayer("M10.5,21.5 Q7.5,29 9.5,36", pen = DoodlePen(1.5f, Geranienrot)),
        DoodleLayer("M21.5,21.5 Q24.5,29 22.5,36", pen = DoodlePen(1.5f, Himmelblau)),
        DoodleLayer("M9,20 A7,3.2 0 1,0 23,20 A7,3.2 0 1,0 9,20", pen = DoodlePen(2.4f, Lodengruen)),
        DoodleLayer("M14,45 H10 M18,64 H22", pen = Edge),
        DoodleLayer("M1,40 H10 V51 H1 Z", fill = Senf, pen = Edge),
        DoodleLayer("M3.5,49 L8,43.5 L9,44.5 L4.5,50 L3.2,50.3 Z", fill = Ink, pen = null),
        DoodleLayer("M22,58.5 H31 V69.5 H22 Z", fill = Senf, pen = Edge),
        DoodleLayer(
            "M24.2,61 H28.8 Q29.6,61 29.6,61.8 V66.2 Q29.6,67 28.8,67 " +
                "H24.2 Q23.4,67 23.4,66.2 V61.8 Q23.4,61 24.2,61 Z",
            fill = Color.White,
            pen = DoodlePen(0.8f),
        ),
        DoodleLayer(dot(x = 25.3f, y = 64f, r = .7f), fill = Ink, pen = null),
        DoodleLayer(dot(x = 27.7f, y = 64f, r = .7f), fill = Ink, pen = null),
    )
}
