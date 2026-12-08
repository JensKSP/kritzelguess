/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerOutcome
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerUiState
import de.koehlerspeyer.games.kritzelguess.multiplayer.MultiplayerLobbyState

/**
 * After each round: the object, everyone's time-lapse (or the example when nobody made it), a Next button with the
 * automatic countdown and the standings. After the last round the standings move to the top under a trophy.
 */
@Composable
internal fun MultiplayerReveal(
    ui: MultiplayerUiState,
    lobby: MultiplayerLobbyState,
    hostNowMs: Long,
    actions: RevealActions,
) {
    val match = checkNotNull(ui.match)
    val isFinal = finalResults(match)
    var isOwnReplayShown by remember(match.matchId, match.round?.number) { mutableStateOf(false) }
    val entries = replayEntries(match, ui, hostNowMs)
    val header: @Composable () -> Unit = {
        if (isFinal) FinalHeader(match, lobby.hostId) else RoundHeader(match)
        MissingPlayersPill(ui)
    }
    val replays: @Composable () -> Unit = {
        RoundReveal(match = match, entries = entries, hasOwnReplay = ui.replays[lobby.selfId] != null) {
            isOwnReplayShown = true
        }
    }
    val standings: @Composable () -> Unit = { Standings(match) }
    if (isFinal) {
        // The final screen leads with the standings. Side by side, the buttons stay right under them and the
        // round details join the replays.
        val buttons: @Composable () -> Unit = { FinalButtons(lobby.isHost, actions) }
        val details: @Composable () -> Unit = { RoundBreakdown(match) }
        RevealLayout(
            header = header,
            narrow = listOf(standings, details, buttons, replays),
            wide = listOf(listOf(replays, details), listOf(standings, buttons)),
        )
    } else {
        // Rounds lead with the drawings and the Next button.
        val buttons: @Composable () -> Unit = {
            RoundButtons(ui = ui, lobby = lobby, hostNowMs = hostNowMs, actions = actions)
        }
        RevealLayout(
            header = header,
            narrow = listOf(replays, buttons, standings),
            wide = listOf(listOf(replays), listOf(buttons, standings)),
        )
    }
    if (isOwnReplayShown) {
        OwnReplayDialog(match, entries.filter { it.playerId == lobby.selfId }) { isOwnReplayShown = false }
    }
}

@Composable
private fun RevealLayout(
    header: @Composable () -> Unit,
    narrow: List<@Composable () -> Unit>,
    wide: List<List<@Composable () -> Unit>>,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp && maxWidth > maxHeight
        FillingScrollColumn(
            Modifier.fillMaxSize().testTag("multiplayer_reveal"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            Column(
                Modifier.widthIn(max = if (isWide) 1040.dp else 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                header()
                if (isWide) RevealColumns(wide) else narrow.forEach { it() }
            }
        }
    }
}

@Composable
private fun RevealColumns(columns: List<List<@Composable () -> Unit>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        columns.forEach { sections ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { sections.forEach { it() } }
        }
    }
}

@Composable
private fun RoundHeader(match: MultiplayerMatchState) {
    val round = match.round ?: return
    val recognized = round.recognizedCount
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(roundLabel(match), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(space = 12.dp, alignment = Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = doodleName(round.targetId),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.markerUnderline(MaterialTheme.colorScheme.secondaryContainer),
            )
            RecognizedPill(recognized = recognized, total = round.participantIds.size)
        }
    }
}

@Composable
private fun RecognizedPill(recognized: Int, total: Int) {
    StatusPill(
        if (recognized == 0) Icons.Rounded.SearchOff else Icons.Rounded.EmojiEvents,
        stringResource(R.string.mp_recognized_of, recognized, total),
        color =
            if (recognized == 0) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
    )
}

@Composable
private fun RoundReveal(
    match: MultiplayerMatchState,
    entries: List<MultiplayerReplayEntry>,
    hasOwnReplay: Boolean,
    onOwnReplay: () -> Unit,
) {
    val round = match.round ?: return
    StickerCard(Modifier.fillMaxWidth()) {
        if (round.isExampleShown) {
            SectionTitle(Icons.Rounded.SearchOff, stringResource(R.string.mp_no_success))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ExpectedDoodle(round.targetId, size = 160.dp)
            }
            if (hasOwnReplay) {
                TextButton(onClick = onOwnReplay, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Icon(Icons.Rounded.Movie, contentDescription = null)
                    Text(stringResource(R.string.mp_view_drawing), Modifier.padding(start = 8.dp))
                }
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

private fun replayEntries(
    match: MultiplayerMatchState,
    ui: MultiplayerUiState,
    hostNowMs: Long,
): List<MultiplayerReplayEntry> {
    val round = match.round ?: return emptyList()
    val effectiveNow = match.pausedAtMs ?: hostNowMs
    val replayWaitEnd =
        (round.startsAtMs ?: 0) + match.accumulatedPauseMs + round.replayDurationMs + REPLAY_BLOCKING_WAIT_MS
    return round.participantIds.map { id ->
        val result = round.results.firstOrNull { it.playerId == id }
        MultiplayerReplayEntry(
            playerId = id,
            name = match.players.firstOrNull { it.id == id }?.name.orEmpty(),
            replay = ui.replays[id],
            isRecognized = result?.outcome == MultiplayerOutcome.RECOGNIZED,
            recognitionTimeMs = result?.takeIf { it.outcome == MultiplayerOutcome.RECOGNIZED }?.elapsedMs,
            points = result?.points ?: 0,
            isWaiting = effectiveNow < replayWaitEnd,
            seat = match.seatOf(id),
        )
    }
}

internal fun finalResults(match: MultiplayerMatchState): Boolean =
    match.phase in setOf(MultiplayerMatchPhase.COMPLETE, MultiplayerMatchPhase.INTERRUPTED)

private const val REPLAY_BLOCKING_WAIT_MS = 7_250L
