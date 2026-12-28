/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

/**
 * A friendly happening in a stop's picture that nothing announces. It comes by itself once the player has put the
 * drawing [promptId] into the picture at [placeId].
 */
internal data class CampaignSurprise(val placeId: String, val promptId: String)

/**
 * The drawing that has just come into the picture brings its stop's surprise. A picture that gets full without the
 * drawing for it brings it at the end, so nobody misses it.
 */
internal val CampaignUiState.isSurpriseDue: Boolean
    get() {
        val place = landedPlaceId?.let(CampaignRoute::place)
        val surprise = place?.run { CampaignRoute.stopOf(this).surprise } ?: return false
        val isDrawn = progress.placed[surprise.placeId]?.promptId == surprise.promptId
        return if (isDrawn) landedPlaceId == surprise.placeId else celebration != null
    }
