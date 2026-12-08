/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerStanding
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

@Composable
internal fun MultiplayerReveal(
    controller: MultiplayerViewModel,
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    onLeave: () -> Unit,
) {
    val match = checkNotNull(ui.match)
    val round = match.round
    var isOwnReplayShown by remember(match.matchId, round?.number) { mutableStateOf(false) }
    val entries = replayEntries(match, ui, hostNowMs)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("multiplayer_reveal"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(matchTitle(match)), style = MaterialTheme.typography.headlineSmall)
        MultiplayerFinalSummary(match, lobby.hostId)
        MultiplayerRoundReveal(match = match, entries = entries, hasOwnReplay = ui.replays[lobby.selfId] != null) {
            isOwnReplayShown = true
        }
        MultiplayerStandings(match)
        MultiplayerParticipantStrip(match)
        match.phaseDeadlineAtMs?.let { deadline ->
            if (!finalResults(match) && !match.isMatchFinished) {
                val current = match.pausedAtMs ?: hostNowMs
                val seconds = ((deadline - current).coerceAtLeast(0) + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
                Text(stringResource(R.string.mp_auto_continue, seconds.toInt()))
            }
        }
        MultiplayerRevealActions(controller = controller, ui = ui, lobby = lobby, onLeave = onLeave)
    }
    if (isOwnReplayShown) {
        AlertDialog(
            onDismissRequest = { isOwnReplayShown = false },
            text = {
                CompositionLocalProvider(LocalMultiplayerReplayPause provides match.isPaused) {
                    MultiplayerReplayGrid(entries.filter { it.playerId == lobby.selfId })
                }
            },
            confirmButton = {
                TextButton(onClick = { isOwnReplayShown = false }) { Text(stringResource(R.string.close)) }
            },
        )
    }
}

private fun replayEntries(
    match: MultiplayerMatchState,
    ui: MultiplayerUiState,
    hostNowMs: Long,
): List<MultiplayerReplayEntry> {
    val round = match.round ?: return emptyList()
    val effectiveNow = match.pausedAtMs ?: hostNowMs
    return round.participantIds.map { id ->
        val result = round.results.firstOrNull { it.playerId == id }
        MultiplayerReplayEntry(
            playerId = id,
            name = match.players.firstOrNull { it.id == id }?.name.orEmpty(),
            replay = ui.replays[id],
            isRecognized = result?.outcome == MultiplayerOutcome.RECOGNIZED,
            recognitionTimeMs = result?.takeIf { it.outcome == MultiplayerOutcome.RECOGNIZED }?.elapsedMs,
            points = result?.points ?: 0,
            isWaiting =
                effectiveNow <
                    (round.startsAtMs ?: 0) +
                        match.accumulatedPauseMs +
                        round.replayDurationMs +
                        REPLAY_BLOCKING_WAIT_MS,
        )
    }
}

private fun matchTitle(match: MultiplayerMatchState): Int =
    when (match.phase) {
        MultiplayerMatchPhase.INTERRUPTED -> R.string.mp_interrupted
        MultiplayerMatchPhase.COMPLETE -> R.string.mp_match_results
        MultiplayerMatchPhase.PREPARING,
        MultiplayerMatchPhase.COUNTDOWN,
        MultiplayerMatchPhase.DRAWING,
        MultiplayerMatchPhase.COLLECTING,
        MultiplayerMatchPhase.REVEAL -> R.string.mp_reveal
    }

private fun finalResults(match: MultiplayerMatchState): Boolean =
    match.phase in setOf(MultiplayerMatchPhase.COMPLETE, MultiplayerMatchPhase.INTERRUPTED)

@Composable
private fun MultiplayerRoundReveal(
    match: MultiplayerMatchState,
    entries: List<MultiplayerReplayEntry>,
    hasOwnReplay: Boolean,
    onOwnReplay: () -> Unit,
) {
    match.round?.let { round ->
        Text(
            if (match.settings.format == GameFormat.POINTS_CHALLENGE) {
                stringResource(R.string.round_label, round.number, match.settings.rounds)
            } else {
                stringResource(R.string.mp_survival_round, round.number)
            },
        )
        Text(doodleName(round.targetId), style = MaterialTheme.typography.headlineMedium)
        if (round.isExampleShown) {
            Text(stringResource(R.string.mp_no_success))
            ExpectedDoodle(round.targetId)
            if (hasOwnReplay) {
                TextButton(onClick = onOwnReplay) { Text(stringResource(R.string.mp_view_drawing)) }
            }
        } else {
            CompositionLocalProvider(LocalMultiplayerReplayPause provides match.isPaused) {
                MultiplayerReplayGrid(
                    entries = entries,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                    playbackKey = "${match.matchId}:${round.number}",
                    roundDurationMs = round.replayDurationMs,
                    showPoints = match.settings.format == GameFormat.POINTS_CHALLENGE,
                )
            }
        }
    }
}

@Composable
private fun MultiplayerRevealActions(
    controller: MultiplayerViewModel,
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    onLeave: () -> Unit,
) {
    val match = checkNotNull(ui.match)
    if (!finalResults(match) && (match.isMatchFinished || match.activePlayers.any { it.id == lobby.selfId })) {
        Button(
            onClick = controller::next,
            enabled = !match.isPaused && (match.isMatchFinished || lobby.selfId !in ui.ready),
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_next"),
        ) {
            val label =
                when {
                    match.isMatchFinished -> R.string.mp_match_results
                    lobby.selfId in ui.ready -> R.string.mp_ready
                    else -> R.string.mp_next_ready
                }
            Text(stringResource(label))
        }
    }
    if (finalResults(match) && lobby.isHost) {
        Button(
            onClick = controller::returnToLobby,
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_return_lobby"),
        ) {
            Text(stringResource(R.string.mp_return_lobby))
        }
    }
    if (finalResults(match) && !lobby.isHost) {
        Text(stringResource(R.string.mp_wait_host))
    }
    OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.mp_leave)) }
}

@Composable
private fun MultiplayerStandings(match: MultiplayerMatchState) {
    match.standings.forEach { standing ->
        val player = match.players.first { it.id == standing.playerId }
        MultiplayerStandingRow(player.name, standing, match.settings.format == GameFormat.POINTS_CHALLENGE)
        if (match.settings.format == GameFormat.ALL_YOU_CAN_DRAW && player.eliminatedRound != null) {
            Text(stringResource(R.string.mp_elimination_round, player.eliminatedRound))
        }
    }
}

@Composable
private fun MultiplayerStandingRow(name: String, standing: MultiplayerStanding, pointsMode: Boolean) {
    val rankedName = standing.rank?.let { "$it. $name" } ?: name
    val score = if (pointsMode) standing.points else standing.completedRounds
    val scoreText = stringResource(if (pointsMode) R.string.points_label else R.string.streak_score, score)
    val text = if (standing.rank == null) stringResource(R.string.mp_forfeited) else scoreText
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(rankedName)
        Text(text)
    }
}

private const val REPLAY_BLOCKING_WAIT_MS = 7_250L
