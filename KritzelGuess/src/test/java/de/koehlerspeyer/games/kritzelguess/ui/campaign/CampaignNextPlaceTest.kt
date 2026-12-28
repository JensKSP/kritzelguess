/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.withUnfinished
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the robot says about the picture, and which empty place it highlights. */
class CampaignNextPlaceTest {
    private val farm = CampaignRoute.farm

    @Test
    fun firstGapIsNext() {
        assertEquals(farm.places[0], CampaignProgress().nextPlace(farm))
        val second = progress(finished = 1)
        assertEquals(farm.places[1], second.nextPlace(farm))
        assertEquals(farm.places[3], progress(finished = 3).nextPlace(farm))
    }

    @Test
    fun unfinishedDrawingGoesFirst() {
        val started = farm.places[2]
        val unfinished = mapOf(started.id to UnfinishedDrawing(started.promptId, strokes = emptyList()))
        assertEquals(started, progress(finished = 1).copy(unfinished = unfinished).nextPlace(farm))
        // A new version of a placed drawing does not push an empty place aside.
        val redrawn = farm.places[0]
        val redraw = mapOf(redrawn.id to UnfinishedDrawing(redrawn.promptId, strokes = emptyList()))
        assertEquals(farm.places[1], progress(finished = 1).copy(unfinished = redraw).nextPlace(farm))
    }

    @Test
    fun finishedPictureAsksForNothing() {
        for (stop in CampaignRoute.stops) {
            val all = progress(stop.places)
            assertEquals(StopLine.Finished, all.stopLine(stop))
            assertNull(all.nextPlace(stop))
        }
    }

    @Test
    fun robotAsksForMoreInk() {
        assertEquals(StopLine.Draw, CampaignProgress().stopLine(farm))
        // The player left before the robot had an idea.
        val owl = farm.places[2]
        val sketch = UnfinishedDrawing(owl.promptId, strokes = emptyList())
        val left = progress(finished = 1).withUnfinished(owl, sketch)
        assertEquals(StopLine.NotGuessed, left.stopLine(farm))
        assertEquals(StopLine.Draw, left.withUnfinished(owl, sketch.copy(guessedStrokes = 3)).stopLine(farm))
        assertEquals(StopLine.Draw, left.withUnfinished(owl, null).stopLine(farm))
    }

    private fun progress(finished: Int) = progress(farm.places.take(finished))

    private fun progress(places: List<CampaignPlace>) =
        CampaignProgress(
            placed =
                places.associate {
                    it.id to PlacedDrawing(it.promptId, strokes = emptyList(), outcome = PlacementOutcome.Guessed)
                },
        )
}
