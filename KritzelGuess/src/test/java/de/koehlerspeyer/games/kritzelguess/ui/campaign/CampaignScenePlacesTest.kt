/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.RABBIT
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CampaignScenePlacesTest {
    private val places = CampaignRoute.farm.places

    @Test
    fun everyGapShows() {
        for (drawn in 0..places.size) {
            val shown = shown(drawn)
            assertEquals("after $drawn drawings", places, shown.map { it.place })
            assertEquals("after $drawn drawings", drawn, shown.count { it.strokes != null })
        }
    }

    @Test
    fun newDrawingLandsAndNextGapWaits() {
        val shown = shown(drawn = 2, landedPlaceId = places[1].id, highlightedPlaceId = places[2].id)
        assertEquals(listOf(places[1]), shown.filter { it.isLanding }.map { it.place })
        assertNull(shown[2].strokes)
        assertEquals(listOf(places[2]), shown.filter { it.isHighlighted }.map { it.place })
    }

    @Test
    fun unfinishedDrawingShows() {
        val started = places[2]
        val sketch = UnfinishedDrawing(started.promptId, drawing(started.promptId, x = 300f).strokes)
        val shown = shown(progress(drawn = 1).copy(unfinished = mapOf(started.id to sketch)))
        assertSame(sketch.strokes, shown[2].strokes)
        assertEquals(listOf(started), shown.filter { it.isUnfinished }.map { it.place })
    }

    @Test
    fun everyDrawingShowsAsItself() {
        val (bed, sty, roof) = places
        val goat = sty.atLevel(DrawingDifficulty.HARD)
        val progress =
            CampaignProgress(
                placed = mapOf(bed.id to drawing(RABBIT.promptId, x = 100f)),
                unfinished = mapOf(sty.id to UnfinishedDrawing(goat.promptId, line(100f))),
                level = DrawingDifficulty.EASY,
            )
        // The last level shapes only the gaps that are still open.
        val expected = listOf(RABBIT, goat, roof.atLevel(DrawingDifficulty.EASY))
        assertEquals(expected, shown(progress).take(3).map { it.place })
        assertEquals("cat", expected.last().promptId)
    }

    @Test
    fun hiddenExtraShowsOnceItIsDrawn() {
        val ladder = checkNotNull(CampaignRoute.farm.hidden)
        val found = progress(drawn = 1).run { copy(placed = placed + (ladder.id to drawing("ladder", x = 100f))) }
        assertEquals(places + ladder, shown(found).map { it.place })
        val sketch = UnfinishedDrawing("ladder", drawing("ladder", x = 300f).strokes)
        val begun = shown(CampaignProgress(unfinished = mapOf(ladder.id to sketch))).last()
        assertEquals(ladder to true, begun.place to begun.isUnfinished)
    }

    @Test
    fun starsAndClosedPlacesShow() {
        val drawn = places.first()
        val progress = CampaignProgress(placed = mapOf(drawn.id to drawing(drawn.promptId, x = 100f).copy(stars = 3)))
        val closed = places.drop(1).map { it.id }.toSet()
        val shown =
            CampaignPicture(stop = CampaignRoute.farm, progress = progress, closedPlaceIds = closed).visiblePlaces()
        assertEquals(listOf(3, 0, 0, 0, 0, 0), shown.map { it.stars })
        assertEquals(listOf(drawn), shown.filter { it.isEnabled }.map { it.place })
    }

    @Test
    fun placedDrawingStaysInARedraw() {
        val placed = places.first()
        val redraw = UnfinishedDrawing(placed.promptId, drawing(placed.promptId, x = 300f).strokes)
        val progress = progress(drawn = 1)
        val shown = shown(progress.copy(unfinished = mapOf(placed.id to redraw))).first()
        assertSame(progress.placed.getValue(placed.id).strokes, shown.strokes)
        assertFalse(shown.isUnfinished)
    }

    private fun shown(progress: CampaignProgress) =
        CampaignPicture(stop = CampaignRoute.farm, progress = progress).visiblePlaces()

    private fun shown(drawn: Int, landedPlaceId: String? = null, highlightedPlaceId: String? = null) =
        CampaignPicture(
                stop = CampaignRoute.farm,
                progress = progress(drawn),
                landedPlaceId = landedPlaceId,
                highlightedPlaceId = highlightedPlaceId,
            )
            .visiblePlaces()

    private fun progress(drawn: Int) =
        CampaignProgress(placed = places.take(drawn).associate { it.id to drawing(it.promptId, x = 100f) })

    private fun line(x: Float) =
        listOf(Stroke(points = listOf(StrokePoint(x = x, y = 100f, timestampMs = 0)), width = 24f))

    private fun drawing(promptId: String, x: Float) =
        PlacedDrawing(promptId = promptId, strokes = line(x), outcome = PlacementOutcome.Guessed)
}
