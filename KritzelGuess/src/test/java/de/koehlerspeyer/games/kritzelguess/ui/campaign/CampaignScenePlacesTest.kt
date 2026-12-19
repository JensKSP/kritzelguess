/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPreview
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CampaignScenePlacesTest {
    private val places = CampaignRoute.farm.places

    @Test
    fun placesAppearWithTheirStage() {
        listOf(0 to 3, 2 to 3, 3 to 6, 5 to 6, 6 to 9, 9 to 9).forEach { (drawn, visible) ->
            val shown = shown(drawn)
            assertEquals("after $drawn drawings", places.take(visible), shown.map { it.place })
            assertEquals("after $drawn drawings", drawn, shown.count { it.strokes != null })
        }
    }

    @Test
    fun previewReplacesSavedDrawing() {
        val preview = CampaignPreview(places[1], drawing(places[1].promptId, x = 700f))
        val shown = shown(drawn = 2, preview = preview, highlightedPlaceId = places[2].id)
        assertSame(preview.drawing.strokes, shown[1].strokes)
        assertNull(shown[2].strokes)
        assertEquals(listOf(false, false, true), shown.map { it.isHighlighted })
    }

    @Test
    fun unfinishedDrawingShows() {
        val started = places[2]
        val sketch = UnfinishedDrawing(started.promptId, drawing(started.promptId, x = 300f).strokes)
        val shown = shown(progress(drawn = 1).copy(unfinished = mapOf(started.id to sketch)))
        assertSame(sketch.strokes, shown[2].strokes)
        assertEquals(listOf(false, false, true), shown.map { it.isUnfinished })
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

    private fun shown(drawn: Int, preview: CampaignPreview? = null, highlightedPlaceId: String? = null) =
        CampaignPicture(
                stop = CampaignRoute.farm,
                progress = progress(drawn),
                preview = preview,
                highlightedPlaceId = highlightedPlaceId,
            )
            .visiblePlaces()

    private fun progress(drawn: Int) =
        CampaignProgress(placed = places.take(drawn).associate { it.id to drawing(it.promptId, x = 100f) })

    private fun drawing(promptId: String, x: Float) =
        PlacedDrawing(
            promptId = promptId,
            strokes = listOf(Stroke(points = listOf(StrokePoint(x = x, y = 100f, timestampMs = 0)), width = 24f)),
            outcome = PlacementOutcome.Guessed,
        )
}
