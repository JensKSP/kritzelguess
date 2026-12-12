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
import de.koehlerspeyer.games.kritzelguess.game.isDemoInUse
import kotlinx.coroutines.launch

/** Records this device's part of each nearby match in Player 1's statistics. Demo rounds never count. */
internal fun MultiplayerViewModel.recordPlayerStats(recorder: PlayerStatsRecorder) {
    val observer = MatchStatsObserver { played -> if (!game.state.value.isDemoInUse) recorder.record(played) }
    viewModelScope.launch {
        state.collect { ui ->
            val selfId = ui.match?.statsPlayerId(lobbyId = lobby.value.selfId, cachedOwnerId = resultCache.ownerId)
            observer.observe(ui.match, selfId)
        }
    }
}

/** This device's player: a match restored after the app was closed keeps the ID it was cached with. */
internal fun MultiplayerMatchState.statsPlayerId(lobbyId: String, cachedOwnerId: String?): String? =
    listOf(lobbyId, cachedOwnerId).firstOrNull { id -> players.any { it.id == id } }

/**
 * Watches nearby matches. Each match counts once: as finished when its final outcome is committed, or as ended early
 * when it disappears or another match replaces it before that.
 */
internal class MatchStatsObserver(private val record: (PlayedGame) -> Unit) {
    private var progress: MatchProgress? = null
    private var recordedMatchId: String? = null

    fun observe(match: MultiplayerMatchState?, selfId: String?) {
        val previous = progress
        if (previous != null && previous.matchId != match?.matchId) {
            progress = null
            recordOnce(previous, isFinished = false)
        }
        if (match == null || selfId == null || match.players.none { it.id == selfId }) return
        val current = progress ?: MatchProgress(match.matchId, selfId).also { progress = it }
        current.add(match)
        if (match.isFinalOutcomeCommitted) recordOnce(current, isFinished = true)
    }

    private fun recordOnce(progress: MatchProgress, isFinished: Boolean) {
        if (progress.matchId == recordedMatchId) return
        recordedMatchId = progress.matchId
        progress.playedGame(isFinished)?.let(record)
    }
}

/**
 * Collects one player's finished rounds as snapshots arrive. Guests receive only the latest rounds of the history, so
 * the final snapshot alone would lose the earlier ones.
 */
internal class MatchProgress(val matchId: String, private val selfId: String) {
    private val rounds = sortedMapOf<Int, PlayedRound>()
    private var latest: MultiplayerMatchState? = null
    private var finishedRounds = 0
    private var isLastAfterFirstRound = false

    fun add(match: MultiplayerMatchState) {
        latest = match
        match.history
            .filter { it.isFinalized }
            .forEach { round ->
                finishedRounds = maxOf(a = finishedRounds, b = round.number)
                if (round.number == 1) isLastAfterFirstRound = round.isStrictlyLast(selfId)
                round.results
                    .firstOrNull { it.playerId == selfId }
                    ?.let { rounds[round.number] = round.playedRound(it) }
            }
    }

    /** The part of the match played by this device's player, or null before any snapshot arrived. */
    fun playedGame(isFinished: Boolean): PlayedGame? = latest?.let { match ->
        PlayedGame(
            key = "match:$matchId",
            mode = PlayMode.NEARBY,
            format = match.settings.format,
            gameMode = match.settings.mode,
            rounds = rounds.values.toList(),
            isFinished = isFinished,
            score = match.players.firstOrNull { it.id == selfId }?.totalPoints ?: 0,
            playerCount = match.players.size,
            matchRounds = finishedRounds,
            rank = match.standings.firstOrNull { it.playerId == selfId }?.rank,
            isLastAfterFirstRound = isLastAfterFirstRound,
        )
    }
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
