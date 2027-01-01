/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CampaignMusicTest {
    @Test
    fun stopsHaveTheirOwnMusic() {
        assertEquals(CampaignRoute.stops.map { it.id }.toSet(), StopMusic.keys)
        assertEquals("Two stops share a loop", StopMusic.size, StopMusic.values.toSet().size)
    }

    @Test
    fun musicStaysOnThePaper() {
        val farm = CampaignRoute.farm
        val place = farm.places.first().id
        listOf(CampaignScreen.Scene(farm.id), CampaignScreen.Drawing(place)).forEach {
            assertEquals("$it", farm.id, it.musicStopId)
        }
        listOf(CampaignScreen.Map, CampaignScreen.Drawing("unknown")).forEach {
            assertNull("$it", it.musicStopId)
        }
    }

    @Test
    fun everyEndIsAnnouncedOnce() {
        val round = GameState(roundId = 7)
        val drawing = CampaignUiState(attempt = CampaignAttempt(CampaignRoute.farm.places.first(), round))
        assertNull(drawing.result)
        val late = drawing.copy(attempt = drawing.attempt?.copy(isTimeUp = true, isTimeUpShown = true))
        val guessed = drawing.copy(attempt = drawing.attempt?.copy(guessedStrokes = 1, isSuccessShown = true))
        val next = guessed.copy(attempt = guessed.attempt?.copy(round = round.copy(roundId = 8)))
        // The finished stop comes right after the guess of its last picture and is a success of its own.
        val finished = guessed.copy(celebration = CampaignCelebration(CampaignRoute.farm))
        val ends = listOf(late, guessed, next, finished).map { checkNotNull(it.result) }
        assertEquals(listOf(RoundOutcome.TIMED_OUT) + List(3) { RoundOutcome.RECOGNIZED }, ends.map { it.outcome })
        assertEquals(ends.size, ends.map { it.key }.toSet().size)
        // Whoever draws on has heard it.
        assertNull(drawing.copy(attempt = drawing.attempt?.copy(guessedStrokes = 1)).result)
        assertNull(drawing.copy(attempt = drawing.attempt?.copy(isTimeUp = true)).result)
    }
}
