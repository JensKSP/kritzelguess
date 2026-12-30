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
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Versioned, bounded format of the saved journey. Older journeys are still read: a drawing from before the player could
 * choose, which the robot knew, has the stars of its level by now. Stops, places and prompts are written by their IDs.
 * Places this version does not know are read and written like the others, so they survive until a version that knows
 * them returns.
 */
@Suppress("TooManyFunctions") // One disk format keeps paired readers, writers and bounds together.
internal object CampaignCodec {
    const val VERSION = 8

    // The first format, before a drawing could earn stars.
    private const val WITHOUT_STARS = 1

    // Each stop had a day that ended.
    private const val WITH_DAYLIGHT = 2

    // The details inside a drawing had a star of their own.
    private val WithDetails = 4..5

    // From here on, the player chooses between an easy drawing and a difficult one.
    private const val WITH_LEVELS = 5

    // From here on, every place has three levels, and their stars say it all.
    private const val ONLY_LEVELS = 6

    // From here on, a drawing knows what undo can take back.
    private const val WITH_UNDO = 7

    // From here on, an unfinished drawing knows its level. Before, only the route of its version did.
    private const val WITH_LEFT_LEVEL = 8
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
            data.writeInt(progress.level.stars)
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
                data.writeGuesses(drawing.guesses)
                data.writeLong(drawing.usedMs)
                data.writeStrokes(drawing.strokes)
                data.writeCount(count = drawing.penStrokes, max = drawing.strokes.size)
                data.writeInt(drawing.level?.stars ?: 0)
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
        val routeRevision = readInt().also { require(it > 0) }
        val progress =
            CampaignProgress(
                routeRevision = routeRevision,
                openedStops = List(readCount(MAX_STOPS)) { readId() }.toSet(),
                lastStopId = readOptionalId(),
                lastPlaceId = readOptionalId(),
                level = if (version < WITH_LEVELS) DrawingDifficulty.MEDIUM else readLevel(),
                placed = List(readCount(MAX_PLACES)) { readPlace(version) }.toMap(),
                unfinished = List(readCount(MAX_PLACES)) { readLeft(version, routeRevision) }.toMap(),
            )
        if (version == WITH_DAYLIGHT) skipDaylight()
        // Reading up to the end also checks that the file is complete.
        return progress.also { require(read() == -1) }
    }

    private fun DataInputStream.readLevel(): DrawingDifficulty {
        val stars = readInt()
        return requireNotNull(DrawingDifficulty.entries.find { it.stars == stars })
    }

    private fun DataInputStream.readPlace(version: Int): Pair<String, PlacedDrawing> {
        val placeId = readId()
        return placeId to readPlaced(placeId, version)
    }

    private fun DataInputStream.readPlaced(placeId: String, version: Int): PlacedDrawing {
        val promptId = readId()
        val isGuessed = readBoolean()
        val isKnown =
            when (version) {
                WITHOUT_STARS -> isGuessed
                WITH_DAYLIGHT -> readStars() > 0
                in ONLY_LEVELS..VERSION -> false
                else -> readBoolean()
            }
        if (version in WithDetails) readBoolean()
        val stars = if (version < WITH_LEVELS) 0 else readStars()
        // The place may have had no choice yet when the drawing was saved, or asked for something else.
        val levelStars = CampaignRoute.place(placeId)?.showing(promptId)?.run { level.stars } ?: 1
        return PlacedDrawing(
            promptId = promptId,
            strokes = readStrokes(),
            outcome = if (isGuessed) PlacementOutcome.Guessed else PlacementOutcome.Chosen,
            stars = if (isKnown && stars == 0) levelStars else stars,
        )
    }

    private fun DataInputStream.readLeft(version: Int, routeRevision: Int): Pair<String, UnfinishedDrawing> {
        val placeId = readId()
        val drawing = readUnfinished(version)
        val level =
            when {
                version >= WITH_LEFT_LEVEL -> readOptionalLevel()
                routeRevision < CampaignRoute.REVISION ->
                    CampaignRoute.place(placeId)?.former?.find { it.promptId == drawing.promptId }?.level
                else -> null
            }
        return placeId to drawing.copy(level = level)
    }

    private fun DataInputStream.readOptionalLevel(): DrawingDifficulty? {
        val stars = readStars()
        return DrawingDifficulty.entries.find { it.stars == stars }
    }

    private fun DataInputStream.readUnfinished(version: Int): UnfinishedDrawing {
        val promptId = readId()
        val guessedStrokes = readInt()
        if (version == WITH_DAYLIGHT) {
            readStars()
            // Whether the sun had set.
            readBoolean()
        }
        val guesses = if (version == WITHOUT_STARS) emptyList() else readGuesses()
        val usedMs = if (version < WITH_LEVELS) 0 else readLong().also { require(it >= 0) }
        val strokes = readStrokes()
        require(guessedStrokes in 0..strokes.size)
        return UnfinishedDrawing(
            promptId = promptId,
            strokes = strokes,
            guessedStrokes = guessedStrokes.takeIf { it > 0 },
            guesses = guesses,
            usedMs = usedMs,
            penStrokes = if (version < WITH_UNDO) strokes.size else readCount(strokes.size),
        )
    }

    private fun DataInputStream.readStars() = readInt().also { require(it in 0..MAX_STARS) }

    private fun DataInputStream.skipDaylight() =
        repeat(readCount(MAX_STOPS)) {
            readId()
            require(readLong() >= 0)
        }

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
