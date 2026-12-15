/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerGameCodec
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchEngine
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DrawingTimeTest {
    @Test
    fun rescaleEveryLevelFromBase() {
        val state = MutableStateFlow(GameState())
        val profiles = gameTimingProfiles(GameConfig())
        val initial = profiles.toMap()
        val settings = GameSettings(state, profiles) { error("No model change") }
        settings.setTimePercent(25)
        assertEquals(listOf(15_000L, 11_250L, 7_500L), profiles.values.map { it.durationMs })
        assertEquals(1_000, state.value.roundMaximumScore)
        settings.setTimePercent(150)
        assertEquals(listOf(90_000L, 67_500L, 45_000L), profiles.values.map { it.durationMs })
        settings.setTimePercent(200)
        assertEquals(listOf(120_000L, 90_000L, 60_000L), profiles.values.map { it.durationMs })
        assertEquals(120_000L, state.value.roundTimeLeftMs)
        assertEquals(500, state.value.roundMaximumScore)
        settings.setTimePercent(100)
        assertEquals(initial, profiles)
    }

    @Test
    fun savedChoicesRespectActiveGames() {
        val state = MutableStateFlow(GameState())
        val profiles = gameTimingProfiles(GameConfig())
        val settings =
            GameSettings(state, profiles) {
                state.value = state.value.withDifficulty(it, profiles.getValue(it))
            }
        val points = GameFormat.POINTS_CHALLENGE
        val streak = GameFormat.ALL_YOU_CAN_DRAW
        val defaults = PlayDefaults(streak, mapOf(points to GameMode.RANDOM, streak to GameMode.DIFFICULT), 25)
        settings.restore(defaults)
        assertEquals(streak, state.value.format)
        assertEquals(GameMode.DIFFICULT, state.value.gameMode)
        assertEquals(7_500L, state.value.roundDurationMs)
        settings.setFormat(points)
        assertEquals(GameMode.RANDOM, state.value.gameMode)
        assertEquals(33_750L, state.value.gameMode.roundModels().sumOf { profiles.getValue(it).durationMs })
        settings.setFormat(streak)
        state.value = state.value.copy(route = AppRoute.Game)
        settings.setTimePercent(200)
        assertEquals(7_500L, state.value.roundDurationMs)
        assertEquals(7_500L, profiles.getValue(DrawingDifficulty.HARD).durationMs)
    }

    @Test
    fun oldLimitsEndWithThatGame() {
        val state = MutableStateFlow(GameState(route = AppRoute.Game, roundDurationMs = 90_000L))
        val profiles = gameTimingProfiles(GameConfig())
        val settings = GameSettings(state, profiles) { error("No model change") }
        val points = GameFormat.POINTS_CHALLENGE
        settings.restore(PlayDefaults(points, mapOf(points to GameMode.MEDIUM), 25))
        assertEquals(90_000L, state.value.roundDurationMs)
        state.value = state.value.copy(phase = GamePhase.GameComplete)
        val start = settings.prepareGame(listOf("Ada"), GameMode.EASY)
        assertEquals(90_000L, state.value.roundDurationMs)
        assertEquals(15_000L, settings.startState(start).roundDurationMs)
    }

    @Test
    fun lobbyAndGameShareExactTimes() {
        for (percent in DRAWING_TIME_PERCENT) {
            val settings = MultiplayerSettings(timePercent = percent)
            assertEquals(settings, MultiplayerGameCodec.decodeSettings(MultiplayerGameCodec.encodeSettings(settings)))
            for (model in DrawingDifficulty.entries) {
                val engine =
                    MultiplayerMatchEngine(
                        matchId = "time",
                        settings = settings,
                        players =
                            listOf(
                                MultiplayerMatchPlayer(id = "a", name = "Ada"),
                                MultiplayerMatchPlayer(id = "b", name = "Ben"),
                            ),
                    )
                engine.prepareRound("cat", model)
                val match = engine.scheduleRound(1_000L)
                assertEquals(1_000L + model.drawingTimeMs(percent), match.phaseDeadlineAtMs)
                assertEquals(match, MultiplayerGameCodec.decodeState(MultiplayerGameCodec.encodeState(match)))
            }
        }
    }

    @Test
    fun rejectInvalidTimeOrOldVersion() {
        val valid = MultiplayerGameCodec.encodeSettings(MultiplayerSettings())
        for (percent in listOf(0, 24, 26, 201)) {
            assertThrows(IllegalArgumentException::class.java) { MultiplayerSettings(timePercent = percent) }
            assertNull(MultiplayerGameCodec.decodeSettings(valid.copyOf().also { it[it.lastIndex] = percent.toByte() }))
        }
        assertNull(MultiplayerGameCodec.decodeSettings(valid.copyOf().also { it[0] = 3 }))
    }
}
