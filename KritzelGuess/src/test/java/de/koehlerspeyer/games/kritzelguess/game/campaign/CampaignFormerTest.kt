/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.game.MemoryPlayerStatsStore
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Version 1.4.0 asked for other drawings or another order at some places. What it saved keeps its word and its stars.
 */
class CampaignFormerTest {
    private val lake = checkNotNull(CampaignRoute.stop("lake"))
    private val water = checkNotNull(CampaignRoute.place("lake_water"))

    @Test
    fun guessedSailboatKeepsThreeStars() =
        journeyTest(FakeStore(saved("sailboat", guessedStrokes = 1))) {
            open(lake)
            journey.draw(water.id)
            assertEquals("sailboat" to 3, attempt.place.promptId to attempt.stars)
            // The journey closes before the boat is in the picture. The file knows its level by itself from now on.
            journey.leave()
            val left = checkNotNull(CampaignCodec.decode(CampaignCodec.encode(checkNotNull(store.saved))))
            assertEquals(DrawingDifficulty.HARD, left.unfinished.getValue(water.id).level)
            store.saved = left
            open(lake)
            journey.draw(water.id)
            assertEquals(3, attempt.stars)
            journey.placeDrawing()
            val boat = news.last().progress.placed.getValue(water.id)
            assertEquals("sailboat" to 3, boat.promptId to news.last().progress.stars(water))
            // Its lines also reach the collection of drawings.
            val collected = mutableMapOf<String, List<Stroke>>()
            JourneyRecords(PlayerStatsRecorder(MemoryPlayerStatsStore())) { id, drawing ->
                    collected[id] = drawing.strokes
                }
                .update(news.last())
            assertEquals(mapOf("sailboat" to boat.strokes), collected)
        }

    @Test
    fun canoeStaysUntilPaperIsBlank() =
        journeyTest(FakeStore(saved("canoe"))) {
            recognizer.guesses = listOf("canoe")
            open(lake)
            journey.draw(water.id)
            assertEquals("canoe" to 1, attempt.place.promptId to attempt.worth)
            assertEquals(1, journey.document.strokeCount)
            journey.clear()
            assertEquals("sailboat" to 1, attempt.place.promptId to attempt.worth)
            drawLine()
            journey.back()
            val fresh = checkNotNull(store.saved).unfinished.getValue(water.id)
            assertEquals("sailboat" to DrawingDifficulty.EASY, fresh.promptId to fresh.level)
        }

    @Test
    fun canoeInThePictureStaysCanoe() {
        val shown = CampaignProgress().chosen(water, "canoe")
        assertEquals("canoe" to DrawingDifficulty.EASY, shown.promptId to shown.level)
        assertEquals("dolphin", shown.atLevel(DrawingDifficulty.HARD).promptId)
        assertEquals("sailboat", shown.atLevel(DrawingDifficulty.EASY).promptId)
    }

    @Test
    fun oldRouteTellsTheLevel() {
        fun level(promptId: String, revision: Int = 9, placeId: String = water.id) =
            saved(promptId, revision = revision, placeId = placeId).unfinished.getValue(placeId).level
        assertEquals(DrawingDifficulty.HARD, level("sailboat"))
        assertEquals(DrawingDifficulty.EASY, level("canoe"))
        assertEquals(DrawingDifficulty.EASY, level("snake", placeId = "lake_rock"))
        assertEquals(DrawingDifficulty.MEDIUM, level("turtle", placeId = "lake_rock"))
        assertNull("Its place still says it", level("shark"))
        assertNull("Easy by now", level("sailboat", revision = CampaignRoute.REVISION))
    }

    @Test
    fun everyFormerDrawingGoesOn() {
        val changed = CampaignRoute.stops.flatMap { it.places }.filter { it.former.isNotEmpty() }
        assertEquals(listOf("clothes_rug", "forest_clearing", "lake_water", "lake_rock"), changed.map { it.id })
        changed.forEach { place ->
            place.former.forEach { choice ->
                val shown = checkNotNull(place.showing(choice.promptId, choice.level))
                assertEquals(choice.promptId to choice.level, shown.promptId to shown.level)
                assertEquals(choice.pool, shown.pool)
                assertFalse("${place.id} asks for something else now", choice in place.choices)
                assertTrue(shown.atLevel(choice.level).promptId in place.choices.map { it.promptId })
            }
        }
    }

    private fun saved(
        promptId: String,
        guessedStrokes: Int = 0,
        revision: Int = 9,
        placeId: String = water.id,
    ): CampaignProgress {
        // The file as version 1.4.0 wrote it, with one unfinished drawing.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(bytes)).use { data ->
            listOf(7, revision, CampaignRoute.stops.size).forEach(data::writeInt)
            CampaignRoute.stops.forEach { data.writeUTF(it.id) }
            repeat(2) { data.writeBoolean(false) }
            // Medium was chosen last, nothing is placed, and one drawing is not done.
            listOf(2, 0, 1).forEach(data::writeInt)
            data.writeUTF(placeId)
            data.writeUTF(promptId)
            listOf(guessedStrokes, 0).forEach(data::writeInt)
            data.writeLong(0)
            data.writeInt(1)
            data.writeFloat(24f)
            data.writeInt(1)
            listOf(100f, 200f).forEach(data::writeFloat)
            data.writeInt(1)
        }
        return checkNotNull(CampaignCodec.decode(bytes.toByteArray()))
    }
}
