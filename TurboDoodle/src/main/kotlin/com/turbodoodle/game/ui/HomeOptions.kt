/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.turbodoodle.game.R
import com.turbodoodle.game.game.GameMode
import com.turbodoodle.game.game.GameState

/** The Options button; [inlineContent] unfolds below it on narrow screens. */
@Composable
internal fun OptionsSettings(open: Boolean, onToggle: () -> Unit, inlineContent: (@Composable () -> Unit)?) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (open) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.options))
            }
            if (open && inlineContent != null) inlineContent()
        }
    }
}

/** Wide screens show the options as a card in place of the logo, next to the unchanged buttons. */
@Composable
internal fun OptionsPanel(onClose: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FillingScrollColumn(modifier, contentPadding = PaddingValues(vertical = 28.dp)) {
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.options),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.close))
                    }
                }
                Box(Modifier.padding(end = 12.dp)) { content() }
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
internal fun OptionsContent(
    state: GameState,
    onTiming: (Long, Long) -> Unit,
    onDuration: (Long) -> Unit,
    onMode: (GameMode) -> Unit,
    autoAdvanceSeconds: Int,
    onAutoAdvance: (Int) -> Unit,
    twoColumns: Boolean,
) {
    if (twoColumns) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(1f)) { ModeSettings(state, onMode) }
            Column(Modifier.weight(1f)) {
                TimingSettings(state, onTiming, onDuration, autoAdvanceSeconds, onAutoAdvance)
            }
        }
    } else {
        Column {
            ModeSettings(state, onMode)
            TimingSettings(state, onTiming, onDuration, autoAdvanceSeconds, onAutoAdvance)
        }
    }
}

@Composable
private fun ModeSettings(state: GameState, onMode: (GameMode) -> Unit) {
    Text(stringResource(R.string.game_mode_setting))
    GameMode.entries.forEach { mode ->
        Row(
            Modifier.fillMaxWidth().clickable(enabled = !state.loading) { onMode(mode) }.heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = state.gameMode == mode,
                onClick = { onMode(mode) },
                enabled = !state.loading,
            )
            Column {
                Text(modeName(mode), style = MaterialTheme.typography.bodyLarge)
                Text(
                    modeDescription(mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    Text(
        pluralStringResource(
            R.plurals.model_catalogue_note,
            state.selectedModel.classCount,
            state.selectedModel.classCount,
        ),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun TimingSettings(
    state: GameState,
    onTiming: (Long, Long) -> Unit,
    onDuration: (Long) -> Unit,
    autoAdvanceSeconds: Int,
    onAutoAdvance: (Int) -> Unit,
) {
    Text(stringResource(R.string.first_guess_setting, (state.firstGuessDelayMs / 1000).toInt()))
    Slider(
        value = state.firstGuessDelayMs / 1000f,
        onValueChange = { onTiming(kotlin.math.round(it).toLong() * 1000, state.guessIntervalMs) },
        valueRange = 0f..15f,
        steps = 14,
        modifier = Modifier.testTag("first_guess_delay"),
    )
    Text(stringResource(R.string.guess_interval_setting, (state.guessIntervalMs / 1000).toInt()))
    Slider(
        value = state.guessIntervalMs / 1000f,
        onValueChange = { onTiming(state.firstGuessDelayMs, kotlin.math.round(it).toLong() * 1000) },
        valueRange = 1f..10f,
        steps = 8,
        modifier = Modifier.testTag("guess_interval"),
    )
    Text(stringResource(R.string.round_duration_setting, (state.roundDurationMs / 1000).toInt()))
    Slider(
        value = state.roundDurationMs / 1000f,
        onValueChange = { onDuration(kotlin.math.round(it / 15).toLong() * 15000) },
        valueRange = 30f..120f,
        steps = 5,
        modifier = Modifier.testTag("round_duration"),
    )
    Text(stringResource(R.string.auto_advance_setting))
    Column(Modifier.fillMaxWidth()) {
        listOf(0, 3, 5).forEach { seconds ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onAutoAdvance(seconds) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = autoAdvanceSeconds == seconds,
                    onClick = { onAutoAdvance(seconds) },
                    modifier = Modifier.testTag("auto_advance_$seconds"),
                )
                Text(
                    if (seconds == 0) stringResource(R.string.off) else stringResource(R.string.seconds_short, seconds),
                )
            }
        }
    }
    Text(stringResource(R.string.guess_timing_note), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun modeName(mode: GameMode) =
    stringResource(
        when (mode) {
            GameMode.EASY -> R.string.mode_easy
            GameMode.MEDIUM -> R.string.mode_medium
            GameMode.DIFFICULT -> R.string.mode_difficult
            GameMode.INCREASING -> R.string.mode_increasing
            GameMode.RANDOM -> R.string.mode_random
        },
    )

@Composable
private fun modeDescription(mode: GameMode) =
    stringResource(
        when (mode) {
            GameMode.EASY -> R.string.mode_easy_description
            GameMode.MEDIUM -> R.string.mode_medium_description
            GameMode.DIFFICULT -> R.string.mode_difficult_description
            GameMode.INCREASING -> R.string.mode_increasing_description
            GameMode.RANDOM -> R.string.mode_random_description
        },
    )
