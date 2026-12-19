/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.DAY_MS
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.isOpen
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.game.campaign.starsToTravel
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A drawing's three stars, with the first [stars] of them golden. */
@Composable
internal fun StarRow(
    stars: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    description: String = stringResource(R.string.campaign_stars, stars, MAX_STARS),
) {
    val outline = LocalDoodlePalette.current.outline
    Canvas(
        modifier.size(width = size * MAX_STARS, height = size).semantics {
            contentDescription = description
            role = Role.Image
        },
    ) {
        repeat(MAX_STARS) { index ->
            val center = Offset(x = this.size.height * (index + HALF), y = this.size.height / 2)
            drawStar(center = center, isGolden = index < stars, outline = outline)
        }
    }
}

/** They jump up as soon as the robot knows the drawing, or simply show when the system turns animations off. */
@Composable
internal fun EarnedStars(attempt: CampaignAttempt, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(attempt.isSuccessShown) {
        if (attempt.isSuccessShown && ValueAnimator.areAnimatorsEnabled()) {
            scale.snapTo(STARS_START_SCALE)
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }
    StarRow(
        stars = attempt.stars,
        size = EarnedStarSize,
        modifier = modifier.scale(scale.value).testTag("journey_earned_stars"),
    )
}

/** The stars on a small sign, for places where a picture lies behind them. */
@Composable
internal fun StarSign(stars: Int, size: Dp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(1.dp),
    ) {
        StarRow(stars, size, Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
    }
}

/** How far the stars of [stop] bring the player: to the next stop, or to all of its stars once that is open. */
@Composable
internal fun StarGoal(stop: CampaignStop, progress: CampaignProgress, modifier: Modifier = Modifier) {
    val next = CampaignRoute.stops.getOrNull(CampaignRoute.stops.indexOf(stop) + 1)?.takeIf { !progress.isOpen(it) }
    val goal = if (next == null) stop.maxStars else stop.starsToTravel
    val stars = progress.stars(stop)
    val text = if (next == null) R.string.campaign_stars else R.string.campaign_stars_needed
    val description = stringResource(text, stars, goal)
    val outline = LocalDoodlePalette.current.outline
    Surface(
        modifier = modifier.testTag("journey_star_goal").clearAndSetSemantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(1.5.dp),
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = if (next == null) 12.dp else 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Canvas(Modifier.size(GoalSize)) { drawStar(size.center(), isGolden = true, outline = outline) }
            Text("$stars/$goal", style = MaterialTheme.typography.titleMedium)
            if (next != null) StopPicture(next.id, Modifier.size(GoalSize))
        }
    }
}

/** The sun on its way across the day. At the end of it the moon shows instead. */
@Composable
internal fun DaylightBar(usedMs: Long, modifier: Modifier = Modifier) {
    val used = usedMs.toFloat() / DAY_MS
    val description = stringResource(R.string.campaign_daylight)
    val outline = LocalDoodlePalette.current.outline
    Canvas(
        modifier.height(BarHeight).testTag("journey_daylight").semantics {
            contentDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(current = 1 - used, range = 0f..1f)
        },
    ) {
        val pen = BarPen.toPx()
        val track = Rect(Offset.Zero, size).deflate(pen / 2)
        val corner = CornerRadius(track.height / 2)
        val sky = if (used < 1) Brush.horizontalGradient(colorStops = DayColors) else SolidColor(NightSky)
        drawRoundRect(brush = sky, topLeft = track.topLeft, size = track.size, cornerRadius = corner)
        drawRoundRect(
            color = outline,
            topLeft = track.topLeft,
            size = track.size,
            cornerRadius = corner,
            style = Stroke(pen),
        )
        val radius = track.height / 2 - pen
        val start = track.left + track.height / 2
        val center = Offset(x = start + (track.width - track.height) * used, y = track.center.y)
        if (used < 1) drawCircle(color = Senf, radius = radius, center = center) else drawMoon(center, radius)
    }
}

internal fun DrawScope.drawMoon(center: Offset, radius: Float) {
    val full = Path().apply { addOval(Rect(center, radius)) }
    val shadow = Path().apply { addOval(Rect(center + Offset(x = radius * .55f, y = -radius * .25f), radius * .9f)) }
    drawPath(Path.combine(operation = PathOperation.Difference, path1 = full, path2 = shadow), Butter)
}

private fun Size.center() = Offset(x = width / 2, y = height / 2)

private fun DrawScope.drawStar(center: Offset, isGolden: Boolean, outline: Color) {
    val radius = size.height / 2 * STAR_SHARE
    val star =
        polygon(
            List(STAR_POINTS * 2) { index ->
                val reach = if (index % 2 == 0) radius else radius * STAR_WAIST
                val angle = (index * PI / STAR_POINTS - PI / 2).toFloat()
                Offset(x = center.x + reach * cos(angle), y = center.y + reach * sin(angle))
            },
        )
    val pen = Stroke(width = size.height * STAR_PEN, join = StrokeJoin.Round)
    if (isGolden) drawPath(star, Senf)
    drawPath(star, if (isGolden) outline else outline.copy(alpha = EMPTY_ALPHA), style = pen)
}

private val EarnedStarSize = 32.dp
private const val STARS_START_SCALE = .4f
private val GoalSize = 24.dp
private val BarHeight = 18.dp
private val BarPen = 1.5.dp

// Bright for almost half of the way, then dusk and night.
private val DayColors = arrayOf(0f to DaySky, .45f to DaySky, .85f to EveningSky, 1f to NightSky)

private const val HALF = .5f
private const val STAR_POINTS = 5
private const val STAR_SHARE = .88f
private const val STAR_WAIST = .48f
private const val STAR_PEN = .075f
private const val EMPTY_ALPHA = .4f
