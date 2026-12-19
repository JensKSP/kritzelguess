/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.ui.LocalJourneyLoop

/** Each stop's own loop. A stop needs one as soon as it can be played. */
internal val StopMusic = mapOf(CampaignRoute.farm.id to R.raw.journey_farm)

/** Plays a stop's music in its picture and on the paper for it. The map and the passport keep the menu's music. */
@Composable
internal fun JourneyMusicEffect(screen: CampaignScreen) {
    val play = LocalJourneyLoop.current
    val loop = screen.musicStopId?.let(StopMusic::get)
    LaunchedEffect(play, loop) { play(loop) }
    DisposableEffect(play) { onDispose { play(null) } }
}

/** The stop that a screen belongs to, if it belongs to one. */
internal val CampaignScreen.musicStopId: String?
    get() =
        when (this) {
            CampaignScreen.Map,
            CampaignScreen.Passport -> null
            is CampaignScreen.Scene -> stopId
            is CampaignScreen.Drawing -> stopOf(placeId)
            is CampaignScreen.Preview -> stopOf(placeId)
        }

private fun stopOf(placeId: String) = CampaignRoute.place(placeId)?.let { CampaignRoute.stopOf(it).id }
