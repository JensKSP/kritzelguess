/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameReducer
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.LocalGameCheckpoint
import de.koehlerspeyer.games.kritzelguess.game.LocalGameCheckpointCodec
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions
import de.koehlerspeyer.games.kritzelguess.game.gameTimingProfiles
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundCountdownTest {
    private val deadline = 100_000L

    private fun ticksFrom(deadlineMs: Long, nowMs: Long, last: Int? = null): List<CountdownTick> =
        generateSequence(nextTick(deadlineMs, nowMs, last)) { previous ->
                nextTick(deadlineMs, previous.atMs, previous.secondsLeft)
            }
            .toList()

    @Test
    fun ticksCountTheLastFiveSeconds() {
        val played = ticksFrom(deadline, nowMs = deadline - 12_000)
        assertEquals(listOf(5, 4, 3, 2, 1), played.map { it.secondsLeft })
        assertEquals((5 downTo 1).map { deadline - it * 1_000L }, played.map { it.atMs })
        // The last three sound higher.
        assertEquals(listOf(false, false, true, true, true), played.map { it.isHigh })
        assertNull(nextTick(deadline, nowMs = deadline - 500, lastSecondsLeft = 1))
        assertNull(nextTick(deadline, nowMs = deadline))
    }

    @Test
    fun lateTicksPlayOnlyJustAfter() {
        // A busy main thread still ticks; after the background, only the ticks still ahead play.
        assertEquals(4, nextTick(deadline, nowMs = deadline - 3_900)?.secondsLeft)
        assertEquals(3, nextTick(deadline, nowMs = deadline - 3_400)?.secondsLeft)
        // A tick whose wait a stalled main thread stretched past the tolerance is skipped, not played late.
        val five = checkNotNull(nextTick(deadline, nowMs = deadline - 5_200))
        assertTrue(five.isDue(nowMs = five.atMs + TICK_LATE_MS))
        assertFalse(five.isDue(nowMs = five.atMs + 1_100))
    }

    @Test
    fun pauseNeverRepeatsTick() {
        val reducer = GameReducer(GameConfig())
        val start = 1_000L
        val running = reducer.startRound(reducer.startGame(GameState(isPaused = false), target = "cat"), start)
        val first = checkNotNull(ownDeadlineMs(running))
        assertEquals(start + 30_000, first)
        // The tick for 4 s played 50 ms before the player paused.
        val pausedAt = first - 3_950
        val paused = reducer.pause(reducer.tick(running, pausedAt), pausedAt)
        assertNull(ownDeadlineMs(paused))
        val resumedAt = pausedAt + 20_000
        val resumed = reducer.resume(paused, resumedAt)
        val second = checkNotNull(ownDeadlineMs(resumed))
        assertEquals(first + 20_000, second)
        assertEquals(3, nextTick(second, nowMs = resumedAt, lastSecondsLeft = 4)?.secondsLeft)
    }

    @Test
    fun resultsAndLeavingStopCountdown() {
        val running =
            GameState(
                route = AppRoute.Game,
                phase = GamePhase.Drawing,
                isPaused = false,
                startedAtMillis = 2_000,
                accumulatedMs = 4_000,
                roundDurationMs = 30_000,
            )
        assertEquals(28_000L, ownDeadlineMs(running))
        val recognized = RoundTransitions.finish(running, RoundOutcome.RECOGNIZED, now = 20_000)
        assertNull(ownDeadlineMs(recognized))
        assertNull(ownDeadlineMs(RoundTransitions.finish(running, RoundOutcome.TIMED_OUT, now = 28_000)))
        assertNull(ownDeadlineMs(running.copy(route = AppRoute.Home)))
        assertNull(ownDeadlineMs(running.copy(isPaused = true)))
        assertNull(ownDeadlineMs(running.copy(error = "failed")))
        assertEquals(RoundDeadlines(null, null), roundDeadlines(recognized, sharedRound = null, clockOffsetMs = 0))
    }

    @Test
    fun everyLocalFormatCountsDown() {
        val reducer = GameReducer(GameConfig(roundDurationMs = 120_000))
        listOf(
                GameState(isPaused = false, format = GameFormat.POINTS_CHALLENGE),
                GameState(isPaused = false, format = GameFormat.ALL_YOU_CAN_DRAW),
                GameState(isPaused = false, players = listOf("Ana", "Ben")),
            )
            .forEach { setup ->
                val running = reducer.startRound(reducer.startGame(setup, target = "cat"), now = 0)
                assertEquals(RoundDeadlines(120_000, 120_000), roundDeadlines(running, null, clockOffsetMs = 0))
            }
    }

    @Test
    fun restoredGameNamesNextRoundAnew() {
        val first =
            GameState(
                target = "cat",
                route = AppRoute.Game,
                phase = GamePhase.Drawing,
                isPaused = false,
                localSessionId = "game",
                sessionId = 4,
                roundId = 1,
                startedAtMillis = 0,
                roundDurationMs = 30_000,
            )
        val finished = RoundTransitions.finish(first, RoundOutcome.TIMED_OUT, now = 30_000)
        // Android ends the process on the result screen, and the checkpoint brings the game back without its roundId.
        val checkpoint =
            LocalGameCheckpoint(
                state = finished,
                drawing = DrawingSnapshot(strokes = emptyList(), revision = 0, editEpoch = 0),
                roundModels = listOf(DrawingDifficulty.EASY),
                timings = gameTimingProfiles(GameConfig()),
            )
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { data -> LocalGameCheckpointCodec.write(checkpoint, data) }
        val restored =
            DataInputStream(bytes.toByteArray().inputStream()).use { data -> LocalGameCheckpointCodec.read(data) }
        val next = GameReducer(GameConfig()).nextRound(restored.state, target = "dog")
        assertEquals(first.roundId, next.roundId)
        assertNotEquals(first.countdownRoundKey, next.countdownRoundKey)
    }

    @Test
    fun musicHurriesForLastTenSeconds() {
        assertEquals(5_000L, rushDelayMs(deadline, nowMs = deadline - 15_000))
        assertEquals(0L, rushDelayMs(deadline, nowMs = deadline - 10_000))
        assertEquals(0L, rushDelayMs(deadline, nowMs = deadline - 3_000))
    }

    @Test
    fun timerTurnsRedWithTheTicks() {
        val drawing = GameState(route = AppRoute.Game, phase = GamePhase.Drawing, isPaused = false)
        assertNull(finalSecondsLeft(drawing.copy(roundTimeLeftMs = 5_001)))
        assertEquals(5, finalSecondsLeft(drawing.copy(roundTimeLeftMs = 5_000)))
        assertEquals(5, finalSecondsLeft(drawing.copy(roundTimeLeftMs = 4_001)))
        assertEquals(4, finalSecondsLeft(drawing.copy(roundTimeLeftMs = 4_000)))
        assertEquals(1, finalSecondsLeft(drawing.copy(roundTimeLeftMs = 1)))
        assertNull(finalSecondsLeft(drawing.copy(roundTimeLeftMs = 0)))
        assertNull(finalSecondsLeft(drawing.copy(phase = GamePhase.Recognized, roundTimeLeftMs = 3_000)))
    }

    @Test
    fun nearbyDevicesTickTogether() {
        // The host started the round at 50 s on its clock and paused it for 2 s since.
        val shared = sharedMatch()
        val hostDeadline = 50_000L + 2_000 + 60_000
        // Each guest's clock is offset from the host's; a guest resumed 80 ms late on its own clock.
        val devices = listOf(0L, 7_000L, -3_000L)
        val hostTickTimes = devices.map { offset ->
            val localResume = 40_000 - offset + 80
            val own = runningRound(startedAtMillis = localResume, accumulatedMs = 30_000)
            val drawing = checkNotNull(roundDeadlines(own, shared, clockOffsetMs = offset).drawing)
            assertEquals(hostDeadline, drawing + offset)
            ticksFrom(drawing, nowMs = drawing - 12_000).map { it.atMs + offset }
        }
        assertEquals(1, hostTickTimes.distinct().size)
        assertEquals((5 downTo 1).map { hostDeadline - it * 1_000L }, hostTickTimes.first())
    }

    @Test
    fun sharedRoundStopsWithPause() {
        val shared = sharedMatch()
        val own = runningRound(startedAtMillis = 40_000, accumulatedMs = 30_000)
        assertNull(roundDeadlines(own, shared.copy(pausedAtMs = 70_000), clockOffsetMs = 0).loop)
        assertNull(roundDeadlines(own, shared.copy(phase = MultiplayerMatchPhase.COLLECTING), 0).loop)
        assertNull(roundDeadlines(state = own, sharedRound = shared, clockOffsetMs = 0, isDefeated = true).drawing)
        // A player whose drawing was recognized stops ticking; the host's loop still hurries for the room.
        val recognized = RoundTransitions.finish(own, RoundOutcome.RECOGNIZED, now = 50_000)
        val deadlines = roundDeadlines(recognized, shared, clockOffsetMs = 0)
        assertNull(deadlines.drawing)
        val loop = checkNotNull(deadlines.loop)
        assertEquals(112_000L, loop)
        assertEquals(0L, rushDelayMs(loop, nowMs = 103_000))
        assertEquals(1_000L, rushDelayMs(loop, nowMs = 101_000))
    }

    private fun runningRound(startedAtMillis: Long, accumulatedMs: Long) =
        GameState(
            route = AppRoute.Game,
            phase = GamePhase.Drawing,
            isPaused = false,
            isNetworkGame = true,
            startedAtMillis = startedAtMillis,
            accumulatedMs = accumulatedMs,
            roundDurationMs = 60_000,
        )

    private fun sharedMatch() =
        MultiplayerMatchState(
            matchId = "match",
            settings = MultiplayerSettings(),
            players = emptyList(),
            phase = MultiplayerMatchPhase.DRAWING,
            round =
                MultiplayerRound(
                    number = 1,
                    targetId = "cat",
                    difficulty = DrawingDifficulty.EASY,
                    durationMs = 60_000,
                    participantIds = listOf("host", "guest"),
                    startsAtMs = 50_000,
                ),
            accumulatedPauseMs = 2_000,
        )
}
