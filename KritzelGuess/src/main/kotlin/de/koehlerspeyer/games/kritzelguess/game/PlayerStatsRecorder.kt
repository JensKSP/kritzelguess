/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

/** Keeps [PlayerStats] between app starts. */
internal interface PlayerStatsStore {
    fun load(): PlayerStats

    fun save(stats: PlayerStats)
}

/** Adds each played game once and returns the badge levels it newly earned. */
internal class PlayerStatsRecorder(private val store: PlayerStatsStore) {
    fun record(game: PlayedGame): List<BadgeLevel> {
        val before = store.load()
        val after = before.record(game)
        if (after == before) return emptyList()
        store.save(after)
        val previouslyUnseen = before.unseen.toSet()
        return after.unseen.filterNot { it in previouslyUnseen }
    }
}

/**
 * Watches local games. Each game counts once: as finished when all turns are done, or as ended early when it leaves the
 * game screen or a new game replaces it first. Nearby rounds count through their match; demo games never count.
 */
internal class LocalGameStatsObserver(private val record: (PlayedGame) -> Unit) {
    private var current: GameState? = null
    private var recordedKey: String? = null

    fun observe(state: GameState) {
        val previous = current
        val isCounted =
            state.route == AppRoute.Game && !state.isNetworkGame && !state.isDemo && state.localSessionId.isNotEmpty()
        if (previous != null && (!isCounted || previous.localSessionId != state.localSessionId)) {
            current = null
            recordOnce(previous, isFinished = false)
        }
        if (isCounted) {
            current = state
            if (state.areAllTurnsFinished) recordOnce(state, isFinished = true)
        }
    }

    private fun recordOnce(state: GameState, isFinished: Boolean) {
        if (state.localSessionId == recordedKey) return
        recordedKey = state.localSessionId
        record(state.playedGame(isFinished))
    }
}

/** Player 1's part of a local game; pass-and-play ranks Player 1 by total points among all players. */
internal fun GameState.playedGame(isFinished: Boolean): PlayedGame {
    val own = resultsForPlayer(0)
    val totals = players.indices.map { index -> resultsForPlayer(index).sumOf { it.points } }
    val openings = players.indices.map { index -> resultsForPlayer(index).firstOrNull()?.points ?: 0 }
    return PlayedGame(
        key = "local:$localSessionId",
        mode = if (isMultiplayer) PlayMode.PASS_AND_PLAY else PlayMode.SOLO,
        format = format,
        gameMode = gameMode,
        rounds = own.map { it.playedRound() },
        isFinished = isFinished,
        score = own.sumOf { it.points },
        playerCount = players.size,
        rank = if (isMultiplayer) 1 + totals.count { it > totals.first() } else null,
        isLastAfterFirstRound = isMultiplayer && openings.drop(1).all { it > openings.first() },
    )
}

private fun RoundResult.playedRound() =
    PlayedRound(
        targetId = target,
        difficulty = model,
        outcome =
            when (outcome) {
                RoundOutcome.RECOGNIZED -> StatsOutcome.RECOGNIZED
                RoundOutcome.WRITING_DETECTED -> StatsOutcome.WRITING_DETECTED
                RoundOutcome.SKIPPED -> StatsOutcome.SKIPPED
                RoundOutcome.TIMED_OUT -> StatsOutcome.TIMED_OUT
            },
        elapsedMs = elapsedMilliseconds,
        timeLimitMs = timeLimitMs,
    )
