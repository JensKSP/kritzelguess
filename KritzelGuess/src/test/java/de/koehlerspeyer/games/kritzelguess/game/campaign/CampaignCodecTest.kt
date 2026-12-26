/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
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
                    RABBIT.id to placed(RABBIT),
                    PIG.id to placed(PIG, PlacementOutcome.Chosen),
                    "harbor_pier" to
                        PlacedDrawing("anchor", listOf(line(-12.5f, points = 1)), PlacementOutcome.Guessed),
                ),
            unfinished =
                mapOf(
                    RABBIT.id to UnfinishedDrawing("rabbit", listOf(line(1f), line(2f)), guessedStrokes = 1),
                    CAT.id to UnfinishedDrawing("cat", listOf(line(3f))),
                ),
            openedStops = setOf("farm", "harbor"),
            lastStopId = "farm",
            lastPlaceId = CAT.id,
        )

    @Test
    fun roundTrip() {
        assertEquals(progress, CampaignCodec.decode(CampaignCodec.encode(progress)))
        assertEquals(CampaignProgress(), CampaignCodec.decode(CampaignCodec.encode(CampaignProgress())))
    }

    @Test
    fun timesAreNotSaved() {
        val timed = line().run { copy(points = points.map { it.copy(timestampMs = 123_456) }) }
        val saved = progress.withPlaced(CAT, placed(CAT).copy(strokes = listOf(timed)))
        val loaded = checkNotNull(CampaignCodec.decode(CampaignCodec.encode(saved)))
        assertEquals(listOf(line()), loaded.placed.getValue(CAT.id).strokes)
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

    @Test
    fun absurdCountsAreRejected() {
        fun header(stops: Int, places: Int, strokes: Int, points: Int) = file {
            writeInt(CampaignCodec.VERSION)
            writeInt(CampaignRoute.REVISION)
            writeInt(stops)
            writeBoolean(false)
            writeBoolean(false)
            writeInt(places)
            writeUTF("farm_track")
            writeUTF("tractor")
            writeBoolean(true)
            writeInt(strokes)
            writeFloat(24f)
            writeInt(points)
        }
        for (count in listOf(-1, Int.MAX_VALUE)) {
            assertNull(CampaignCodec.decode(header(stops = count, places = 0, strokes = 0, points = 0)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = count, strokes = 0, points = 0)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = 1, strokes = count, points = 0)))
            assertNull(CampaignCodec.decode(header(stops = 0, places = 1, strokes = 1, points = count)))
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
        assertTrue("$size bytes", size < 100_000)
    }
}
