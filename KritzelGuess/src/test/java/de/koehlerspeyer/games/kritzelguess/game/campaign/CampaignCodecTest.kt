/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignCodecTest {
    private val progress =
        CampaignProgress(
            placed =
                mapOf(
                    PUMPKIN.id to placed(PUMPKIN).copy(strokes = listOf(line(1f), line(2f, points = 5))),
                    PIG.id to placed(PIG, PlacementOutcome.Chosen),
                    // An earlier drawing was recognized.
                    COW.id to placed(COW, PlacementOutcome.Chosen).copy(stars = 1),
                    OWL.id to placed(OWL.atLevel(DrawingDifficulty.HARD)),
                    SNAIL.id to placed(SNAIL),
                    "harbor_pier" to
                        PlacedDrawing("anchor", listOf(line(-12.5f, points = 1)), PlacementOutcome.Guessed),
                ),
            unfinished =
                mapOf(
                    PUMPKIN.id to
                        UnfinishedDrawing(
                            promptId = "pumpkin",
                            strokes = listOf(line(1f), line(2f)),
                            guessedStrokes = 1,
                            usedMs = 41_250,
                            penStrokes = 0,
                        ),
                    OWL.id to
                        UnfinishedDrawing(
                            promptId = "owl",
                            strokes = listOf(line(3f)),
                            guesses = listOf(GuessAttempt("dog", .4f, 3_000), GuessAttempt("ant", .08f, 6_000)),
                        ),
                ),
            openedStops = setOf("farm", "harbor"),
            lastStopId = "farm",
            lastPlaceId = OWL.id,
            level = DrawingDifficulty.HARD,
        )

    private val ink = listOf(line(points = 1))

    private val old =
        CampaignProgress(
            routeRevision = 1,
            placed =
                mapOf(
                    PUMPKIN.id to
                        PlacedDrawing(
                            promptId = "pumpkin",
                            strokes = ink,
                            outcome = PlacementOutcome.Guessed,
                            stars = 2,
                        ),
                    PIG.id to PlacedDrawing("pig", ink, PlacementOutcome.Chosen),
                ),
            unfinished =
                mapOf(
                    OWL.id to UnfinishedDrawing("owl", ink),
                    COW.id to UnfinishedDrawing(promptId = "cow", strokes = ink, guessedStrokes = 1),
                ),
            openedStops = setOf("farm", "village"),
            lastStopId = "farm",
        )

    @Test
    fun roundTrip() {
        assertEquals(progress, CampaignCodec.decode(CampaignCodec.encode(progress)))
        assertEquals(CampaignProgress(), CampaignCodec.decode(CampaignCodec.encode(CampaignProgress())))
    }

    @Test
    fun timesAreNotSaved() {
        val timed = line().run { copy(points = points.map { it.copy(timestampMs = 123_456) }) }
        val saved = progress.withPlaced(OWL, placed(OWL).copy(strokes = listOf(timed)))
        val loaded = checkNotNull(CampaignCodec.decode(CampaignCodec.encode(saved)))
        assertEquals(listOf(line()), loaded.placed.getValue(OWL.id).strokes)
    }

    @Test
    fun everyTruncationIsNoticed() {
        val bytes = CampaignCodec.encode(progress)
        for (size in bytes.indices) assertNull("$size bytes", CampaignCodec.decode(bytes.copyOf(size)))
        val content = GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        for (size in content.indices) assertNull("$size bytes", CampaignCodec.decode(gzip(content.copyOf(size))))
        assertNull(CampaignCodec.decode(gzip(content + 0)))
        assertEquals(progress, CampaignCodec.decode(gzip(content)))
    }

    private fun gzip(content: ByteArray) =
        ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(content) } }.toByteArray()

    private fun file(write: DataOutputStream.() -> Unit) =
        gzip(ByteArrayOutputStream().also { output -> DataOutputStream(output).use(write) }.toByteArray())

    @Test
    fun foreignFilesAreRejected() {
        assertNull(CampaignCodec.decode(byteArrayOf()))
        assertNull(CampaignCodec.decode("not a journey".encodeToByteArray()))
        assertNull(CampaignCodec.decode(file { writeInt(CampaignCodec.VERSION + 1) }))
    }

    private fun DataOutputStream.drawing(place: CampaignPlace, outcome: DataOutputStream.() -> Unit) {
        writeUTF(place.id)
        writeUTF(place.promptId)
        outcome()
        writeInt(1)
        writeFloat(24f)
        writeInt(1)
        writeFloat(100f)
        writeFloat(200f)
    }

    private fun DataOutputStream.journey(version: Int, level: Int? = null, drawings: DataOutputStream.() -> Unit) {
        writeInt(version)
        writeInt(1)
        writeInt(2)
        writeUTF("farm")
        writeUTF("village")
        writeBoolean(true)
        writeUTF("farm")
        writeBoolean(false)
        level?.let { writeInt(it) }
        drawings()
    }

    // As the first test builds saved it on real devices.
    @Test
    fun journeysWithoutStarsStillOpen() {
        val saved = file {
            journey(version = 1) {
                writeInt(2)
                drawing(PUMPKIN) { writeBoolean(true) }
                drawing(PIG) { writeBoolean(false) }
                writeInt(2)
                drawing(OWL) { writeInt(0) }
                drawing(COW) { writeInt(1) }
            }
        }
        assertEquals(old, CampaignCodec.decode(saved))
    }

    // As the test builds with a sunset saved it. The redrawn pig had earned its stars before.
    private fun journeyWithDaylight(pumpkinStars: Int = 3, usedMs: Long = 61_250) = file {
        journey(version = 2) {
            fun outcome(isGuessed: Boolean, stars: Int): DataOutputStream.() -> Unit = {
                writeBoolean(isGuessed)
                writeInt(stars)
            }
            fun begun(guessedStrokes: Int, stars: Int, guess: String?): DataOutputStream.() -> Unit = {
                writeInt(guessedStrokes)
                writeInt(stars)
                writeBoolean(true)
                writeInt(listOfNotNull(guess).size)
                if (guess != null) {
                    writeUTF(guess)
                    writeFloat(.4f)
                    writeLong(3_000)
                }
            }
            writeInt(2)
            drawing(PUMPKIN, outcome(isGuessed = true, stars = pumpkinStars))
            drawing(PIG, outcome(isGuessed = false, stars = 2))
            writeInt(2)
            drawing(OWL, begun(guessedStrokes = 0, stars = 0, guess = "dog"))
            drawing(COW, begun(guessedStrokes = 1, stars = 1, guess = null))
            writeInt(1)
            writeUTF("farm")
            writeLong(usedMs)
        }
    }

    @Test
    fun journeysWithDaylightStillOpen() {
        val pig = PlacedDrawing(promptId = "pig", strokes = ink, outcome = PlacementOutcome.Chosen, stars = 2)
        val owl = UnfinishedDrawing("owl", ink, guesses = listOf(GuessAttempt("dog", .4f, 3_000)))
        val expected = old.copy(placed = old.placed + (PIG.id to pig), unfinished = old.unfinished + (OWL.id to owl))
        assertEquals(expected, CampaignCodec.decode(journeyWithDaylight()))
        for (stars in listOf(-1, 4)) assertNull(CampaignCodec.decode(journeyWithDaylight(pumpkinStars = stars)))
        assertNull(CampaignCodec.decode(journeyWithDaylight(usedMs = -1)))
    }

    // As the test builds saved it where somebody at a place could wish for something. The wish has no place any more.
    @Test
    fun journeysWithWishesStillOpen() {
        for (version in 3..4) {
            val saved = file {
                journey(version = version) {
                    fun known(isKnown: Boolean): DataOutputStream.() -> Unit = {
                        repeat(version - 1) { writeBoolean(isKnown && it < 2) }
                    }
                    writeInt(5)
                    drawing(CARROT, known(true))
                    // Nobody can choose a rabbit on the roof.
                    drawing(RABBIT.copy(id = OWL.id), known(true))
                    drawing(SNAIL, known(true))
                    drawing(FOX, known(false))
                    drawing(PIG.copy(id = "forest_log_wish"), known(true))
                    writeInt(1)
                    drawing(COW) {
                        writeInt(0)
                        writeInt(0)
                    }
                }
            }
            val journey = checkNotNull(CampaignCodec.decode(saved)) { "version $version" }
            assertEquals("version $version", listOf(1, 1, 2, 0, 1), journey.placed.values.map { it.stars })
            assertEquals(DrawingDifficulty.MEDIUM, journey.level)
            assertEquals(UnfinishedDrawing("cow", ink), journey.unfinished[COW.id])
            // The wish stays in the file, but no picture shows it.
            assertEquals(journey, CampaignCodec.decode(CampaignCodec.encode(journey)))
            assertNull(CampaignRoute.place("forest_log_wish"))
        }
    }

    // As the test build saved it that had levels only on the farm.
    @Test
    fun journeysWithFarmLevelsOpen() {
        fun DataOutputStream.guessed(place: CampaignPlace, stars: Int) =
            drawing(place) {
                repeat(3) { writeBoolean(it < 2) }
                writeInt(stars)
            }
        val saved = file {
            journey(version = 5, level = 3) {
                writeInt(3)
                guessed(RABBIT, stars = 3)
                // Its time was over.
                guessed(PIG, stars = 1)
                guessed(SNAIL, stars = 0)
                writeInt(1)
                drawing(COW) {
                    writeInt(0)
                    writeInt(0)
                    writeLong(41_250)
                }
            }
        }
        val journey = checkNotNull(CampaignCodec.decode(saved))
        assertEquals(listOf(3, 1, 2), journey.placed.values.map { it.stars })
        assertEquals(DrawingDifficulty.HARD, journey.level)
        assertEquals(UnfinishedDrawing(promptId = "cow", strokes = ink, usedMs = 41_250), journey.unfinished[COW.id])
    }

    // As the test build saved it that did not know how far undo can go.
    @Test
    fun journeysWithoutUndoStillOpen() {
        fun saved(version: Int, penStrokes: Int? = null) = file {
            journey(version = version, level = 1) {
                writeInt(0)
                writeInt(1)
                drawing(OWL) {
                    writeInt(0)
                    writeInt(0)
                    writeLong(5_000)
                }
                penStrokes?.let { writeInt(it) }
            }
        }
        val owl = UnfinishedDrawing(promptId = "owl", strokes = ink, usedMs = 5_000)
        val expected = mapOf(OWL.id to owl)
        assertEquals(expected, CampaignCodec.decode(saved(version = 6))?.unfinished)
        val erased = CampaignCodec.decode(saved(version = 7, penStrokes = 0))
        assertEquals(expected.mapValues { it.value.copy(penStrokes = 0) }, erased?.unfinished)
        assertNull(CampaignCodec.decode(saved(version = 7, penStrokes = 2)))
    }

    @Test
    fun absurdCountsAreRejected() {
        fun header(stops: Int, places: Int, strokes: Int, points: Int, stars: Int = 1) = file {
            writeInt(CampaignCodec.VERSION)
            writeInt(CampaignRoute.REVISION)
            writeInt(stops)
            writeBoolean(false)
            writeBoolean(false)
            writeInt(2)
            writeInt(places)
            writeUTF("farm_track")
            writeUTF("wheelbarrow")
            writeBoolean(true)
            writeInt(stars)
            writeInt(strokes)
            writeFloat(24f)
            writeInt(points)
        }
        for (count in listOf(-1, Int.MAX_VALUE)) {
            assertNull(CampaignCodec.decode(header(stops = count, places = 0, strokes = 0, points = 0)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = count, strokes = 0, points = 0)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = 1, strokes = count, points = 0)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = 1, strokes = 1, points = count)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = 1, strokes = 1, points = 0, stars = count)))
        }
    }

    @Test
    fun oversizedJourneysAreRejected() {
        fun rejects(progress: CampaignProgress) {
            assertThrows(IllegalArgumentException::class.java) { CampaignCodec.encode(progress) }
        }
        val tooLong = listOf(line(points = CampaignCodec.MAX_POINTS), line(points = 1))
        rejects(progress.copy(placed = mapOf(PIG.id to placed(PIG).copy(strokes = tooLong))))
        rejects(progress.copy(placed = mapOf(PIG.id to placed(PIG).copy(strokes = emptyList()))))
        rejects(progress.copy(placed = List(CampaignCodec.MAX_PLACES + 1) { "place $it" to placed(PIG) }.toMap()))
        rejects(progress.copy(openedStops = List(CampaignCodec.MAX_STOPS + 1) { "stop $it" }.toSet()))
    }

    // Twelve wobbly lines of a child's pen at 60 points a second, in the coordinates of a phone screen.
    private fun sketch(seed: Int) =
        List(12) { line ->
            val points =
                List(90) { step ->
                    val angle = step * .06 + line + seed
                    val radius = 150 + 20 * line + 9 * sin(step * .35 + seed) + sin(step * 2.1) * 1.7
                    StrokePoint(
                        x = (512 + radius * cos(angle)).toInt() * .9481f,
                        y = (640 + radius * sin(angle)).toInt() * .9481f,
                        timestampMs = 0,
                    )
                }
            Stroke(points, width = 24f)
        }

    @Test
    fun fullFarmStaysSmall() {
        val farm =
            CampaignRoute.farm.places.withIndex().associate { (index, place) ->
                place.id to PlacedDrawing(place.promptId, sketch(index), PlacementOutcome.Guessed)
            }
        val size = CampaignCodec.encode(CampaignProgress(placed = farm)).size
        assertTrue("$size bytes", size < 300_000)
    }
}
