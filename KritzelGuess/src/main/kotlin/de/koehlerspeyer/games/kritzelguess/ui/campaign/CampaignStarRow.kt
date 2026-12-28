/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import de.koehlerspeyer.games.kritzelguess.ui.starCorners
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

/** The three stars of a place, of which the first [stars] are golden. An empty one shows what is still to earn. */
@Composable
internal fun StarRow(
    stars: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    outline: Color = LocalDoodlePalette.current.outline,
) {
    Canvas(modifier.starSpace(stars, size)) {
        repeat(MAX_STARS) { star -> drawStar(center = starCenter(star), StarLook(isGolden = star < stars), outline) }
    }
}

/**
 * The same three stars while a drawing earns them. Each one that comes on top of those from [before] lands in its spot,
 * one after the other. Without animations it simply shows.
 */
@Composable
internal fun LandingStars(
    stars: Int,
    before: Int,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val landings = List(MAX_STARS) { star -> starLanding(star, stars, before) }
    val outline = LocalDoodlePalette.current.outline
    Canvas(modifier.starSpace(stars, size)) {
        landings.forEachIndexed { star, landing ->
            val center = starCenter(star)
            val landed = landing.value
            drawStar(center, StarLook(isGolden = false), outline)
            if (landed > 0) {
                scale(EaseOutBack.transform(landed), pivot = center) {
                    drawStar(center, StarLook(isGolden = true), outline)
                }
            }
        }
    }
}

// How far a star has come: 1 once it is golden.
@Composable
private fun starLanding(star: Int, stars: Int, before: Int): Animatable<Float, *> {
    val isGolden = star < stars
    val landing = remember(star) { Animatable(if (star < before) 1f else 0f) }
    LaunchedEffect(isGolden) {
        if (isGolden && landing.value < 1f && ValueAnimator.areAnimatorsEnabled()) {
            val turn = star - before + 1
            landing.animateTo(1f, tween(STAR_MS, delayMillis = STAR_AFTER_MS * turn, easing = LinearEasing))
        } else {
            landing.snapTo(if (isGolden) 1f else 0f)
        }
    }
    return landing
}

@Composable
private fun Modifier.starSpace(stars: Int, size: Dp): Modifier {
    val description = stringResource(R.string.campaign_stars, stars, MAX_STARS)
    return size(width = size * MAX_STARS, height = size).semantics {
        contentDescription = description
        role = Role.Image
    }
}

private fun DrawScope.starCenter(star: Int) = Offset(x = size.height * (star + HALF), y = size.height / 2)

/** One star, as a sign for all of them. */
@Composable
internal fun GoldenStar(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawStar(this.size.center(), StarLook(isGolden = true), Ink) }
}

/** An empty star that is there to earn. In another [outline] than ink, as on a dark panel, it stays hollow. */
@Composable
internal fun WantedStar(size: Dp, modifier: Modifier = Modifier, outline: Color = Ink) {
    val look = StarLook(isGolden = false, isWanted = outline == Ink)
    Canvas(modifier.size(size)) { drawStar(this.size.center(), look, outline) }
}

/** The stars on a small sign, for places where a picture lies behind them. */
@Composable
internal fun StarSign(stars: Int, size: Dp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        // On a picture, which keeps its colours in the dark theme.
        color = Color.White,
        border = BorderStroke(1.4.dp, Ink),
    ) {
        StarRow(
            stars = stars,
            size = size,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp),
            outline = Ink,
        )
    }
}

private fun Size.center() = Offset(x = width / 2, y = height / 2)

private data class StarLook(val isGolden: Boolean, val isWanted: Boolean = false)

private fun DrawScope.drawStar(center: Offset, look: StarLook, outline: Color) {
    val star = polygon(starCorners(center, radius = size.height / 2 * STAR_SHARE))
    val pen = Stroke(width = size.height * STAR_PEN, join = StrokeJoin.Round)
    val isClear = look.isGolden || look.isWanted
    if (isClear) drawPath(star, if (look.isGolden) Senf else WantedFill)
    drawPath(star, if (isClear) outline else outline.copy(alpha = EMPTY_ALPHA), style = pen)
}

private const val STAR_AFTER_MS = 450
private const val STAR_MS = 420

private const val HALF = .5f
private const val STAR_SHARE = .88f
private const val STAR_PEN = .075f
private const val EMPTY_ALPHA = .5f
private val WantedFill = Color(0xFFFFF6DC)
