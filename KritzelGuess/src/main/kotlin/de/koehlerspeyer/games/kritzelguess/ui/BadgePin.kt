/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// The finish of a hat pin: bronze, silver and gold for levelled badges, blue-and-white enamel for one-time badges and
// gold again for one that turns gold.
private enum class PinFinish(val rim: Color, val face: Color) {
    BRONZE(rim = BronzeRim, face = BronzeFace),
    SILVER(rim = SilverRim, face = SilverFace),
    GOLD(rim = GoldRim, face = GoldFace),
    ENAMEL(rim = Himmelblau, face = Paper),
}

private val BronzeRim = Color(0xFFB0703F)
private val BronzeFace = Color(0xFFE6B48A)
private val SilverRim = Color(0xFF9CA6B0)
private val SilverFace = Color(0xFFE6EAEE)
private val GoldRim = Color(0xFFD29A1E)
private val GoldFace = Color(0xFFF7DC86)

// The pin this badge wears on the hat, or null before it is earned.
private val BadgeStanding.finish: PinFinish?
    get() =
        when {
            !isEarned -> null
            !badge.isLevelled -> if (level > 1) PinFinish.GOLD else PinFinish.ENAMEL
            else -> LEVEL_FINISHES[(level - 1).coerceIn(minimumValue = 0, maximumValue = LEVEL_FINISHES.lastIndex)]
        }

private val LEVEL_FINISHES = listOf(PinFinish.BRONZE, PinFinish.SILVER, PinFinish.GOLD)

/**
 * A round Bavarian hat pin with the badge's motif. A badge not earned yet is a dashed outline with a faint motif; a
 * secret one shows only a question mark. The pin draws no name: the button or text around it names the badge.
 */
@Composable
internal fun BadgePin(standing: BadgeStanding, size: Dp, modifier: Modifier = Modifier) {
    val finish = standing.finish
    val outline = LocalDoodlePalette.current.outline
    val faint = unearnedPinColor(outline)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            if (finish == null) {
                drawUnearned(faint)
            } else {
                drawPin(finish, Ink)
            }
        }
        if (standing.isHidden) {
            val fontSize = with(LocalDensity.current) { (size * MOTIF_SHARE).toSp() }
            // The card around the pin already says the badge is secret.
            Text(
                text = "?",
                modifier = Modifier.clearAndSetSemantics {},
                color = faint,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Icon(
                imageVector = standing.badge.icon,
                contentDescription = null,
                modifier = Modifier.size(size * MOTIF_SHARE),
                tint = if (finish == null) faint else Ink,
            )
        }
    }
}

/**
 * The faint ink of a pin not earned yet. On the badge grid such a pin is the only sign of its button, so it keeps at
 * least 3:1 contrast to the page in both themes.
 */
internal fun unearnedPinColor(outline: Color): Color = outline.copy(alpha = UNEARNED_ALPHA)

private fun DrawScope.drawUnearned(color: Color) {
    val width = 1.5.dp.toPx()
    val dash = 4.dp.toPx()
    drawCircle(
        color = color,
        radius = size.minDimension / 2 - width,
        style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2))),
    )
}

// A metal rim, a lighter face, a shine at the upper left; enamel pins have a blue-and-white lozenge rim instead.
private fun DrawScope.drawPin(finish: PinFinish, ink: Color) {
    val radius = size.minDimension / 2
    val line = (radius * LINE_SHARE).coerceAtLeast(1.dp.toPx())
    if (finish == PinFinish.ENAMEL) {
        drawCircle(Paper, radius = radius)
        val sweep = FULL_TURN / ENAMEL_SEGMENTS
        repeat(ENAMEL_SEGMENTS / 2) { index ->
            drawArc(
                color = finish.rim,
                startAngle = index * 2 * sweep,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = Offset.Zero,
                size = Size(width = radius * 2, height = radius * 2),
            )
        }
    } else {
        drawCircle(finish.rim, radius = radius)
    }
    drawCircle(finish.face, radius = radius * FACE_SHARE)
    drawCircle(ink, radius = radius * FACE_SHARE, style = Stroke(width = line * THIN_SHARE))
    drawArc(
        color = Color.White.copy(alpha = SHINE_ALPHA),
        startAngle = SHINE_START,
        sweepAngle = SHINE_SWEEP,
        useCenter = false,
        topLeft = Offset(x = radius * SHINE_INSET, y = radius * SHINE_INSET),
        size = Size(width = radius * 2 * (1 - SHINE_INSET), height = radius * 2 * (1 - SHINE_INSET)),
        style = Stroke(width = line),
    )
    drawCircle(ink, radius = radius - line / 2, style = Stroke(width = line))
}

private const val MOTIF_SHARE = .5f
private const val UNEARNED_ALPHA = .6f
private const val FACE_SHARE = .72f
private const val LINE_SHARE = .08f
private const val THIN_SHARE = .6f
private const val ENAMEL_SEGMENTS = 16
private const val SHINE_ALPHA = .7f
private const val SHINE_START = 190f
private const val SHINE_SWEEP = 60f
private const val SHINE_INSET = .2f
