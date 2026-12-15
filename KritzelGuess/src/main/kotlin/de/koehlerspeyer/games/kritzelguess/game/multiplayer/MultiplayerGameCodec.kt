/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/** Versioned, allocation-bounded game payloads; the network layer provides sender identity. */
@Suppress("TooManyFunctions") // One versioned wire schema keeps paired readers and writers together.
internal object MultiplayerGameCodec {
    private const val STATE_FRAME = 3
    internal const val VERSION = 4
    private const val MAX_BYTES = 30 * 1024
    private const val MAX_STRING_BYTES = 512

    fun encodeSettings(settings: MultiplayerSettings): ByteArray = encode(1) { settings(settings) }

    fun decodeSettings(bytes: ByteArray): MultiplayerSettings? = decode(bytes, 1) { settings() }

    fun encodeResult(result: MultiplayerRoundResult): ByteArray = encode(2) { result(result) }

    fun decodeResult(bytes: ByteArray): MultiplayerRoundResult? = decode(bytes, 2) { result() }

    fun encodeState(state: MultiplayerMatchState): ByteArray =
        encode(STATE_FRAME) {
            string(state.matchId)
            settings(state.settings)
            writeByte(state.phase.ordinal)
            writeBoolean(state.isMatchFinished)
            writeLong(state.revision)
            writeLong(state.pausedAtMs ?: -1)
            writeLong(state.accumulatedPauseMs)
            writeLong(state.phaseDeadlineAtMs ?: -1)
            writeLong(state.hostEpoch)
            writeLong(state.preparationDeadlineAtMs ?: -1)
            writeByte(state.players.size)
            state.players.forEach { player ->
                string(player.id)
                string(player.name)
                writeBoolean(player.isConnected)
                writeInt(player.totalPoints)
                writeInt(player.completedRounds)
                writeInt(player.eliminatedRound ?: -1)
                writeBoolean(player.isForfeited)
                writeByte(player.symbol.ordinal)
            }
            writeBoolean(state.round != null)
            state.round?.let { round(it) }
            // Totals remain exact; only recent replay/result detail travels with a state update.
            val history = state.history.takeLast(3)
            writeByte(history.size)
            history.forEach { round(it) }
        }

    fun decodeState(bytes: ByteArray): MultiplayerMatchState? =
        decode(bytes, STATE_FRAME) {
            val matchId = string()
            val settings = settings()
            val phase = enumValue<MultiplayerMatchPhase>()
            val isFinished = readBoolean()
            val revision = readLong().also { require(it >= 0) }
            val pausedAt = readLong().also { require(it >= -1) }.takeIf { it >= 0 }
            val pauseMs = readLong().also { require(it >= 0) }
            val phaseDeadline = readLong().also { require(it >= -1) }.takeIf { it >= 0 }
            val epoch = readLong().also { require(it >= 0) }
            val preparationDeadline = readLong().also { require(it >= -1) }.takeIf { it >= 0 }
            val players =
                List(
                    count(MultiplayerLimits.MAX_PLAYERS).also { require(it >= MultiplayerLimits.MIN_ACTIVE_PLAYERS) },
                ) { _ ->
                    val id = string()
                    val name = string()
                    val isConnected = readBoolean()
                    val points = readInt().also { require(it >= 0) }
                    val completed = readInt().also { require(it >= 0) }
                    val eliminated = readInt().also { require(it == -1 || it > 0) }
                    MultiplayerMatchPlayer(
                        id = id,
                        name = name,
                        isConnected = isConnected,
                        totalPoints = points,
                        completedRounds = completed,
                        eliminatedRound = eliminated.takeIf { it > 0 },
                        isForfeited = readBoolean(),
                        symbol = enumValue<PlayerSymbol>(),
                    )
                }
            require(players.map { it.id }.distinct().size == players.size)
            val round = if (readBoolean()) round(settings) else null
            val history = List(count(3)) { round(settings) }
            val ids = players.map { it.id }.toSet()
            require((history + listOfNotNull(round)).all { ids.containsAll(it.participantIds) })
            MultiplayerMatchState(
                matchId = matchId,
                settings = settings,
                players = players,
                phase = phase,
                round = round,
                history = history,
                isMatchFinished = isFinished,
                revision = revision,
                pausedAtMs = pausedAt,
                accumulatedPauseMs = pauseMs,
                phaseDeadlineAtMs = phaseDeadline,
                hostEpoch = epoch,
                preparationDeadlineAtMs = preparationDeadline,
            )
        }

