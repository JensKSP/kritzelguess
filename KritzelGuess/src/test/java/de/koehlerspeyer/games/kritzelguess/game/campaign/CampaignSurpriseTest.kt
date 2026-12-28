/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignSurpriseTest {
    private val farm = CampaignRoute.farm

    @Test
    fun everyPictureHasOneSurprise() {
        CampaignRoute.stops.forEach { stop ->
            val surprise = checkNotNull(stop.surprise) { stop.id }
            val place = stop.places.single { it.id == surprise.placeId }
            assertEquals("The game proposes the drawing for it", place.promptId, surprise.promptId)
        }
    }

    @Test
    fun drawingForItBringsIt() {
        assertTrue(landed(COW, filled(COW)).isSurpriseDue)
        assertTrue("Also when it is drawn anew", landed(COW, ALMOST_DONE).isSurpriseDue)
        assertFalse("Nothing has just arrived", CampaignUiState(progress = filled(COW)).isSurpriseDue)
    }

    @Test
    fun otherDrawingsBringNothing() {
        val sheep = COW.atLevel(DrawingDifficulty.EASY)
        assertFalse(landed(sheep, filled(sheep)).isSurpriseDue)
        assertFalse(landed(PIG, filled(COW, PIG)).isSurpriseDue)
        // The hidden extra has nothing to do with it.
        val ladder = checkNotNull(farm.hidden)
        assertFalse(landed(ladder, filled(COW, ladder)).isSurpriseDue)
    }

    @Test
    fun nobodyMissesIt() {
        val sheep = COW.atLevel(DrawingDifficulty.EASY)
        val end = CampaignCelebration(farm)
        val withoutCow = filled(*(farm.places - COW + sheep).toTypedArray())
        assertTrue(landed(WHEELBARROW, withoutCow).copy(celebration = end).isSurpriseDue)
        // Whoever has seen it does not wait for it again.
        val withCow = filled(*farm.places.toTypedArray())
        assertFalse(landed(WHEELBARROW, withCow).copy(celebration = end).isSurpriseDue)
        assertTrue(landed(COW, withCow).copy(celebration = end).isSurpriseDue)
    }

    private fun landed(place: CampaignPlace, progress: CampaignProgress) =
        CampaignUiState(progress = progress, screen = FARM_SCENE, landedPlaceId = place.id)
}
