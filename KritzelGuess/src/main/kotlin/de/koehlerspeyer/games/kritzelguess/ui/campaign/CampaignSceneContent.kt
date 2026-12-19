/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPreview
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.openStages

/**
 * What a stop's picture shows. A [preview] takes its place as if it had been accepted, and [highlightedPlaceId] stands
 * out. Those in [closedPlaceIds] show but cannot be opened now.
 */
internal data class CampaignPicture(
    val stop: CampaignStop,
    val progress: CampaignProgress,
    val preview: CampaignPreview? = null,
    val highlightedPlaceId: String? = null,
    val closedPlaceIds: Set<String> = emptySet(),
)

/**
 * What shows at a place: the player's [strokes], or the shape of the missing object while they are null. A drawing that
 * was left halfway [isUnfinished].
 */
internal data class CampaignSceneContent(
    val place: CampaignPlace,
    val strokes: List<Stroke>?,
    val isHighlighted: Boolean,
    val isUnfinished: Boolean = false,
    val isEnabled: Boolean = true,
)

/**
 * The places that show in a stop's picture. Those of later stages stay hidden, so the picture looks finished after
 * every stage. A preview counts as drawn.
 */
internal fun CampaignPicture.visiblePlaces(): List<CampaignSceneContent> {
    val openStages = progress.openStages(stop)
    val previews = listOfNotNull(preview).associate { it.place.id to it.drawing }
    return stop.places
        .filter { it.stage in openStages || it.id in previews }
        .map { place ->
            val drawing = previews[place.id] ?: progress.placed[place.id]
            // A drawing that was left halfway shows as well. Back on the paper would otherwise seem to delete it.
            val unfinished = if (drawing == null) progress.unfinished[place.id] else null
            CampaignSceneContent(
                place = place,
                strokes = drawing?.strokes ?: unfinished?.strokes,
                isHighlighted = place.id == highlightedPlaceId,
                isUnfinished = unfinished != null,
                isEnabled = place.id !in closedPlaceIds,
            )
        }
}
