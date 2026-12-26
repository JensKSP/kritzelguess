/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.unit.IntSize
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The robot asks for the first stage with empty places and highlights one of them. */
class CampaignNextPlaceTest {
    private val farm = CampaignRoute.farm

    @Test
    fun requestFollowsTheFirstGap() {
        assertEquals(CampaignStage.Discover, CampaignProgress().currentStage(farm))
        assertEquals(farm.places[0], CampaignProgress().nextPlace(farm))
        val second = progress(finished = 1)
        assertEquals(farm.places[1], second.nextPlace(farm))
        assertEquals(CampaignStage.Explore, progress(finished = 3).currentStage(farm))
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
        val all = progress(finished = farm.places.size)
        assertNull(all.currentStage(farm))
        assertNull(all.nextPlace(farm))
    }

    @Test
    fun stopsStayApartOnTheMap() {
        val tall = PathShape(count = 6, isWide = false)
        // Two stops in the same column are one gap apart at the height the path asks for.
        val height = tall.height(stopHeight = 200, gap = 10)
        val corners =
            tall.corners(
                area = IntSize(width = 400, height = height),
                stop = IntSize(width = 195, height = 200),
            )
        assertEquals(height - 200, corners.first().y)
        assertEquals(0, corners.last().y)
        corners.zip(corners.drop(2)).forEach { (lower, upper) -> assertEquals(lower.y - 210, upper.y) }
    }

    private fun progress(finished: Int) =
        CampaignProgress(
            placed =
                farm.places.take(finished).associate {
                    it.id to PlacedDrawing(it.promptId, strokes = emptyList(), outcome = PlacementOutcome.Guessed)
                },
        )
}
