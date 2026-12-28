/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignRulesTest {
    private val farm = CampaignRoute.farm
    private val village = checkNotNull(CampaignRoute.stop("village"))

    @Test
    fun everyPictureCounts() {
        var progress = CampaignProgress()
        farm.places.forEachIndexed { index, place ->
            assertEquals(place, progress.openPlace(place.id))
            assertFalse(progress.isComplete(farm) || progress.isOpen(village))
            val before = progress
            progress = progress.withPlaced(place, placed(place))
            assertEquals(index + 1, progress.picturesIn(farm))
            val celebrated = celebration(place = place, before = before, after = progress)
            assertEquals(CampaignCelebration(farm, opened = village).takeIf { place == WHEELBARROW }, celebrated)
        }
        assertTrue(progress.isComplete(farm))
        assertEquals(setOf("farm", "village"), progress.openedStops)
    }

    @Test
    fun levelsHaveEnoughPictures() {
        assertEquals(
            listOf("farm", "village", "clothes", "forest", "lake", "castle"),
            CampaignRoute.stops.map { it.id },
        )
        assertTrue(CampaignRoute.stops.all { it.places.size >= 5 })
    }

    @Test
    fun stopsOpenOneAfterTheOther() {
        var progress = CampaignProgress()
        CampaignRoute.stops.forEachIndexed { index, stop ->
            val before = progress
            assertEquals(stop, progress.openStop(stop.id))
            progress = stop.places.fold(progress) { drawn, place -> drawn.withPlaced(place, placed(place)) }
            val next = CampaignRoute.stops.getOrNull(index + 1)
            assertEquals(CampaignRoute.stops.take(index + 2).map { it.id }.toSet(), progress.openedStops)
            assertEquals(CampaignCelebration(stop, opened = next), celebration(stop.places.last(), before, progress))
        }
        assertTrue(CampaignRoute.stops.all { progress.isComplete(it) })
    }

    @Test
    fun orderIsFree() {
        val backwards = filled(*farm.places.reversed().toTypedArray())
        assertTrue(backwards.isOpen(village))
        // The first picture is the one missing here.
        val gap = filled(*farm.places.drop(1).toTypedArray())
        assertFalse(gap.isOpen(village))
        assertEquals(PUMPKIN, gap.openPlace(PUMPKIN.id))
    }

    @Test
    fun chosenDrawingsEarnNoStars() {
        val (guessed, chosen) =
            PlacementOutcome.entries.map { outcome ->
                farm.places.fold(CampaignProgress()) { progress, place ->
                    progress.withPlaced(place, placed(place, outcome))
                }
            }
        // They complete the picture and open the way all the same.
        assertEquals(12 to 0, guessed.stars(farm) to chosen.stars(farm))
        assertEquals(setOf("farm", "village"), chosen.openedStops)
    }

    @Test
    fun replacementAddsNothing() {
        val before = filled(PUMPKIN, PIG)
        val better = PlacedDrawing("pumpkin", listOf(line(7f)), PlacementOutcome.Chosen)
        val twice = before.withPlaced(PUMPKIN, better)
        assertEquals(2, twice.placed.size)
        // The new lines, but the stars earned before.
        assertEquals(better.copy(stars = 2), twice.placed[PUMPKIN.id])
        assertEquals(2, twice.picturesIn(farm))
        val full = ALMOST_DONE.withPlaced(WHEELBARROW, placed(WHEELBARROW))
        val redrawn = full.withPlaced(OWL, better.copy(promptId = "owl"))
        assertNull(celebration(place = OWL, before = full, after = redrawn))
        assertEquals(full.openedStops, redrawn.openedStops)
    }

    @Test
    fun placingDropsTheUnfinished() {
        val unfinished = UnfinishedDrawing("pig", listOf(line()))
        val progress =
            CampaignProgress()
                .withUnfinished(PIG, unfinished)
                .withUnfinished(PUMPKIN, unfinished.copy(promptId = "pumpkin"))
                .withPlaced(PUMPKIN, placed(PUMPKIN))
        assertEquals(setOf(PIG.id), progress.unfinished.keys)
        assertEquals("farm" to PUMPKIN.id, progress.lastStopId to progress.lastPlaceId)
        assertTrue(progress.withUnfinished(PIG, null).unfinished.isEmpty())
    }

    private fun stop(id: String) = CampaignStop(id, listOf(PUMPKIN.copy(id = "${id}_place")))

    @Test
    fun betterDrawingEarnsTheStar() {
        val full = ALMOST_DONE.withPlaced(WHEELBARROW, placed(WHEELBARROW, PlacementOutcome.Chosen))
        assertEquals(10, full.stars(farm))
        val better = full.withPlaced(WHEELBARROW, placed(WHEELBARROW))
        assertEquals(12, better.stars(farm))
        assertEquals(full.openedStops, better.openedStops)
        assertNull(celebration(place = WHEELBARROW, before = full, after = better))
    }

    @Test
    fun nothingIsDrawnTwice() {
        val all = CampaignRoute.stops.flatMap { it.everyPlace }
        val words = all.flatMap { place -> place.choices.map { it.promptId } }
        assertEquals("Six places with three words each and a hidden one", 6 * (6 * 3 + 1), words.size)
        listOf(all.map { it.id }, words).forEach { ids ->
            assertEquals(emptyList<String>(), ids.filter { id -> ids.count { it == id } > 1 })
        }
    }

    @Test
    fun everyPlaceKnowsItsStop() {
        CampaignRoute.stops.forEach { stop ->
            assertEquals(6 to 18, stop.places.size to stop.maxStars)
            stop.everyPlace.forEach { place ->
                assertEquals(place, CampaignRoute.place(place.id))
                // The same goes for each of its drawings.
                DrawingDifficulty.entries.forEach { level ->
                    assertEquals(stop, CampaignRoute.stopOf(place.atLevel(level)))
                }
            }
        }
    }

    @Test
    fun lastStopOpensNoOther() {
        val stops = listOf(stop("lake"), stop("castle"))
        val (first, last) = stops.map { it.places.single() }
        val start = CampaignProgress(openedStops = setOf("lake"))
        val afterLake = start.withPlaced(first, placed(first), stops)
        assertEquals(stops.last(), celebration(place = first, before = start, after = afterLake, stops = stops)?.opened)
        val afterCastle = afterLake.withPlaced(last, placed(last), stops)
        val finale = celebration(place = last, before = afterLake, after = afterCastle, stops = stops)
        assertEquals(CampaignCelebration(stops.last()), finale)
    }

    @Test
    fun addedStopLocksNothing() {
        val old = listOf(stop("lake"), stop("castle"))
        val lake = old.first().places.single()
        val reached = CampaignProgress(openedStops = setOf("lake")).withPlaced(lake, placed(lake), old)
        val updated = reached.withReachedStops(listOf(old.first(), stop("mountains"), old.last()))
        assertEquals(setOf("lake", "castle", "mountains"), updated.openedStops)
    }

    @Test
    fun onlyReachedStopsOpen() {
        assertNull(ALMOST_DONE.openStop("village"))
        val progress = ALMOST_DONE.withPlaced(WHEELBARROW, placed(WHEELBARROW))
        assertEquals(farm, progress.openStop("farm"))
        assertEquals(village, progress.openStop("village"))
        assertNull(progress.openStop("clothes"))
        assertNull(progress.openStop("atlantis"))
        assertNull(progress.copy(openedStops = emptySet()).openPlace(PUMPKIN.id))
        assertNull(progress.openPlace("atlantis_gate"))
    }

    @Test
    fun goingOnLeadsToAnOpenStop() {
        assertNull(CampaignProgress().lastOpenStop())
        assertEquals(farm, filled(PUMPKIN).lastOpenStop())
        // A newer version may have saved a stop that this one cannot open or does not know.
        assertEquals(farm, filled(PUMPKIN, PIG, OWL).copy(lastStopId = "village").lastOpenStop())
        assertEquals(farm, filled(PUMPKIN).copy(lastStopId = "atlantis").lastOpenStop())
    }

    @Test
    fun continueLeavesFinishedStops() {
        assertNull(CampaignProgress().stopToContinue())
        assertEquals(farm, filled(PUMPKIN).stopToContinue())
        val stops = CampaignRoute.stops
        val farmDone = filled(*farm.places.toTypedArray()).copy(lastStopId = farm.id).withReachedStops()
        assertEquals(stops[1], farmDone.stopToContinue())
        // Also after another look at the farm.
        val inTheForest = filled(*stops.take(3).flatMap { it.places }.toTypedArray()).withReachedStops()
        assertEquals(stops[3], inTheForest.copy(lastStopId = farm.id).stopToContinue())
        val allDone = filled(*stops.flatMap { it.places }.toTypedArray()).withReachedStops()
        assertEquals(farm, allDone.copy(lastStopId = farm.id).stopToContinue())
    }

    @Test
    fun begunDrawingsNeedNoRobot() {
        val progress = filled(PUMPKIN).withUnfinished(PIG, UnfinishedDrawing("pig", listOf(line())))
        val state = CampaignUiState(progress = progress, engine = CampaignEngine.Unavailable)
        assertTrue(state.canDraw(PIG.id))
        assertFalse(state.canDraw(OWL.id))
        assertFalse(state.copy(engine = CampaignEngine.Loading).canDraw(OWL.id))
        assertTrue(state.copy(engine = CampaignEngine.Ready).canDraw(OWL.id))
    }

    @Test
    fun savedStrokesHaveNoTimes() {
        val points = List(5) { StrokePoint(x = it.toFloat(), y = 1f, timestampMs = 1000L + it) }
        val strokes = DrawingSnapshot(listOf(Stroke(points, 24f)), 1, 1).strokesToKeep()
        assertEquals(listOf(Stroke(points.map { it.copy(timestampMs = 0) }, 24f)), strokes)
    }

    @Test
    fun endlessDrawingStaysSavable() {
        val endless = List(3) { line(points = MAX_FULL_DETAIL_POINTS) } + line(points = 1)
        val strokes = DrawingSnapshot(endless, 1, 1).strokesToKeep()
        assertEquals(endless.size, strokes.size)
        assertTrue(strokes.sumOf { it.points.size } <= CampaignCodec.MAX_POINTS)
        // Every line keeps both ends.
        assertEquals(
            endless.map { it.points.first() to it.points.last() },
            strokes.map { it.points.first() to it.points.last() },
        )
        val progress = CampaignProgress().withUnfinished(PIG, UnfinishedDrawing("pig", strokes))
        assertEquals(progress, CampaignCodec.decode(CampaignCodec.encode(progress)))
        assertEquals(strokes, DrawingSnapshot(strokes, 1, 1).strokesToKeep())
    }

    @Test
    fun countlessDashesStaySavable() {
        val short = line(points = 5)
        val strokes = DrawingSnapshot(List(MAX_STROKES) { short }, 1, 1).strokesToKeep()
        assertEquals(MAX_STROKES, strokes.size)
        assertEquals(MAX_FULL_DETAIL_POINTS, strokes.sumOf { it.points.size })
        assertEquals(listOf(short.points.first(), short.points.last()), strokes.last().points)
    }
}
