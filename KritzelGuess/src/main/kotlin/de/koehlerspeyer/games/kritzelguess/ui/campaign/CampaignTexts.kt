/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.isComplete

@Composable
internal fun stopName(stopId: String): String =
    stringResource(
        when (stopId) {
            "farm" -> R.string.campaign_stop_farm
            "village" -> R.string.campaign_stop_village
            "clothes" -> R.string.campaign_stop_clothes
            "forest" -> R.string.campaign_stop_forest
            "lake" -> R.string.campaign_stop_lake
            "castle" -> R.string.campaign_stop_castle
            else -> R.string.campaign_title
        },
    )

/** What the robot says at a stop. The lines fit every place. */
internal enum class StopLine(@param:StringRes val text: Int) {
    Draw(R.string.campaign_draw),

    /** The player left the last drawing before the robot knew it, so it is not in the picture yet. */
    NotGuessed(R.string.campaign_not_guessed),
    Finished(R.string.campaign_finished),
}

internal fun CampaignProgress.stopLine(stop: CampaignStop): StopLine {
    val last = unfinished[lastPlaceId]?.takeIf { stop.everyPlace.any { place -> place.id == lastPlaceId } }
    return when {
        last != null && last.guessedStrokes == null -> StopLine.NotGuessed
        isComplete(stop) -> StopLine.Finished
        else -> StopLine.Draw
    }
}

/** What to draw next. An unfinished drawing goes before the order of the route. */
internal fun CampaignProgress.nextPlace(stop: CampaignStop): CampaignPlace? {
    val missing = stop.places.filter { it.id !in placed }
    return missing.firstOrNull { it.id in unfinished } ?: missing.firstOrNull()
}
