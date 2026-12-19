/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Versioned, bounded format of the saved journey. Journeys from before the stars are still read: each drawing the robot
 * guessed then has one star. Stops, places and prompts are written by their IDs. Places this version does not know are
 * read and written like the others, so they survive until a version that knows them returns.
 */
@Suppress("TooManyFunctions") // One disk format keeps paired readers, writers and bounds together.
internal object CampaignCodec {
    const val VERSION = 2
    private const val WITHOUT_STARS = 1
    const val MAX_PLACES = 1000
    const val MAX_STOPS = 100

    /** More than [strokesToKeep] ever keeps. */
    const val MAX_POINTS = 2 * MAX_FULL_DETAIL_POINTS
    private const val MAX_ID_LENGTH = 100

    // The robot says no word twice about one drawing, and it knows fewer words than this.
    private const val MAX_GUESSES = 2000

    /** Fails with an [IllegalArgumentException] if the journey is too large to be read again. */
    fun encode(progress: CampaignProgress): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(bytes)).use { data ->
            data.writeInt(VERSION)
            data.writeInt(progress.routeRevision)
            data.writeCount(count = progress.openedStops.size, max = MAX_STOPS)
            progress.openedStops.forEach { data.writeId(it) }
            data.writeOptionalId(progress.lastStopId)
            data.writeOptionalId(progress.lastPlaceId)
            data.writeCount(count = progress.placed.size, max = MAX_PLACES)
            progress.placed.forEach { (placeId, drawing) ->
                data.writeId(placeId)
                data.writeId(drawing.promptId)
                data.writeBoolean(drawing.outcome == PlacementOutcome.Guessed)
                data.writeInt(drawing.stars)
                data.writeStrokes(drawing.strokes)
            }
            data.writeCount(count = progress.unfinished.size, max = MAX_PLACES)
            progress.unfinished.forEach { (placeId, drawing) ->
                data.writeId(placeId)
                data.writeId(drawing.promptId)
                data.writeInt(drawing.guessedStrokes ?: 0)
                data.writeInt(drawing.stars)
                data.writeBoolean(drawing.isLate)
                data.writeGuesses(drawing.guesses)
                data.writeStrokes(drawing.strokes)
            }
            data.writeCount(count = progress.daylightUsed.size, max = MAX_STOPS)
            progress.daylightUsed.forEach { (stopId, usedMs) ->
                data.writeId(stopId)
                data.writeLong(usedMs)
            }
        }
        return bytes.toByteArray()
    }

    /** Returns null for a damaged journey and for one that a newer version wrote in another format. */
    fun decode(bytes: ByteArray): CampaignProgress? =
        try {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { content ->
                BufferedInputStream(content).use { buffer -> DataInputStream(buffer).use { it.readJourney() } }
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun DataInputStream.readJourney(): CampaignProgress {
        val version = readInt().also { require(it in WITHOUT_STARS..VERSION) }
        // Reading up to the end also checks that the file is complete.
        return readProgress(hasStars = version > WITHOUT_STARS).also { require(read() == -1) }
    }

    private fun DataInputStream.readProgress(hasStars: Boolean) =
        CampaignProgress(
            routeRevision = readInt().also { require(it > 0) },
            openedStops = List(readCount(MAX_STOPS)) { readId() }.toSet(),
            lastStopId = readOptionalId(),
            lastPlaceId = readOptionalId(),
            placed = List(readCount(MAX_PLACES)) { readId() to readPlaced(hasStars) }.toMap(),
            unfinished = List(readCount(MAX_PLACES)) { readId() to readUnfinished(hasStars) }.toMap(),
            daylightUsed =
                if (hasStars) List(readCount(MAX_STOPS)) { readId() to readDaylight() }.toMap() else emptyMap(),
        )

    private fun DataInputStream.readPlaced(hasStars: Boolean): PlacedDrawing {
        val promptId = readId()
        val isGuessed = readBoolean()
        val stars = readStars(hasStars, isGuessed)
        return PlacedDrawing(
            promptId = promptId,
            strokes = readStrokes(),
            outcome = if (isGuessed) PlacementOutcome.Guessed else PlacementOutcome.Chosen,
            stars = stars,
        )
    }

    private fun DataInputStream.readUnfinished(hasStars: Boolean): UnfinishedDrawing {
        val promptId = readId()
        val guessedStrokes = readInt()
        val stars = readStars(hasStars, isGuessed = guessedStrokes > 0)
        val isLate = hasStars && readBoolean()
        val guesses = if (hasStars) readGuesses() else emptyList()
        val strokes = readStrokes()
        require(guessedStrokes in 0..strokes.size)
        return UnfinishedDrawing(
            promptId = promptId,
            strokes = strokes,
            guessedStrokes = guessedStrokes.takeIf { it > 0 },
            stars = stars,
            guesses = guesses,
            isLate = isLate,
        )
    }

    private fun DataInputStream.readStars(hasStars: Boolean, isGuessed: Boolean) =
        if (hasStars) readInt().also { require(it in 0..MAX_STARS) } else if (isGuessed) 1 else 0

    private fun DataInputStream.readDaylight() = readLong().also { require(it >= 0) }

    private fun DataOutputStream.writeGuesses(guesses: List<GuessAttempt>) {
        writeCount(count = guesses.size, max = MAX_GUESSES)
        guesses.forEach { guess ->
            writeId(guess.label)
            writeFloat(guess.confidence)
            writeLong(guess.elapsedMilliseconds)
        }
    }

    private fun DataInputStream.readGuesses() =
        List(readCount(MAX_GUESSES)) { _ ->
            GuessAttempt(
                label = readId(),
                confidence = readFloat().also { require(it.isFinite()) },
                elapsedMilliseconds = readLong().also { require(it >= 0) },
            )
        }

    private fun DataOutputStream.writeStrokes(strokes: List<Stroke>) {
        // Blank paper never fills a place and is never kept as an unfinished drawing.
        require(strokes.isNotEmpty() && strokes.sumOf { it.points.size } <= MAX_POINTS)
        writeCount(count = strokes.size, max = MAX_POINTS)
        strokes.forEach { stroke ->
            writeFloat(stroke.width)
            writeCount(count = stroke.points.size, max = MAX_POINTS)
            stroke.points.forEach { point ->
                writeFloat(point.x)
                writeFloat(point.y)
            }
        }
    }

    private fun DataInputStream.readStrokes(): List<Stroke> {
        var pointsLeft = MAX_POINTS
        return List(readCount(MAX_POINTS)) { _ ->
                val width = readFloat().also { require(it.isFinite() && it > 0) }
                val points = List(readCount(pointsLeft)) { StrokePoint(readCoordinate(), readCoordinate(), 0) }
                require(points.isNotEmpty())
                pointsLeft -= points.size
                Stroke(points, width)
            }
            .also { require(it.isNotEmpty()) }
    }

    private fun DataInputStream.readCoordinate() = readFloat().also { require(it.isFinite()) }

    private fun DataOutputStream.writeCount(count: Int, max: Int) {
        require(count <= max)
        writeInt(count)
    }

    private fun DataInputStream.readCount(max: Int) = readInt().also { require(it in 0..max) }

    private fun DataOutputStream.writeId(id: String) {
        require(id.length in 1..MAX_ID_LENGTH)
        writeUTF(id)
    }

    private fun DataInputStream.readId() = readUTF().also { require(it.length in 1..MAX_ID_LENGTH) }

    private fun DataOutputStream.writeOptionalId(id: String?) {
        writeBoolean(id != null)
        if (id != null) writeId(id)
    }

    private fun DataInputStream.readOptionalId() = if (readBoolean()) readId() else null
}
