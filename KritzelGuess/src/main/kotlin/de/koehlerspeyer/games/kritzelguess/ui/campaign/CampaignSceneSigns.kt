/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import de.koehlerspeyer.games.kritzelguess.game.campaign.picturesIn
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import kotlin.math.roundToInt

// What the pictures say instead of words: the stars of a drawing, a pencil for a missing one and the robot.

/**
 * The sign below a place: the stars of its drawing, or a pencil while there is none. It opens the place as well. The
 * place itself tells screen readers all of it.
 */
@Composable
internal fun PlaceSign(content: CampaignSceneContent, layout: SceneLayout, onClick: () -> Unit) {
    val middle = layout.sign(content.place.id) ?: return
    val unit = with(LocalDensity.current) { layout.unit.toDp() }
    val tap =
        if (content.isEnabled) {
            Modifier.pointerInput(onClick) { detectTapGestures { onClick() } }
        } else {
            Modifier
        }
    Box(
        Modifier.zIndex(SIGNS * layout.size.height)
            .centeredOn(middle)
            .clearAndSetSemantics {}
            .then(tap)
            .sizeIn(minWidth = 48.dp, minHeight = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (content.strokes == null || content.isUnfinished) {
            val size = (unit * PENCIL).coerceIn(minimumValue = SmallestPencil, maximumValue = LargestPencil)
            PencilMark(
                size = if (content.isHighlighted) size else size * QUIET_PENCIL,
                isNext = content.isHighlighted && content.isEnabled,
                modifier = Modifier.alpha(if (content.isEnabled) 1f else DISABLED_ALPHA),
            )
        } else {
            StarSign(content.stars, (unit * STAR).coerceIn(minimumValue = SmallestStar, maximumValue = LargestStar))
        }
    }
}

/** A round pencil button. The one for what comes [isNext] is blue and larger. */
@Composable
internal fun PencilMark(size: Dp, isNext: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(size).comicShadow(CircleShape, Ink, offset = size * PENCIL_SHADOW),
        shape = CircleShape,
        color = if (isNext) PencilBlue else Color.White,
        contentColor = if (isNext) Color.White else Ink,
        border = BorderStroke(1.6.dp, Ink),
    ) {
        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.padding(size * PENCIL_MARGIN))
    }
}

/** The robot stands beside what comes next. Screen readers hear its [words]. It answers whoever touches it. */
@Composable
internal fun WaitingRobot(layout: SceneLayout, placeId: String?, words: String) {
    val height = with(LocalDensity.current) { (layout.unit * ROBOT).toDp() }
    GreetingRobot(
        height = height,
        words = words,
        modifier =
            Modifier.zIndex(SIGNS * layout.size.height)
                .centeredOn(layout.guide(placeId) - Offset(x = 0f, y = layout.unit * ROBOT / 2)),
    )
}

/** How far the player has come at [stop]: a dot for each picture, and all the stars. */
@Composable
internal fun StopStatus(stop: CampaignStop, progress: CampaignProgress, scale: Float, modifier: Modifier = Modifier) {
    val pictures = progress.picturesIn(stop)
    val stars = progress.stars(stop)
    val description =
        stringResource(R.string.campaign_pictures, pictures, stop.places.size) +
            ", " +
            stringResource(R.string.campaign_stars, stars, stop.maxStars)
    Surface(
        modifier = modifier.testTag("journey_goal").clearAndSetSemantics { contentDescription = description },
        shape = CircleShape,
        color = Color.White,
        contentColor = Ink,
        border = BorderStroke(1.8.dp, Ink),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp * scale, vertical = 6.dp * scale),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp * scale))
            PictureDots(
                done = pictures,
                count = stop.places.size,
                modifier = Modifier.padding(start = 6.dp * scale),
                dot = 10.dp * scale,
            )
            GoldenStar(22.dp * scale, Modifier.padding(start = 8.dp * scale))
            val style = MaterialTheme.typography.titleMedium
            Text(
                text = "$stars/${stop.maxStars}",
                modifier = Modifier.padding(start = 4.dp * scale),
                style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
            )
        }
    }
}

@Composable
private fun PictureDots(done: Int, count: Int, modifier: Modifier, dot: Dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(dot * DOT_GAP)) {
        repeat(count) { index ->
            Canvas(Modifier.size(dot)) {
                val pen = 1.4.dp.toPx()
                val radius = (size.width - pen) / 2
                drawCircle(if (index < done) DoneGreen else Color.White, radius = radius)
                drawCircle(Ink, radius = radius, style = Stroke(pen))
            }
        }
    }
}

private fun Modifier.centeredOn(point: Offset) = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(width = content.width, height = content.height) {
        content.place(x = (point.x - content.width / 2f).roundToInt(), y = (point.y - content.height / 2f).roundToInt())
    }
}

/** In a picture that is smaller than this, in dp for one unit, there is no room for signs. */
internal const val SMALLEST_SIGNS = .6f

private val PencilBlue = Color(0xFF0B62AD)

// In front of the drawings, which are in the order of their feet.
private const val SIGNS = 1.5f

// In units of the scene.
private const val PENCIL = 38f
private const val STAR = 16f
private const val ROBOT = 54f

private const val DOT_GAP = .35f
private const val PENCIL_MARGIN = .2f
private const val PENCIL_SHADOW = .07f
private const val QUIET_PENCIL = .78f
private val SmallestPencil = 36.dp
private val LargestPencil = 56.dp
private val SmallestStar = 14.dp
private val LargestStar = 24.dp
