/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Version 1.4.0 asked for a canoe, a shark and a sailboat on the water. What it saved keeps its word and its stars. */
class CampaignFormerTest {
    private val lake = checkNotNull(CampaignRoute.stop("lake"))
    private val water = checkNotNull(CampaignRoute.place("lake_water"))

    @Test
    fun guessedSailboatKeepsThreeStars() =
        journeyTest(FakeStore(saved("sailboat", guessedStrokes = 1))) {
            open(lake)
            journey.draw(water.id)
            assertEquals("sailboat" to 3, attempt.place.promptId to attempt.stars)
            // The next version of the file knows the level by itself.
            journey.back()
            store.saved = CampaignCodec.decode(CampaignCodec.encode(checkNotNull(store.saved)))
            journey.leave()
            open(lake)
            journey.draw(water.id)
            journey.placeDrawing()
            val progress = checkNotNull(store.saved)
            assertEquals("sailboat", progress.placed.getValue(water.id).promptId)
            assertEquals(3, progress.stars(water))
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
        fun level(promptId: String, revision: Int = 9) =
            saved(promptId, revision = revision).unfinished.getValue(water.id).level
        assertEquals(DrawingDifficulty.HARD, level("sailboat"))
        assertEquals(DrawingDifficulty.EASY, level("canoe"))
        assertNull("Its place still says it", level("shark"))
        assertNull("Easy by now", level("sailboat", revision = CampaignRoute.REVISION))
    }

    private fun saved(promptId: String, guessedStrokes: Int = 0, revision: Int = 9): CampaignProgress {
        // The file as version 1.4.0 wrote it, with an unfinished drawing on the water.
        val bytes = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(bytes)).use { data ->
            listOf(7, revision, CampaignRoute.stops.size).forEach(data::writeInt)
            CampaignRoute.stops.forEach { data.writeUTF(it.id) }
            repeat(2) { data.writeBoolean(false) }
            // Medium was chosen last, nothing is placed, and one drawing is not done.
            listOf(2, 0, 1).forEach(data::writeInt)
            data.writeUTF(water.id)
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
