/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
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
    /** The latest recorded match. Unlike the statistics' key list, it outlasts any number of newer local games. */
    val recordedMatchId: String?

    fun load(): MatchRounds?

    fun save(rounds: MatchRounds)

    /** Drops the collected rounds once their match is recorded. */
    fun markRecorded(matchId: String)
}

/** One player's finished rounds of a nearby match by round number, collected until the match is recorded. */
internal data class MatchRounds(
    val matchId: String,
    val format: GameFormat,
    val gameMode: GameMode,
    val playerCount: Int,
    val played: Map<Int, PlayedRound> = emptyMap(),
    val finishedRounds: Int = 0,
    val isLastAfterFirstRound: Boolean = false,
)

/**
 * A new app process has no live nearby match, so rounds that a closed app collected belong to a match that ended early.
 * Recording them at startup keeps them in order before any newer game.
 */
internal fun recordAbandonedMatch(store: MatchRoundsStore, recorder: PlayerStatsRecorder) {
    val abandoned = store.load() ?: return
    if (abandoned.matchId != store.recordedMatchId) recorder.record(abandoned.playedGame(isFinished = false))
    store.markRecorded(abandoned.matchId)
}

/**
 * Watches nearby matches. Each match counts once: as finished when its final outcome is committed, or as ended early
 * when it disappears or another match replaces it before that.
 */
internal class MatchStatsObserver(private val store: MatchRoundsStore, private val record: (PlayedGame) -> Unit) {
    private var current: ObservedMatch? = null

    fun observe(match: MultiplayerMatchState?, selfId: String?) {
        val previous = current
        if (previous != null && previous.match.matchId != match?.matchId) {
            current = null
            recordOnce(previous, isFinished = false)
        }
        if (match == null || selfId == null || match.players.none { it.id == selfId }) return
        val before = current?.collected ?: store.load()?.takeIf { it.matchId == match.matchId } ?: match.emptyRounds()
        val collected = before.with(match, selfId)
        if (collected != before && match.matchId != store.recordedMatchId) store.save(collected)
        val observed = ObservedMatch(match, selfId, collected).also { current = it }
        if (match.isFinalOutcomeCommitted) recordOnce(observed, isFinished = true)
    }

    private fun recordOnce(observed: ObservedMatch, isFinished: Boolean) {
        val matchId = observed.match.matchId
        if (matchId == store.recordedMatchId) return
        val self = observed.selfId
        record(
            observed.collected.playedGame(
                isFinished = isFinished,
                score = observed.match.players.firstOrNull { it.id == self }?.totalPoints ?: 0,
                rank = observed.match.standings.firstOrNull { it.playerId == self }?.rank,
            ),
        )
        store.markRecorded(matchId)
    }
}

private data class ObservedMatch(val match: MultiplayerMatchState, val selfId: String, val collected: MatchRounds)

private fun MultiplayerMatchState.emptyRounds() =
    MatchRounds(matchId = matchId, format = settings.format, gameMode = settings.mode, playerCount = players.size)

/**
 * Adds the rounds of a snapshot that finished after the collected ones. Guests receive only the latest rounds of the
 * history, so they add up over the snapshots.
 */
internal fun MatchRounds.with(match: MultiplayerMatchState, selfId: String): MatchRounds {
    val added = match.history.filter { it.isFinalized && it.number > finishedRounds }
    if (added.isEmpty()) return this
    val own = added.mapNotNull { round ->
        round.results.firstOrNull { it.playerId == selfId }?.let { round.number to round.playedRound(it) }
    }
    return copy(
        played = played + own,
        finishedRounds = added.maxOf { it.number },
        isLastAfterFirstRound = added.firstOrNull { it.number == 1 }?.isStrictlyLast(selfId) ?: isLastAfterFirstRound,
    )
}

internal fun MatchRounds.playedGame(isFinished: Boolean, score: Int = 0, rank: Int? = null) =
    PlayedGame(
        key = "match:$matchId",
        mode = PlayMode.NEARBY,
        format = format,
        gameMode = gameMode,
        rounds = played.toSortedMap().values.toList(),
        isFinished = isFinished,
        score = score,
        playerCount = playerCount,
        matchRounds = finishedRounds,
        rank = rank,
        isLastAfterFirstRound = isLastAfterFirstRound,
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
