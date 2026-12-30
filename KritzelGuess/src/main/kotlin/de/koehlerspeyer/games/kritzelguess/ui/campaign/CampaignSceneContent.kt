/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.WindowInsets
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.chosen
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars

/**
 * What a stop's picture shows. [highlightedPlaceId] stands out, and the drawing at [landedPlaceId] has just arrived.
 * Those in [closedPlaceIds] show but cannot be opened now.
 */
internal data class CampaignPicture(
    val stop: CampaignStop,
    val progress: CampaignProgress,
    val highlightedPlaceId: String? = null,
    val landedPlaceId: String? = null,
    val closedPlaceIds: Set<String> = emptySet(),
)

/**
 * What shows at a place: the player's [strokes], or the shape of the missing object while they are null. A drawing that
 * was left halfway [isUnfinished], and one that has just arrived [isLanding].
 */
internal data class CampaignSceneContent(
    val place: CampaignPlace,
    val strokes: List<Stroke>?,
    val isHighlighted: Boolean,
    val isUnfinished: Boolean = false,
    val isLanding: Boolean = false,
    val isEnabled: Boolean = true,
    val stars: Int = 0,
)

/**
 * Everything in a stop's picture, drawn or still missing. What is missing is what the game proposes to draw. The hidden
 * extra shows only once it is drawn.
 */
internal fun CampaignPicture.visiblePlaces(): List<CampaignSceneContent> =
    stop.places.map(::contentOf) + listOfNotNull(stop.hidden).map(::contentOf).filter { it.strokes != null }

private fun CampaignPicture.contentOf(place: CampaignPlace): CampaignSceneContent {
    val drawing = progress.placed[place.id]
    // A drawing that was left halfway shows as well. Back on the paper would otherwise seem to delete it.
    val unfinished = if (drawing == null) progress.unfinished[place.id] else null
    return CampaignSceneContent(
        place = progress.chosen(place, drawing?.promptId ?: unfinished?.promptId, unfinished?.level),
        strokes = drawing?.strokes ?: unfinished?.strokes,
        isHighlighted = place.id == highlightedPlaceId,
        isUnfinished = unfinished != null,
        isLanding = place.id == landedPlaceId,
        isEnabled = place.id !in closedPlaceIds,
        stars = progress.stars(place),
    )
}

/** What makes a picture more than something to look at. */
internal data class ScenePlay(
    /** What the robot says about the picture. */
    val robotWords: String,
    /** Keeps everything but the land away from the camera. */
    val insets: WindowInsets,
    /** What happens in the picture right now without being announced. */
    val surprise: SurpriseRun? = null,
    val onPlace: (String) -> Unit,
)
