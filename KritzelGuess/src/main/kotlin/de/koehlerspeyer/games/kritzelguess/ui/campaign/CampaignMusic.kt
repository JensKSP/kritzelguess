/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.LocalJourneySounds

/** Each stop's own loop. */
internal val StopMusic =
    mapOf(
        "farm" to R.raw.journey_farm,
        "village" to R.raw.journey_village,
        "clothes" to R.raw.journey_clothes,
        "forest" to R.raw.journey_forest,
        "lake" to R.raw.journey_lake,
        "castle" to R.raw.journey_castle,
    )

/**
 * Plays a stop's music in its picture and on the paper for it. The map keeps the menu's music. A success and the end of
 * the time play the games' own melodies once, also when Android recreates the screen meanwhile.
 */
@Composable
internal fun JourneyMusicEffect(state: CampaignUiState) {
    val sounds = LocalJourneySounds.current
    val loop = state.screen.musicStopId?.let(StopMusic::get)
    LaunchedEffect(sounds.setLoop, loop) { sounds.setLoop(loop) }
    val result = state.result
    var announced by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(sounds.announce, result) {
        if (result?.key != announced) sounds.announce(result?.outcome)
        announced = result?.key
    }
    DisposableEffect(sounds) {
        onDispose {
            sounds.announce(null)
            sounds.setLoop(null)
        }
    }
}

/** How a drawing has ended. The [key] tells one end from the next. */
internal data class JourneyResult(val outcome: RoundOutcome, val key: String)

/** What the journey announces, or null while the player draws or looks around. */
internal val CampaignUiState.result: JourneyResult?
    get() = celebration?.let { JourneyResult(RoundOutcome.RECOGNIZED, key = "stop:${it.stop.id}") } ?: attempt?.result

private val CampaignAttempt.result: JourneyResult?
    get() =
        when {
            isSuccessShown -> JourneyResult(RoundOutcome.RECOGNIZED, key = "round:${round.roundId}")
            isTimeUpShown -> JourneyResult(RoundOutcome.TIMED_OUT, key = "time:${round.roundId}")
            else -> null
        }

/** The stop that a screen belongs to, if it belongs to one. */
internal val CampaignScreen.musicStopId: String?
    get() =
        when (this) {
            CampaignScreen.Map -> null
            is CampaignScreen.Scene -> stopId
            is CampaignScreen.Drawing -> stopOf(placeId)
        }

private fun stopOf(placeId: String) = CampaignRoute.place(placeId)?.let { CampaignRoute.stopOf(it).id }
