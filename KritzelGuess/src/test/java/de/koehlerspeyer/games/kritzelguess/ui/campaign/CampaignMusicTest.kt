/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CampaignMusicTest {
    @Test
    fun playableStopsHaveOwnMusic() {
        val playable = CampaignRoute.stops.filter { it.isPlayable }.map { it.id }.toSet()
        assertEquals(playable, StopMusic.keys)
        assertEquals("Two stops share a loop", StopMusic.size, StopMusic.values.toSet().size)
    }

    @Test
    fun musicStaysOnThePaper() {
        val farm = CampaignRoute.farm
        val place = farm.places.first().id
        listOf(CampaignScreen.Scene(farm.id), CampaignScreen.Drawing(place), CampaignScreen.Preview(place)).forEach {
            assertEquals("$it", farm.id, it.musicStopId)
        }
        listOf(CampaignScreen.Map, CampaignScreen.Passport, CampaignScreen.Drawing("unknown")).forEach {
            assertNull("$it", it.musicStopId)
        }
    }
}
