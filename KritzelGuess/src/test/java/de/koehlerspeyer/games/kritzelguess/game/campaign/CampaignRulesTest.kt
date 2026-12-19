/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignRulesTest {
    private val farm = CampaignRoute.farm
    private val village = checkNotNull(CampaignRoute.stop("village"))

    @Test
    fun everyStageBoundary() {
        var progress = CampaignProgress()
        farm.places.forEachIndexed { index, place ->
            assertEquals(place, progress.openPlace(place.id))
            val before = progress
            progress = progress.withPlaced(place, placed(place))
            val celebrated = celebration(place = place, before = before, after = progress)
            val isLastOfStage = index % 3 == 2
            assertEquals((index + 1) / 3, progress.stampDetails(farm))
            assertEquals(index >= 2, progress.isOpen(village))
            if (isLastOfStage) {
                // Two stars for each drawing open the next stop with the first stage. The last one completes the scene.
                val opened = village.takeIf { place.stage == CampaignStage.Discover }
                assertEquals(CampaignCelebration(farm, place.stage, opened), celebrated)
            } else {
                assertNull(celebrated)
                // The next stage stays closed with two of three pictures.
                val later = farm.places.filter { it.stage > place.stage }
                assertTrue(later.all { progress.openPlace(it.id) == null })
            }
        }
        assertEquals(CampaignStage.entries, progress.openStages(farm))
        assertEquals(setOf("farm", "village"), progress.openedStops)
    }

    @Test
    fun orderWithinAStageIsFree() {
        val progress = filled(CAT, RABBIT)
        assertNull(progress.openPlace(COW.id))
        assertNotNull(progress.withPlaced(PIG, placed(PIG)).openPlace(COW.id))
    }

    @Test
    fun chosenDrawingsEarnNoStars() {
        val places = farm.placesIn(CampaignStage.Discover)
        val (guessed, chosen) =
            PlacementOutcome.entries.map { outcome ->
                places.fold(CampaignProgress()) { progress, place ->
                    progress.withPlaced(place, placed(place, outcome))
                }
            }
        // They fill the picture all the same, but the way to the next stop needs the robot.
        assertEquals(setOf("farm", "village"), guessed.openedStops)
        assertEquals(setOf("farm"), chosen.openedStops)
        assertEquals(6 to 0, guessed.stars(farm) to chosen.stars(farm))
        assertEquals(guessed.openStages(farm), chosen.openStages(farm))
        assertEquals(guessed.stampDetails(farm), chosen.stampDetails(farm))
    }

    @Test
    fun replacementAddsNothing() {
        val before = filled(RABBIT, PIG)
        val better = PlacedDrawing("rabbit", listOf(line(7f)), PlacementOutcome.Chosen)
        val twice = before.withPlaced(RABBIT, better)
        assertEquals(2, twice.placed.size)
        // The new lines, but the stars earned before.
        assertEquals(better.copy(stars = 2), twice.placed[RABBIT.id])
        assertEquals(0, twice.stampDetails(farm))
        val full = filled(RABBIT, PIG, CAT)
        val redrawn = full.withPlaced(CAT, better.copy(promptId = "cat"))
        assertNull(celebration(place = CAT, before = full, after = redrawn))
        assertEquals(full.openedStops, redrawn.openedStops)
    }

    @Test
    fun placingDropsTheUnfinished() {
        val unfinished = UnfinishedDrawing("pig", listOf(line()))
        val progress =
            CampaignProgress()
                .withUnfinished(PIG, unfinished)
                .withUnfinished(RABBIT, unfinished.copy(promptId = "rabbit"))
                .withPlaced(RABBIT, placed(RABBIT))
        assertEquals(setOf(PIG.id), progress.unfinished.keys)
        assertEquals("farm" to RABBIT.id, progress.lastStopId to progress.lastPlaceId)
        assertTrue(progress.withUnfinished(PIG, null).unfinished.isEmpty())
    }

    private fun stop(id: String) =
        CampaignStop(id, listOf(CampaignPlace("${id}_place", CampaignStage.Discover, promptId = "sun")))

    @Test
    fun betterDrawingOpensTheWay() {
        val places = farm.placesIn(CampaignStage.Discover)
        val late =
            places.fold(CampaignProgress()) { all, place -> all.withPlaced(place, placed(place).copy(stars = 1)) }
        assertEquals(3, late.stars(farm))
        assertFalse(late.isOpen(village))
        // One star more is not enough yet, three more are.
        val better = late.withPlaced(RABBIT, placed(RABBIT).copy(stars = 3))
        assertFalse(better.isOpen(village))
        assertNull(celebration(place = RABBIT, before = late, after = better))
        val opened = better.withPlaced(PIG, placed(PIG).copy(stars = 2))
        assertTrue(opened.isOpen(village))
        assertEquals(
            CampaignCelebration(farm, stage = null, opened = village),
            celebration(place = PIG, before = better, after = opened),
        )
    }

    @Test
    fun daylightEndsAndReturns() {
        val afternoon = filled(RABBIT).withDaylight(farm, DAY_MS - 1)
        assertFalse(afternoon.isNight(farm))
        val night = afternoon.withDaylight(farm, 5_000)
        assertTrue(night.isNight(farm))
        assertEquals(DAY_MS, night.daylightUsedMs(farm))
        assertFalse(night.isNight(village))
        // A place filled at night leaves the night as it is. A finished stage brings the next morning.
        assertTrue(night.withPlaced(PIG, placed(PIG)).isNight(farm))
        assertEquals(0, night.withPlaced(PIG, placed(PIG)).withPlaced(CAT, placed(CAT)).daylightUsedMs(farm))
        assertEquals(filled(RABBIT), night.withNewDay(farm))
    }

    @Test
    fun lastStopOpensNoOther() {
        val stops = listOf(stop("lake"), stop("castle"))
        val (first, last) = stops.map { it.places.single() }
        val start = CampaignProgress(openedStops = setOf("lake"))
        assertFalse(start.withPlaced(first, placed(first).copy(stars = 1), stops).isOpen(stops.last()))
        val afterLake = start.withPlaced(first, placed(first), stops)
        assertEquals(stops.last(), celebration(place = first, before = start, after = afterLake, stops = stops)?.opened)
        val afterCastle = afterLake.withPlaced(last, placed(last), stops)
        val finale = celebration(place = last, before = afterLake, after = afterCastle, stops = stops)
        assertEquals(CampaignCelebration(stops.last(), CampaignStage.Discover), finale)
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
    fun onlyFinishedScenesOpen() {
        val progress = filled(RABBIT, PIG, CAT)
        assertEquals(farm, progress.openStop("farm"))
        // The village is reached, but its scene does not exist yet.
        assertTrue(progress.isOpen(village))
        assertNull(progress.openStop("village"))
        assertNull(progress.openStop("atlantis"))
        assertNull(progress.copy(openedStops = emptySet()).openPlace(RABBIT.id))
        assertNull(progress.openPlace("atlantis_gate"))
    }

    @Test
    fun goingOnLeadsToAnOpenStop() {
        assertNull(CampaignProgress().lastOpenStop())
        assertEquals(farm, filled(RABBIT).lastOpenStop())
        // A newer version may have saved a stop that this one cannot open or does not know.
        assertEquals(farm, filled(RABBIT, PIG, CAT).copy(lastStopId = "village").lastOpenStop())
        assertEquals(farm, filled(RABBIT).copy(lastStopId = "atlantis").lastOpenStop())
    }

    @Test
    fun begunDrawingsNeedNoRobot() {
        val progress = filled(RABBIT).withUnfinished(PIG, UnfinishedDrawing("pig", listOf(line())))
        val state = CampaignUiState(progress = progress, engine = CampaignEngine.Unavailable)
        assertTrue(state.canDraw(PIG.id))
        assertFalse(state.canDraw(CAT.id))
        assertFalse(state.copy(engine = CampaignEngine.Loading).canDraw(CAT.id))
        assertTrue(state.copy(engine = CampaignEngine.Ready).canDraw(CAT.id))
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
