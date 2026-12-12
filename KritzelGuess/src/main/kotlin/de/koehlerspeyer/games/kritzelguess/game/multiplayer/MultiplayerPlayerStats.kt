/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.game.PlayMode
import de.koehlerspeyer.games.kritzelguess.game.PlayedGame
import de.koehlerspeyer.games.kritzelguess.game.PlayedRound
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.game.StatsOutcome
import kotlinx.coroutines.launch

/** Records this device's part of each nearby match in Player 1's statistics. Demo rounds never count. */
internal fun MultiplayerViewModel.recordPlayerStats(recorder: PlayerStatsRecorder) {
    val observer = MatchStatsObserver { played -> if (!game.state.value.isDemo) recorder.record(played) }
    viewModelScope.launch { state.collect { observer.observe(it.match, lobby.value.selfId) } }
}

/**
 * Watches nearby matches. Each match counts once: as finished when its final outcome is committed, or as ended early
 * when it disappears or another match replaces it before that.
 */
internal class MatchStatsObserver(private val record: (PlayedGame) -> Unit) {
    private var current: ObservedMatch? = null
    private var recordedMatchId: String? = null

    fun observe(match: MultiplayerMatchState?, selfId: String) {
        val previous = current
        if (previous != null && previous.match.matchId != match?.matchId) {
            current = null
            recordOnce(previous.match, previous.selfId, isFinished = false)
        }
        if (match != null && selfId.isNotEmpty()) {
            current = ObservedMatch(match, selfId)
            if (match.isFinalOutcomeCommitted) recordOnce(match, selfId, isFinished = true)
        }
    }

    private fun recordOnce(match: MultiplayerMatchState, selfId: String, isFinished: Boolean) {
        if (match.matchId == recordedMatchId) return
        match.playedGame(selfId, isFinished)?.let { played ->
            recordedMatchId = match.matchId
            record(played)
        }
    }
}

private data class ObservedMatch(val match: MultiplayerMatchState, val selfId: String)

/** The part of this match played by [selfId], or null when that player is not in the match. */
internal fun MultiplayerMatchState.playedGame(selfId: String, isFinished: Boolean): PlayedGame? {
    val self = players.firstOrNull { it.id == selfId } ?: return null
    return PlayedGame(
        key = "match:$matchId",
        mode = PlayMode.NEARBY,
        format = settings.format,
        gameMode = settings.mode,
        rounds =
            history.mapNotNull { round ->
                round.results.firstOrNull { it.playerId == selfId }?.let { round.playedRound(it) }
            },
        isFinished = isFinished,
        score = self.totalPoints,
        playerCount = players.size,
        matchRounds = history.size,
        rank = standings.firstOrNull { it.playerId == selfId }?.rank,
        isLastAfterFirstRound = history.firstOrNull()?.isStrictlyLast(selfId) == true,
    )
}

private fun MultiplayerRound.isStrictlyLast(playerId: String): Boolean {
    val own = results.firstOrNull { it.playerId == playerId } ?: return false
    val others = results.filter { it.playerId != playerId }
    return others.isNotEmpty() && others.all { it.points > own.points }
}

private fun MultiplayerRound.playedRound(result: MultiplayerRoundResult) =
    PlayedRound(
        targetId = targetId,
        difficulty = difficulty,
        outcome =
            when (result.outcome) {
                MultiplayerOutcome.RECOGNIZED -> StatsOutcome.RECOGNIZED
                MultiplayerOutcome.TIMED_OUT -> StatsOutcome.TIMED_OUT
                MultiplayerOutcome.WRITING_DETECTED -> StatsOutcome.WRITING_DETECTED
                MultiplayerOutcome.CONNECTION_LOST,
                MultiplayerOutcome.FORFEITED -> StatsOutcome.LEFT_EARLY
            },
        elapsedMs = result.elapsedMs,
        timeLimitMs = durationMs,
    )
