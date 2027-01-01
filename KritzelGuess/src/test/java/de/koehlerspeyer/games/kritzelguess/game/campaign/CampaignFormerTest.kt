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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Version 1.4.0 asked for other drawings or another order at some places. What it saved keeps its word and its stars.
 */
class CampaignFormerTest {
    private val lake = checkNotNull(CampaignRoute.stop("lake"))
    private val water = checkNotNull(CampaignRoute.place("lake_water"))

    // From easy to difficult.
    private val before =
        mapOf(
            "clothes_rug" to listOf("flip_flops", "boot", "roller_skates"),
            "forest_clearing" to listOf("bee", "butterfly", "dragonfly"),
            "lake_water" to listOf("canoe", "shark", "sailboat"),
            "lake_rock" to listOf("snake", "turtle", "flamingo"),
        )
    private val now =
        mapOf(
            "clothes_rug" to listOf("boot", "flip_flops", "roller_skates"),
            "forest_clearing" to listOf("butterfly", "bee", "dragonfly"),
            "lake_water" to listOf("sailboat", "shark", "dolphin"),
            "lake_rock" to listOf("turtle", "snake", "flamingo"),
        )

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

    // Three stars belong to another word by now.
    @Test
    fun undoKeepsTheOldWord() =
        journeyTest(FakeStore(saved("sailboat"))) {
            open(lake)
            journey.draw(water.id)
            drawLine()
            pass(60_000)
            assertTrue(attempt.isTimeUpShown)
            journey.chooseLevel(DrawingDifficulty.HARD)
            assertEquals("dolphin", attempt.place.promptId)
            journey.undo()
            assertEquals("sailboat" to DrawingDifficulty.HARD, attempt.place.promptId to attempt.place.level)
            assertTrue(attempt.isTimeUp)
            assertEquals(2, journey.document.strokeCount)
        }

    @Test
    fun canoeInThePictureStaysCanoe() {
        val shown = CampaignProgress().chosen(water, "canoe")
        assertEquals("canoe" to DrawingDifficulty.EASY, shown.promptId to shown.level)
        assertEquals("dolphin", shown.atLevel(DrawingDifficulty.HARD).promptId)
        assertEquals("sailboat", shown.atLevel(DrawingDifficulty.EASY).promptId)
    }

    @Test
    fun everyOldWordKeepsItsLevel() {
        val changed = CampaignRoute.stops.flatMap { it.places }.filter { it.former.isNotEmpty() }
        assertEquals(before.keys, changed.map { it.id }.toSet())
        changed.forEach { place ->
            DrawingDifficulty.entries.forEach { level ->
                val word = before.getValue(place.id)[level.ordinal]
                // As 1.4.0 saved it, and as a later test build kept it.
                listOf(7, 8).forEach { version ->
                    val journey = saved(word, placeId = place.id, version = version)
                    val shown = journey.chosen(place, word, journey.unfinished.getValue(place.id).level)
                    assertEquals(word to level, shown.promptId to shown.level)
                    assertEquals(now.getValue(place.id)[level.ordinal], shown.atLevel(level).promptId)
                }
            }
        }
    }

    @Test
    fun laterRoutesTellTheirOwnLevel() {
        fun level(placeId: String, promptId: String, revision: Int) =
            saved(promptId, placeId = placeId, revision = revision).unfinished.getValue(placeId).level
        assertNull("Easy since revision 10", level(placeId = "lake_water", promptId = "sailboat", revision = 10))
        assertEquals(DrawingDifficulty.EASY, level(placeId = "lake_rock", promptId = "snake", revision = 10))
        assertNull("Medium since revision 11", level(placeId = "lake_rock", promptId = "snake", revision = 11))
    }

    private fun saved(
        promptId: String,
        guessedStrokes: Int = 0,
        revision: Int = 9,
        placeId: String = water.id,
        version: Int = 7,
    ): CampaignProgress {
        // The file as version 1.4.0 wrote it, with one unfinished drawing.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(bytes)).use { data ->
            listOf(version, revision, CampaignRoute.stops.size).forEach(data::writeInt)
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
            // The later format has a place for the level, which 1.4.0 did not know.
            if (version == 8) data.writeInt(0)
        }
        return checkNotNull(CampaignCodec.decode(bytes.toByteArray()))
    }
}
