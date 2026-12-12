/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStatsRecorderTest {
    private val recorded = mutableListOf<PlayedGame>()
    private val excluded = mutableListOf<String>()
    private val observer = LocalGameStatsObserver(record = { recorded += it }, exclude = { excluded += it })

    @Test
    fun recorderSavesOnlyNewLevels() {
        val store = MemoryPlayerStatsStore()
        val recorder = PlayerStatsRecorder(store)
        val game = playedGame()

        val first = recorder.record(game)
        val repeated = recorder.record(game)

        assertTrue(BadgeLevel(Badge.FIRST_DOODLE, 1) in first)
        assertTrue(BadgeLevel(Badge.FIRST_PERFECT_GAME, 1) in first)
        assertEquals(emptyList<BadgeLevel>(), repeated)
        assertEquals(1, store.saves)
        assertEquals(emptyList<BadgeLevel>(), recorder.record(playedGame()).filter { it.badge == Badge.FIRST_DOODLE })
    }

    @Test
    fun excludedGameNeverCounts() {
        val store = MemoryPlayerStatsStore()
        val recorder = PlayerStatsRecorder(store)
        val game = playedGame()

        recorder.exclude(game.key)
        recorder.exclude(game.key)

        assertEquals(emptyList<BadgeLevel>(), recorder.record(game))
        assertEquals(PlayerStats(recordedKeys = listOf(game.key)), store.stats)
        assertEquals(1, store.saves)
    }

    @Test
    fun finishedSoloGameCountsOnce() {
        val playing = soloGame(results = 2)
        val finished = soloGame(results = 3)

        observer.observe(playing)
        observer.observe(finished)
        observer.observe(finished.copy(phase = GamePhase.GameComplete))
        observer.observe(GameState(route = AppRoute.Home, isDemo = false))

        val game = recorded.single()
        assertTrue(game.isFinished)
        assertEquals(PlayMode.SOLO, game.mode)
        assertEquals("local:solo", game.key)
        assertEquals(3, game.rounds.size)
        assertNull(game.rank)
    }

    @Test
    fun leavingEarlyCountsRounds() {
        observer.observe(soloGame(results = 1))
        observer.observe(GameState(route = AppRoute.Home, isDemo = false))

        val game = recorded.single()
        assertFalse(game.isFinished)
        assertEquals(1, game.rounds.size)
    }

    @Test
    fun replacedSessionEndsEarly() {
        observer.observe(soloGame(results = 1))
        observer.observe(soloGame(results = 0).copy(localSessionId = "next"))

        assertEquals(listOf("local:solo"), recorded.map { it.key })
        assertFalse(recorded.single().isFinished)
    }

    @Test
    fun nearbyRoundsAreSkipped() {
        observer.observe(soloGame(results = 3).copy(isNetworkGame = true))
        observer.observe(GameState(route = AppRoute.Home, isDemo = false))

        assertTrue(recorded.isEmpty())
        assertTrue(excluded.isEmpty())
    }

    @Test
    fun demoGameIsExcluded() {
        observer.observe(soloGame(results = 1))
        observer.observe(soloGame(results = 1).copy(isDemo = true))
        observer.observe(soloGame(results = 3).copy(isDemo = true))
        observer.observe(GameState(route = AppRoute.Home, isDemo = false))

        assertTrue(recorded.isEmpty())
        assertEquals(listOf("local:solo"), excluded)
    }

    @Test
    fun loadingModelStillCounts() {
        val restored = soloGame(results = 2).copy(isDemo = true, isLoading = true)

        observer.observe(restored)
        observer.observe(restored.copy(isLoading = false, error = "Model unavailable"))
        observer.observe(restored.copy(isLoading = false))
        observer.observe(restored.copy(isDemo = false))
        observer.observe(GameState(route = AppRoute.Home))

        assertEquals(2, recorded.single().rounds.size)
        assertTrue(excluded.isEmpty())
    }

    @Test
    fun passAndPlayRanksPlayerOne() {
        val turns =
            listOf(0 to 200, 1 to 900, 0 to 1000, 1 to 100, 0 to 800, 1 to 700).map { (player, points) ->
                result(player = player, points = points)
            }
        val state = soloGame(results = 0).copy(players = listOf("Ana", "Ben"), roundResults = turns)

        observer.observe(state)

        val game = recorded.single()
        assertEquals(PlayMode.PASS_AND_PLAY, game.mode)
        assertEquals(listOf(200, 1000, 800).sum(), game.score)
        assertEquals(3, game.rounds.size)
        assertEquals(2, game.playerCount)
        assertEquals(1, game.rank)
        assertTrue(game.isLastAfterFirstRound)
        assertTrue(game.isComeback)
    }

    private fun soloGame(results: Int) =
        GameState(
            route = AppRoute.Game,
            isDemo = false,
            localSessionId = "solo",
            totalRounds = 3,
            players = listOf("Ana"),
            roundResults = List(results) { result(player = 0, points = 700) },
        )

    private fun result(player: Int, points: Int) =
        RoundResult(
            target = "apple",
            elapsedMilliseconds = 9_000,
            points = points,
            outcome = if (points > 0) RoundOutcome.RECOGNIZED else RoundOutcome.TIMED_OUT,
            model = DrawingDifficulty.EASY,
            playerIndex = player,
        )
}
