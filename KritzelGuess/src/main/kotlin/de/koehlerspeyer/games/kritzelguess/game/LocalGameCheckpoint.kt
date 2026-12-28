/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import java.io.DataInputStream
import java.io.DataOutputStream

/** Disk checkpoints do not put drawing geometry in Android's size-limited Activity state bundle. */
internal data class LocalGameCheckpoint(
    val state: GameState,
    val drawing: DrawingSnapshot,
    val roundModels: List<DrawingDifficulty>,
    val timings: Map<DrawingDifficulty, ModelTiming>,
)

internal interface LocalGameSessionStore {
    fun load(): LocalGameCheckpoint?

    fun save(
        state: GameState,
        drawing: DrawingSnapshot,
        models: List<DrawingDifficulty>,
        timings: Map<DrawingDifficulty, ModelTiming>,
    )

    fun clear()
}

/** Versioned, bounded format. Worker tokens and uptime-based start times are never restored. */
@Suppress("TooManyFunctions") // One disk format keeps paired readers, writers and bounds together.
internal object LocalGameCheckpointCodec {
    private const val VERSION = 2

    // Before there was an eraser, undo could take back every stroke.
    private const val WITHOUT_ERASER = 1
    private const val MAX_ROUNDS = 10_000
    private const val MAX_GUESSES = 950
    private const val MAX_STROKES = 20_000
    private const val MAX_POINTS = 200_000

    fun write(checkpoint: LocalGameCheckpoint, data: DataOutputStream) {
        with(data) {
            writeInt(VERSION)
            writeState(checkpoint.state)
            writeInt(checkpoint.roundModels.size)
            checkpoint.roundModels.forEach { writeInt(it.ordinal) }
            DrawingDifficulty.entries.forEach { model ->
                val timing = checkpoint.timings.getValue(model)
                writeLong(timing.firstDelayMs)
                writeLong(timing.intervalMs)
                writeLong(timing.durationMs)
            }
            writeDrawing(checkpoint.drawing)
        }
        data.flush()
    }

    fun read(data: DataInputStream): LocalGameCheckpoint =
        with(data) {
            val version = readInt()
            require(version in WITHOUT_ERASER..VERSION)
            val state = readState()
            val models = List(count(DrawingDifficulty.entries.size)) { DrawingDifficulty.entries[readInt()] }
            require(models.isNotEmpty())
            val timings =
                DrawingDifficulty.entries.associateWith {
                    ModelTiming(firstDelayMs = nonnegativeLong(), intervalMs = positiveLong(), durationMs = duration())
                }
            LocalGameCheckpoint(state = state, drawing = readDrawing(version), roundModels = models, timings = timings)
        }

    private fun DataOutputStream.writeState(state: GameState) =
        with(state) {
            check(route == AppRoute.Game && !isNetworkGame)
            writeInt(selectedModel.ordinal)
            writeInt(format.ordinal)
            writeInt(gameMode.ordinal)
            writeUTF(target)
            writeInt(phase.ordinal)
            writeInt(currentRound)
            writeInt(totalRounds)
            writeInt(players.size)
            players.forEach(::writeUTF)
            writeInt(currentPlayerIndex)
            writeLong(sessionId)
            writeUTF(localSessionId)
            writeLong(accumulatedMs)
            writeLong(firstGuessDelayMs)
            writeLong(guessIntervalMs)
            writeLong(nextGuessAtMs)
            writeLong(roundDurationMs)
            writeInt(roundBaseScore)
            writeInt(remainingScore)
            writeLong(roundTimeLeftMs)
            writeLong(firstGuessAtMs ?: -1)
            writeBoolean(isTimedOut)
            writeGuesses(guessHistory)
            require(roundResults.size <= MAX_ROUNDS)
            writeInt(roundResults.size)
            roundResults.forEach { writeResult(it) }
        }

