/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lebkuchen
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Zuckerguss

private const val ICING_SCALE = 0.84f
private const val HEART_UNITS = 100f

// The heart's widest part sits above its middle, so text is lifted by this share of the height.
private const val TEXT_LIFT = .15f
private const val TEXT_INSET = .14f
private const val SMALL_HEART_DP = 60f

// Icing piped on a heart: small hearts get a thinner line and shorter dashes so their text keeps its room.
private data class Icing(val shadow: Dp, val width: Dp, val dash: Dp, val space: Dp)

private val LargeIcing = Icing(shadow = 3.dp, width = 3.dp, dash = 7.dp, space = 5.dp)
private val SmallIcing = Icing(shadow = 1.5.dp, width = 2.dp, dash = 3.5.dp, space = 2.5.dp)
private val MedalSize = DpSize(width = 34.dp, height = 31.dp)
private val MIN_HEART_TEXT = 8.sp
private val Silver = Color(0xFFD9DEE6)
private val Bronze = Color(0xFFE3A774)

// A classic two-lobed heart in a 100 × 100 box, leaving room at the bottom for the shadow.
private val HeartOutline =
    PathParser()
        .parsePathString(
            "M50,19C50,6 37,0 25,0C10,0 0,11 0,28C0,53 26,71 50,94" +
                "C74,71 100,53 100,28C100,11 90,0 75,0C63,0 50,6 50,19Z",
        )
        .toPath()

/**
 * A gingerbread heart from the fair with an icing border and [text] piped across it: the home greeting, the points at
 * stake during a round and the winner's name. Small hearts get thinner icing so the text keeps its room.
 */
@Composable
internal fun GingerbreadHeart(
    text: String,
    modifier: Modifier = Modifier,
    size: DpSize = DpSize(width = 104.dp, height = 92.dp),
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val shadow = LocalDoodlePalette.current.shadow
    val icing = if (size.width.value < SMALL_HEART_DP) SmallIcing else LargeIcing
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val heart = heartPath(this.size)
            val offset = icing.shadow.toPx()
            translate(left = offset, top = offset) { drawPath(heart, shadow) }
            drawPath(heart, Lebkuchen)
            scale(ICING_SCALE, pivot = center) {
                drawPath(
                    path = heart,
                    color = Zuckerguss,
                    style =
                        Stroke(
                            width = icing.width.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(icing.dash.toPx(), icing.space.toPx())),
                        ),
                )
            }
        }
        Text(
            text = text,
            modifier =
                Modifier.padding(
                    start = size.width * TEXT_INSET,
                    end = size.width * TEXT_INSET,
                    bottom = size.height * TEXT_LIFT,
                ),
            style = style,
            color = Zuckerguss,
            textAlign = TextAlign.Center,
            maxLines = 1,
            // Long scores and large font scales shrink to fit the icing instead of losing digits.
            autoSize = TextAutoSize.StepBased(minFontSize = MIN_HEART_TEXT, maxFontSize = style.fontSize),
        )
    }
}

/**
 * A rank as a small iced heart: gingerbread for the winner, sugar silver and toffee bronze for the places after it, and
 * plain icing below. Players who left get no heart.
 */
@Composable
internal fun HeartMedal(rank: Int?, modifier: Modifier = Modifier) {
    Box(modifier.size(MedalSize), contentAlignment = Alignment.Center) {
        if (rank != null) RankHeart(rank)
    }
}

@Composable
private fun RankHeart(rank: Int) {
    Box(Modifier.size(MedalSize), contentAlignment = Alignment.Center) {
        val fill =
            when (rank) {
                1 -> Lebkuchen
                2 -> Silver
                3 -> Bronze
                else -> Paper
            }
        Canvas(Modifier.matchParentSize()) {
            val heart = heartPath(size)
            drawPath(heart, fill)
            drawPath(heart, Ink, style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round))
        }
        Text(
            text = rank.toString(),
            modifier = Modifier.padding(bottom = MedalSize.height * TEXT_LIFT),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (rank == 1) Zuckerguss else Ink,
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
