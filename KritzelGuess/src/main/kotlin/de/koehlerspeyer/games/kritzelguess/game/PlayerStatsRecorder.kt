/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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

    /**
     * Adds what the picture journey has reached and the [latest] picture that the robot has recognized there. Of [all]
     * its pictures, it also adds those that never counted, from a version that kept the journey apart, and returns
     * them.
     */
    fun record(journey: JourneyTally, all: List<JourneyPicture>, latest: JourneyPicture?): List<JourneyPicture> {
        val before = store.load()
        val counted = latest?.let(before::record) ?: before
        val missed = all.filterNot { it.promptId in counted.recognizedIds }
        val after = missed.fold(counted) { stats, picture -> stats.record(picture) }.record(journey)
        if (after != before) store.save(after)
        return missed
    }

    /** Marks the levels a ceremony has shown as seen; looking at the profile page does not. */
    fun markSeen(levels: Collection<BadgeLevel>) {
        val before = store.load()
        val after = before.seen(levels)
        if (after != before) store.save(after)
    }

    /** Makes sure the game with [key] never counts, even when it continues after the app restarts. */
    fun exclude(key: String) {
        val before = store.load()
        val after = before.excluding(key)
        if (after != before) store.save(after)
    }
}

/**
 * Watches local games. Each game counts once: as finished when all turns are done, or as ended early when it leaves the
 * game screen or a new game replaces it first. Nearby rounds count through their match. A game in which the demo
 * classifier guessed any round is excluded for good.
 */
internal class LocalGameStatsObserver(
    private val record: (PlayedGame) -> Unit,
    private val exclude: (String) -> Unit = {},
) {
    private var current: GameState? = null
    private var handledKey: String? = null

    fun observe(state: GameState) {
        val previous = current
        val isCounted = state.route == AppRoute.Game && !state.isNetworkGame && state.localSessionId.isNotEmpty()
        if (previous != null && (!isCounted || previous.localSessionId != state.localSessionId)) {
            current = null
            handleOnce(previous) { record(previous.playedGame(isFinished = false)) }
        }
        if (isCounted) {
            current = state
            when {
                state.hasNewDemoResult(previous) -> handleOnce(state) { exclude(state.statsKey) }
                state.areAllTurnsFinished -> handleOnce(state) { record(state.playedGame(isFinished = true)) }
            }
        }
    }

    private fun handleOnce(state: GameState, action: () -> Unit) {
        if (state.statsKey == handledKey) return
        handledKey = state.statsKey
        action()
    }
}

private val GameState.statsKey: String
    get() = "local:$localSessionId"

// A result arrived while the demo classifier was answering. The flag alone says nothing while a model loads or after
// loading failed: a restored game shows its default `true` then.
private fun GameState.hasNewDemoResult(previous: GameState?): Boolean {
    val before = previous?.takeIf { it.localSessionId == localSessionId } ?: return false
    return isDemo && roundResults.size > before.roundResults.size
}

/** Player 1's part of a local game; pass-and-play ranks Player 1 by total points among all players. */
internal fun GameState.playedGame(isFinished: Boolean): PlayedGame {
    val own = resultsForPlayer(0)
    val totals = players.indices.map { index -> resultsForPlayer(index).sumOf { it.points } }
    val openings = players.indices.map { index -> resultsForPlayer(index).firstOrNull()?.points ?: 0 }
    return PlayedGame(
        key = statsKey,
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