    private fun DataInputStream.readState(): GameState {
        val state =
            GameState(
                selectedModel = DrawingDifficulty.entries[readInt()],
                format = GameFormat.entries[readInt()],
                gameMode = GameMode.entries[readInt()],
                target = readUTF().also { require(it.isNotBlank()) },
                phase = GamePhase.entries[readInt()],
                currentRound = readInt().also { require(it > 0) },
                totalRounds = readInt().also { require(it in 1..MAX_ROUNDS) },
                players = List(count(MAX_PLAYERS)) { readUTF() }.also { require(it.isNotEmpty()) },
                currentPlayerIndex = readInt(),
                sessionId = readLong(),
                localSessionId = readUTF(),
                accumulatedMs = nonnegativeLong(),
                firstGuessDelayMs = nonnegativeLong(),
                guessIntervalMs = positiveLong(),
                nextGuessAtMs = nonnegativeLong(),
                roundDurationMs = duration(),
                roundBaseScore = readInt().also { require(it > 0) },
                remainingScore = readInt().also { require(it >= 0) },
                roundTimeLeftMs = nonnegativeLong(),
                firstGuessAtMs = readLong().takeIf { it >= 0 },
                isTimedOut = readBoolean(),
                guessHistory = readGuesses(),
                roundResults = List(count(MAX_ROUNDS)) { readResult() },
                route = AppRoute.Game,
                isPaused = true,
            )
        require(state.currentPlayerIndex in state.players.indices)
        require(state.roundTimeLeftMs <= state.roundDurationMs)
        require(state.roundResults.all { it.playerIndex in state.players.indices })
        return state.copy(
            elapsedMilliseconds = state.accumulatedMs,
            guessAttempts = state.guessHistory.size,
            isResumeHeld = state.phase == GamePhase.Drawing,
        )
    }

    private fun DataOutputStream.writeResult(result: RoundResult) =
        with(result) {
            writeUTF(target)
            writeLong(elapsedMilliseconds)
            writeInt(points)
            writeInt(outcome.ordinal)
            writeInt(model.ordinal)
            writeLong(timeLimitMs)
            writeInt(playerIndex)
            writeGuesses(guessHistory)
        }

    private fun DataInputStream.readResult() =
        RoundResult(
            target = readUTF(),
            elapsedMilliseconds = nonnegativeLong(),
            points = readInt().also { require(it >= 0) },
            outcome = RoundOutcome.entries[readInt()],
            model = DrawingDifficulty.entries[readInt()],
            timeLimitMs = duration(),
            playerIndex = readInt(),
            guessHistory = readGuesses(),
        )

    private fun DataOutputStream.writeDrawing(drawing: DrawingSnapshot) {
        val strokes = drawing.strokes
        require(strokes.size <= MAX_STROKES && strokes.sumOf { it.points.size } <= MAX_POINTS)
        writeInt(strokes.size)
        strokes.forEach { stroke ->
            writeFloat(stroke.width)
            writeInt(stroke.points.size)
            stroke.points.forEach { point ->
                writeFloat(point.x)
                writeFloat(point.y)
                writeLong(point.timestampMs)
            }
        }
        writeInt(drawing.penStrokes)
    }

    private fun DataInputStream.readDrawing(version: Int): DrawingSnapshot {
        var pointsLeft = MAX_POINTS
        val strokes =
            List(count(MAX_STROKES)) { _ ->
                val width = readFloat().also { require(it.isFinite() && it > 0) }
                val points = List(count(pointsLeft)) { StrokePoint(coordinate(), coordinate(), readLong()) }
                pointsLeft -= points.size
                Stroke(points, width)
            }
        val penStrokes = if (version == WITHOUT_ERASER) strokes.size else count(strokes.size)
        return DrawingSnapshot(strokes = strokes, revision = 0, editEpoch = 0, penStrokes = penStrokes)
    }

    private fun DataInputStream.nonnegativeLong() = readLong().also { require(it >= 0) }

    private fun DataInputStream.positiveLong() = readLong().also { require(it > 0) }

    private fun DataInputStream.coordinate() = readFloat().also { require(it.isFinite()) }

    private fun DataOutputStream.writeGuesses(guesses: List<GuessAttempt>) {
        require(guesses.size <= MAX_GUESSES)
        writeInt(guesses.size)
        guesses.forEach { guess ->
            writeUTF(guess.label)
            writeFloat(guess.confidence)
            writeLong(guess.elapsedMilliseconds)
        }
    }

    private fun DataInputStream.readGuesses() =
        List(count(MAX_GUESSES)) { _ ->
            GuessAttempt(
                readUTF(),
                readFloat().also { require(it.isFinite() && it in 0f..1f) },
                readLong().also { require(it >= 0) },
            )
        }

    private fun DataInputStream.count(max: Int) = readInt().also { require(it in 0..max) }

    private fun DataInputStream.duration() =
        readLong().also { require(it in MIN_DRAWING_TIME_MS..MAX_ROUND_DURATION_MS) }
}
