/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEventType
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import kotlinx.coroutines.launch

private const val REPLAY_PLAYBACK_MS = 10_000
private const val MAX_REPLAY_PLAYERS = 4
private const val THREE_IN_A_ROW = 3
private val MIN_REPLAY_CARD_WIDTH = 140.dp
internal val LocalMultiplayerReplayPause = staticCompositionLocalOf { false }

internal data class MultiplayerReplayEntry(
    val playerId: String,
    val name: String,
    val replay: DrawingReplay?,
    val isRecognized: Boolean,
    val recognitionTimeMs: Long? = null,
    val points: Int = 0,
    val isWaiting: Boolean = false,
    val seat: Int = 0,
    val symbol: PlayerSymbol = PlayerSymbol.HAT,
)

/** The caller keys playback by round; late replay arrivals join the existing shared timeline. */
@Composable
internal fun MultiplayerReplayGrid(
    entries: List<MultiplayerReplayEntry>,
    modifier: Modifier = Modifier,
    playbackKey: Any = Unit,
    roundDurationMs: Long = entries.maxOfOrNull { it.replay?.durationMs ?: 0L } ?: 0L,
    showPoints: Boolean = true,
) {
    val playback =
        rememberReplayPlayback(playbackKey = playbackKey, isExternallyPaused = LocalMultiplayerReplayPause.current)
    var expandedId by remember(playbackKey) { mutableStateOf<String?>(null) }
    val timeMs = (roundDurationMs.coerceAtLeast(1L) * playback.progress).toLong()
    Column(modifier.testTag("multiplayer_replay_grid"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReplayControls(playback)
        // Dispose the grid's playback/path caches while a full-screen renderer is open.
        if (expandedId == null) {
            ReplayCards(entries, timeMs, showPoints) { expandedId = it }
        }
    }
    entries
        .firstOrNull { it.playerId == expandedId }
        ?.let { entry ->
            ReplayDialog(
                entry = entry,
                timeMs = timeMs,
                showPoints = showPoints,
                playback = playback,
                onDismiss = { expandedId = null },
            )
        }
}

private data class ReplayPlayback(
    val isPlaying: Boolean,
    val progress: Float,
    val onToggle: () -> Unit,
    val onRestart: () -> Unit,
    val areControlsEnabled: Boolean,
)

@Composable
private fun rememberReplayPlayback(playbackKey: Any, isExternallyPaused: Boolean): ReplayPlayback {
    val progress = remember(playbackKey) { Animatable(0f) }
    var isPlaying by remember(playbackKey) { mutableStateOf(true) }
    var restartGeneration by remember(playbackKey) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(progress, Triple(first = isPlaying, second = restartGeneration, third = isExternallyPaused)) {
        if (isPlaying && !isExternallyPaused && progress.value < 1f) {
            val remaining = ((1f - progress.value) * REPLAY_PLAYBACK_MS).toInt().coerceAtLeast(1)
            progress.animateTo(1f, tween(remaining, easing = LinearEasing))
            isPlaying = false
        }
    }
    val onRestart: () -> Unit = {
        if (!isExternallyPaused) {
            scope.launch {
                progress.snapTo(0f)
                restartGeneration++
                isPlaying = true
            }
        }
    }
    val onToggle: () -> Unit = {
        if (!isExternallyPaused) {
            if (progress.value >= 1f) {
                onRestart()
            } else {
                isPlaying = !isPlaying
            }
        }
    }
    return ReplayPlayback(
        isPlaying = isPlaying,
        progress = progress.value,
        onToggle = onToggle,
        onRestart = onRestart,
        areControlsEnabled = !isExternallyPaused,
    )
}

@Composable
private fun ReplayCards(
    entries: List<MultiplayerReplayEntry>,
    timeMs: Long,
    showPoints: Boolean,
    onExpand: (String) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Everyone's drawing side by side: two in a row, four as a 2×2 quad view, three in one row when each still
        // gets a useful width. A single replay spans the width.
        val fitting = (maxWidth / MIN_REPLAY_CARD_WIDTH).toInt().coerceAtLeast(1)
        val count = entries.size.coerceIn(minimumValue = 1, maximumValue = MAX_REPLAY_PLAYERS)
        val columns = (if (count == THREE_IN_A_ROW) count else count.coerceAtMost(2)).coerceAtMost(fitting)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entries.take(MAX_REPLAY_PLAYERS).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { entry ->
                        ReplayCard(
                            entry = entry,
                            timeMs = timeMs,
                            showPoints = showPoints,
                            modifier = Modifier.weight(1f),
                        ) {
                            onExpand(entry.playerId)
                        }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ReplayControls(playback: ReplayPlayback) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                stringResource(R.string.multiplayer_replay_title),
                Modifier.weight(1f).padding(start = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            FilledTonalIconButton(
                onClick = playback.onToggle,
                enabled = playback.areControlsEnabled,
                modifier = Modifier.testTag("multiplayer_replay_pause"),
            ) {
                Icon(
                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(
                        if (playback.isPlaying) R.string.multiplayer_replay_pause else R.string.multiplayer_replay_play,
                    ),
                )
            }
            FilledTonalIconButton(
                onClick = playback.onRestart,
                enabled = playback.areControlsEnabled,
                modifier = Modifier.testTag("multiplayer_replay_restart"),
            ) {
                Icon(Icons.Rounded.Replay, stringResource(R.string.multiplayer_replay_restart))
            }
        }
        LinearProgressIndicator(progress = { playback.progress }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ReplayCard(
    entry: MultiplayerReplayEntry,
    timeMs: Long,
    showPoints: Boolean,
    modifier: Modifier,
    onExpand: () -> Unit,
) {
    // Nothing to enlarge when the replay is missing or has no strokes, so those cards neither open nor show the hint.
    val replay = entry.replay
    val isHidden = LocalHiddenReplays.current?.isHidden(entry.playerId) == true
    val isExpandable =
        remember(replay) { replay != null && replay.events.any { it.type == DrawingReplayEventType.BEGIN } } &&
            !isHidden
    Surface(
        modifier = modifier.testTag("multiplayer_replay_${entry.playerId}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = inkBorder(1.5.dp),
    ) {
        Column(
            Modifier.clickable(
                    enabled = isExpandable,
                    onClickLabel = stringResource(R.string.multiplayer_replay_expand, entry.name),
                    onClick = onExpand,
                )
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerAvatar(name = entry.name, seat = entry.seat, symbol = entry.symbol, status = null, size = 28.dp)
                Text(
                    text = entry.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isExpandable) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isHidden) {
                HiddenReplayPlaceholder(playerId = entry.playerId, name = entry.name, aspectRatio = REPLAY_CARD_ASPECT)
            } else {
                ReplayImage(entry, timeMs)
            }
            ReplayOutcome(entry, showPoints)
        }
    }
}

@Composable
private fun ReplayImage(entry: MultiplayerReplayEntry, timeMs: Long) {
    val replay = entry.replay
    if (replay == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(REPLAY_CARD_ASPECT), contentAlignment = Alignment.Center) {
            val label =
                if (entry.isWaiting) {
                    R.string.multiplayer_replay_loading
                } else {
                    R.string.multiplayer_replay_unavailable
                }
            Text(stringResource(label))
        }
    } else if (remember(replay) { replay.events.none { it.type == DrawingReplayEventType.BEGIN } }) {
        Box(Modifier.fillMaxWidth().aspectRatio(REPLAY_CARD_ASPECT), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.multiplayer_replay_empty))
        }
    } else {
        ReplayAvailableImage(entry, replay, timeMs)
    }
}

@Composable
private fun ReplayAvailableImage(entry: MultiplayerReplayEntry, replay: DrawingReplay, timeMs: Long) {
    val recognizedAt = entry.recognitionTimeMs ?: replay.durationMs
    Box {
        Surface(shape = MaterialTheme.shapes.small, color = Paper) {
            MultiplayerReplayDrawing(replay, timeMs, Modifier.fillMaxWidth().aspectRatio(REPLAY_CARD_ASPECT))
        }
        if (entry.isRecognized && timeMs >= recognizedAt) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.multiplayer_replay_recognized),
                tint = SuccessGreen,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp),
            )
        }
    }
    if (replay.isIncomplete) {
        Text(stringResource(R.string.multiplayer_replay_incomplete), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ReplayOutcome(entry: MultiplayerReplayEntry, showPoints: Boolean) {
    // One line: a stopwatch with the recognition time, or just a cross; points on the right in Points challenge.
    // The green stamp on the drawing already says "recognized", so the line does not repeat the tick.
    // The icon always names the outcome for screen readers, so the time can stay a bare number.
    val time = entry.recognitionTimeMs?.takeIf { entry.isRecognized }
    val icon =
        when {
            !entry.isRecognized -> Icons.Rounded.Cancel
            time != null -> Icons.Rounded.Timer
            else -> Icons.Rounded.CheckCircle
        }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            imageVector = icon,
            contentDescription =
                stringResource(
                    if (entry.isRecognized) {
                        R.string.multiplayer_replay_recognized
                    } else {
                        R.string.multiplayer_replay_not_recognized
                    },
                ),
            tint = if (entry.isRecognized) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = time?.let { stringResource(R.string.time_value, it / MILLIS_PER_SECOND.toFloat()) }.orEmpty(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showPoints) {
            Text(stringResource(R.string.points_label, entry.points), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ReplayDialog(
    entry: MultiplayerReplayEntry,
    timeMs: Long,
    showPoints: Boolean,
    playback: ReplayPlayback,
    onDismiss: () -> Unit,
) {
    OpenDialogs.Counted()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().padding(12.dp), shape = MaterialTheme.shapes.large, border = inkBorder()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entry.name, style = MaterialTheme.typography.headlineSmall)
                ReplayOutcome(entry, showPoints)
                ReplayControls(playback)
                entry.replay?.let { MultiplayerReplayDrawing(it, timeMs, Modifier.fillMaxWidth().weight(1f)) }
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    HideReplayButton(playerId = entry.playerId, name = entry.name, onHidden = onDismiss)
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("multiplayer_replay_close")) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

// Cards are a little wider than tall so a full round, its Next button included, fits on a phone.
private const val REPLAY_CARD_ASPECT = 4f / 3f
