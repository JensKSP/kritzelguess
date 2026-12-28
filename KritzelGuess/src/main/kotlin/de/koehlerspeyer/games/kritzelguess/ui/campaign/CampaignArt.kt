/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.tally
import de.koehlerspeyer.games.kritzelguess.ui.BadgePin
import de.koehlerspeyer.games.kritzelguess.ui.ExpectedDoodle

/**
 * A stop's painted [picture] with the player's drawings in it. Places without a drawing show the shape of what is
 * missing. It fills [modifier], in a wide or a tall arrangement.
 */
@Composable
internal fun CampaignSceneView(
    picture: CampaignPicture,
    modifier: Modifier = Modifier,
    play: ScenePlay? = null,
) {
    val contents = remember(picture) { picture.visiblePlaces() }
    SceneWithPlaces(stop = picture.stop, contents = contents, modifier = modifier, play = play)
}

/** The small picture of a stop's topic on the map, such as a farmhouse or a castle. */
@Composable
internal fun StopPicture(stopId: String, modifier: Modifier = Modifier) {
    Canvas(modifier) { TopicPictures[stopId]?.drawOn(this) }
}

/** The hat pin that a stop's finished picture earns, or its dashed outline until then. */
@Composable
internal fun StopPin(stop: CampaignStop, progress: CampaignProgress, size: Dp, modifier: Modifier = Modifier) {
    val badge = StopBadges[stop.id] ?: return
    val standing =
        remember(badge, progress) {
            val reached = badge.progress(PlayerStats(journey = progress.tally()))
            BadgeStanding(
                badge = badge,
                level = badge.goals.count { it <= reached },
                progress = reached,
                isNew = false,
            )
        }
    // Something always lies behind the pin, so a missing one brings its own ground.
    val ground = if (standing.isEarned) Color.Transparent else MaterialTheme.colorScheme.surface
    BadgePin(standing, size, modifier.background(ground, CircleShape))
}

/** Each stop has its own pin. */
internal val StopBadges =
    mapOf(
        "farm" to Badge.JOURNEY_FARM,
        "village" to Badge.JOURNEY_VILLAGE,
        "clothes" to Badge.JOURNEY_CLOTHES,
        "forest" to Badge.JOURNEY_FOREST,
        "lake" to Badge.JOURNEY_LAKE,
        "castle" to Badge.JOURNEY_CASTLE,
    )

/** The filled shape of an object to draw, as in the gaps of a scene. */
@Composable
internal fun PromptShape(promptId: String, modifier: Modifier = Modifier) {
    val outline = rememberPromptOutline(promptId)
    Canvas(modifier) {
        outline?.let { drawGap(outline = it, room = Rect(offset = Offset.Zero, size = size), unit = 1.dp.toPx()) }
    }
}

/**
 * The example for a hidden drawing. The filled shape would show a ladder without rungs, and a clock and a button would
 * both be a disc.
 */
@Composable
internal fun ExtraPicture(promptId: String, size: Dp) =
    Box(Modifier.size(size).clearAndSetSemantics {}) {
        ExpectedDoodle(target = promptId, size = size, isCaptionShown = false)
    }
