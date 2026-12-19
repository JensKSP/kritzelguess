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

/** What shows at a place: the player's [strokes], or the shape of the missing object while they are null. */
internal data class CampaignSceneContent(
    val place: CampaignPlace,
    val strokes: List<Stroke>?,
    val isHighlighted: Boolean,
)

/**
 * The places that show in a stop's picture. Those of later stages stay hidden, so the picture looks finished after
 * every stage. A [preview] counts as drawn.
 */
internal fun visiblePlaces(
    stop: CampaignStop,
    progress: CampaignProgress,
    preview: CampaignPreview?,
    highlightedPlaceId: String?,
): List<CampaignSceneContent> {
    val openStages = progress.openStages(stop)
    val previews = listOfNotNull(preview).associate { it.place.id to it.drawing }
    return stop.places
        .filter { it.stage in openStages || it.id in previews }
        .map { place ->
            val drawing = previews[place.id] ?: progress.placed[place.id]
            CampaignSceneContent(
                place = place,
                strokes = drawing?.strokes,
                isHighlighted = place.id == highlightedPlaceId,
            )
        }
}
