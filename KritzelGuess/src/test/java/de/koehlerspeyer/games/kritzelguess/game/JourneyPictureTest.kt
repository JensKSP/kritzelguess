/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.campaign.COW
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.JourneyNews
import de.koehlerspeyer.games.kritzelguess.game.campaign.JourneyRecords
import de.koehlerspeyer.games.kritzelguess.game.campaign.PIG
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.RABBIT
import de.koehlerspeyer.games.kritzelguess.game.campaign.filled
import de.koehlerspeyer.games.kritzelguess.game.campaign.placed
import de.koehlerspeyer.games.kritzelguess.game.campaign.withPlaced
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pictures of the journey count in the statistics, for the badges and in the collection like those of a round. */
class JourneyPictureTest {
    private val store = MemoryPlayerStatsStore()
    private val collected = mutableListOf<Pair<String, DrawingSnapshot>>()
    private val records = JourneyRecords(PlayerStatsRecorder(store)) { id, drawing -> collected += id to drawing }
    private val rabbit = JourneyPicture(promptId = "rabbit", difficulty = DrawingDifficulty.EASY, drawnMs = 4_000)

    @Test
    fun pictureCountsAsARound() {
        val stats = PlayerStats().record(rabbit)
        val summary = stats.summary(StatsFilter())
        assertEquals(1 to 1, summary.rounds to summary.recognized)
        assertEquals("No game ends on the journey", 0, summary.finishedGames + summary.endedEarly)
        assertEquals("Nobody hurries there", emptyList<RecognitionTimes>(), summary.times)
        assertEquals(1, stats.summary(StatsFilter(mode = ModeFilter.SOLO)).rounds)
        assertTrue(stats.summary(StatsFilter(format = GameFormat.POINTS_CHALLENGE)).isEmpty)
        assertEquals(
            DrawingTally(difficulty = DrawingDifficulty.EASY, drawn = 1, recognized = 1, fastestMs = 4_000),
            stats.drawings["rabbit"],
        )
        assertTrue(BadgeLevel(Badge.FIRST_DOODLE, 1) in stats.unseen)
    }

    @Test
    fun fastestTimeStays() {
        val twice =
            PlayerStats().record(rabbit).record(rabbit.copy(drawnMs = null)).record(rabbit.copy(drawnMs = 9_000))
        assertEquals(4_000L, twice.drawings.getValue("rabbit").fastestMs)
        assertEquals(3, twice.drawings.getValue("rabbit").recognized)
        assertNull(PlayerStats().record(rabbit.copy(drawnMs = null)).drawings.getValue("rabbit").fastestMs)
    }

    @Test
    fun newPictureCountsOnce() = runTest {
        val progress = filled(RABBIT)
        records.update(JourneyNews(progress, place = RABBIT, recognized = rabbit))
        records.update(JourneyNews(progress))
        assertEquals(1, store.stats.drawings.getValue("rabbit").drawn)
        assertEquals(listOf("rabbit"), collected.map { it.first })
        assertEquals(placed(RABBIT).strokes, collected.single().second.strokes)
        // The same drawing with a face replaces the one in the collection, but it is no new round.
        records.update(JourneyNews(progress, place = RABBIT))
        assertEquals(1, store.stats.drawings.getValue("rabbit").drawn)
        assertEquals(2, collected.size)
    }

    @Test
    fun olderJourneysAreAdded() = runTest {
        store.stats = PlayerStats().record(rabbit)
        val progress = filled(RABBIT, COW).withPlaced(PIG, placed(PIG, PlacementOutcome.Chosen))
        records.update(JourneyNews(progress))
        // The rabbit has counted in a game, and the robot did not know the pig.
        assertEquals(setOf("rabbit", "cow"), store.stats.drawings.keys)
        assertEquals(listOf("cow"), collected.map { it.first })
        assertEquals(3, store.stats.journey.mostStars)
        val saves = store.saves
        records.update(JourneyNews(progress))
        assertEquals(saves, store.saves)
        records.update(JourneyNews(CampaignProgress()))
        assertEquals("Starting over takes nothing away", 3, store.stats.journey.mostStars)
    }
}
