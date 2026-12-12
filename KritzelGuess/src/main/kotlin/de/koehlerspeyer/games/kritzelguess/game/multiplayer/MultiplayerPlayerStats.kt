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

/**
 * Records this device's part of each nearby match in Player 1's statistics. Demo games need no check here because
 * `NetworkRoundBridge.start` never starts a nearby round with the demo classifier.
 */
internal fun MultiplayerViewModel.recordPlayerStats(recorder: PlayerStatsRecorder, progress: MatchRoundsStore) {
    val observer = MatchStatsObserver(progress) { recorder.record(it) }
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

/** Keeps the collected rounds of the match in progress, so a match restored after the app was closed keeps them. */
internal interface MatchRoundsStore {
    fun load(): MatchRounds?

    fun save(rounds: MatchRounds?)
}

/** One player's finished rounds of a nearby match by round number, collected until the match is recorded. */
internal data class MatchRounds(
    val matchId: String,
    val played: Map<Int, PlayedRound> = emptyMap(),
    val finishedRounds: Int = 0,
    val isLastAfterFirstRound: Boolean = false,
)

/**
 * Watches nearby matches. Each match counts once: as finished when its final outcome is committed, or as ended early
 * when it disappears or another match replaces it before that.
 */
internal class MatchStatsObserver(private val store: MatchRoundsStore, private val record: (PlayedGame) -> Unit) {
    private var current: ObservedMatch? = null
    private var recordedMatchId: String? = null

    fun observe(match: MultiplayerMatchState?, selfId: String?) {
        val previous = current
        if (previous != null && previous.match.matchId != match?.matchId) {
            current = null
            recordOnce(previous, isFinished = false)
        }
        if (match == null || selfId == null || match.players.none { it.id == selfId }) return
        val before =
            current?.collected ?: store.load()?.takeIf { it.matchId == match.matchId } ?: MatchRounds(match.matchId)
        val collected = before.with(match, selfId)
        if (collected != before && match.matchId != recordedMatchId) store.save(collected)
        val observed = ObservedMatch(match, selfId, collected).also { current = it }
        if (match.isFinalOutcomeCommitted) recordOnce(observed, isFinished = true)
    }

    private fun recordOnce(observed: ObservedMatch, isFinished: Boolean) {
        if (observed.match.matchId == recordedMatchId) return
        recordedMatchId = observed.match.matchId
        store.save(null)
        record(observed.playedGame(isFinished))
    }
}

private data class ObservedMatch(val match: MultiplayerMatchState, val selfId: String, val collected: MatchRounds)

/** Adds the finished rounds of a snapshot. Guests receive only the latest rounds of the history, so they add up. */
internal fun MatchRounds.with(match: MultiplayerMatchState, selfId: String): MatchRounds =
    match.history
        .filter { it.isFinalized }
        .fold(this) { collected, round ->
            val own = round.results.firstOrNull { it.playerId == selfId }
            collected.copy(
                played =
                    if (own == null) collected.played else collected.played + (round.number to round.playedRound(own)),
                finishedRounds = maxOf(a = collected.finishedRounds, b = round.number),
                isLastAfterFirstRound =
                    if (round.number == 1) round.isStrictlyLast(selfId) else collected.isLastAfterFirstRound,
            )
        }

private fun ObservedMatch.playedGame(isFinished: Boolean) =
    PlayedGame(
        key = "match:${match.matchId}",
        mode = PlayMode.NEARBY,
        format = match.settings.format,
        gameMode = match.settings.mode,
        rounds = collected.played.toSortedMap().values.toList(),
        isFinished = isFinished,
        score = match.players.firstOrNull { it.id == selfId }?.totalPoints ?: 0,
        playerCount = match.players.size,
        matchRounds = collected.finishedRounds,
        rank = match.standings.firstOrNull { it.playerId == selfId }?.rank,
        isLastAfterFirstRound = collected.isLastAfterFirstRound,
    )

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