    private fun DataOutputStream.settings(value: MultiplayerSettings) {
        writeByte(value.format.ordinal)
        writeByte(value.mode.ordinal)
        writeByte(value.rounds)
        writeByte(value.timePercent)
    }

    private fun DataInputStream.settings() =
        MultiplayerSettings(
            format = enumValue<GameFormat>(),
            mode = enumValue<GameMode>(),
            rounds = readUnsignedByte(),
            timePercent = readUnsignedByte(),
        )

    private fun DataOutputStream.result(value: MultiplayerRoundResult) {
        string(value.playerId)
        writeByte(value.outcome.ordinal)
        writeLong(value.elapsedMs)
        writeInt(value.points)
    }

    private fun DataInputStream.result(): MultiplayerRoundResult {
        val id = string()
        val outcome = enumValue<MultiplayerOutcome>()
        val elapsed = readLong().also { require(it in 0..120_000L) }
        val points = readInt().also { require(it in 0..2_000) }
        require(outcome == MultiplayerOutcome.RECOGNIZED || points == 0)
        return MultiplayerRoundResult(playerId = id, outcome = outcome, elapsedMs = elapsed, points = points)
    }

    private fun DataOutputStream.round(value: MultiplayerRound) {
        writeInt(value.number)
        string(value.targetId)
        writeByte(value.difficulty.ordinal)
        writeLong(value.durationMs)
        writeLong(value.startsAtMs ?: -1)
        writeBoolean(value.isFinalized)
        writeByte(value.participantIds.size)
        value.participantIds.forEach { string(it) }
        writeByte(value.results.size)
        value.results.forEach { result(it) }
    }

    private fun DataInputStream.round(settings: MultiplayerSettings): MultiplayerRound {
        val number = readInt().also { require(it > 0) }
        val target = string()
        val difficulty = enumValue<DrawingDifficulty>()
        val duration = readLong().also { require(it == settings.durationFor(difficulty)) }
        val start = readLong().also { require(it >= -1 && it <= Long.MAX_VALUE - 122_250L) }
        val isFinalized = readBoolean()
        val participants =
            List(count(MultiplayerLimits.MAX_PLAYERS).also { require(it >= MultiplayerLimits.MIN_ACTIVE_PLAYERS) }) { _
                ->
                string()
            }
        require(participants.distinct().size == participants.size)
        val results = List(count(participants.size)) { result() }
        require(results.map { it.playerId }.distinct().size == results.size)
        require(results.all { it.playerId in participants && it.elapsedMs <= duration })
        require(results.none { it.outcome == MultiplayerOutcome.RECOGNIZED && it.elapsedMs >= duration })
        require(!isFinalized || results.size == participants.size)
        return MultiplayerRound(
            number = number,
            targetId = target,
            difficulty = difficulty,
            durationMs = duration,
            participantIds = participants,
            startsAtMs = start.takeIf { it >= 0 },
            results = results,
            isFinalized = isFinalized,
        )
    }

    private fun encode(kind: Int, block: DataOutputStream.() -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeByte(VERSION)
            output.writeByte(kind)
            output.block()
        }
        return bytes.toByteArray().also { require(it.size <= MAX_BYTES) }
    }

    // Invalid network input is rejected at this boundary; no peer exception escapes into UI scope.
    @Suppress("SwallowedException")
    private fun <T> decode(bytes: ByteArray, kind: Int, block: DataInputStream.() -> T): T? {
        if (bytes.size !in 2..MAX_BYTES) return null
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                require(input.readUnsignedByte() == VERSION && input.readUnsignedByte() == kind)
                input.block().also { require(input.available() == 0) }
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun DataOutputStream.string(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(
            value.isNotBlank() &&
                value.length <= MultiplayerLimits.MAX_IDENTIFIER_LENGTH &&
                bytes.size <= MAX_STRING_BYTES,
        )
        writeShort(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.string(): String {
        val bytes = ByteArray(readUnsignedShort().also { require(it in 1..MAX_STRING_BYTES && it <= available()) })
        readFully(bytes)
        return bytes.toString(Charsets.UTF_8).also { value ->
            require(
                value.isNotBlank() &&
                    value.length <= MultiplayerLimits.MAX_IDENTIFIER_LENGTH &&
                    value.toByteArray(Charsets.UTF_8).contentEquals(bytes),
            )
        }
    }

    private fun DataInputStream.count(maximum: Int): Int = readUnsignedByte().also { require(it <= maximum) }

    private inline fun <reified T : Enum<T>> DataInputStream.enumValue(): T =
        enumValues<T>().getOrNull(readUnsignedByte()) ?: throw IllegalArgumentException("Unknown protocol enum")
}
