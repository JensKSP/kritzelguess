/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import kotlin.math.round

private const val DURATION_STEP_SECONDS = 15
private const val DURATION_STEP_MS = 15_000L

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
        val shape = RoundedCornerShape(26.dp)
        Surface(
            modifier = Modifier.fillMaxWidth().comicShadow(shape, LocalDoodlePalette.current.shadow, 6.dp),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = inkBorder(),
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
internal fun OptionsContent(
    state: GameState,
    twoColumns: Boolean,
    preferences: HomePreferences,
) {
    if (twoColumns) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(1f)) { ModeSettings(state, preferences.onMode) }
            Column(Modifier.weight(1f)) {
                TimingSettings(
                    state = state,
                    onDuration = preferences.onDuration,
                    autoAdvanceSeconds = preferences.autoAdvanceSeconds,
                    onAutoAdvance = preferences.onAutoAdvance,
                )
            }
        }
    } else {
        Column {
            ModeSettings(state, preferences.onMode)
            TimingSettings(
                state = state,
                onDuration = preferences.onDuration,
                autoAdvanceSeconds = preferences.autoAdvanceSeconds,
                onAutoAdvance = preferences.onAutoAdvance,
            )
        }
    }
}

@Composable
private fun ModeSettings(state: GameState, onMode: (GameMode) -> Unit) {
    Text(stringResource(R.string.game_mode_setting))
    GameMode.entries.forEach { mode ->
        Row(
            Modifier.fillMaxWidth().clickable(enabled = !state.isLoading) { onMode(mode) }.heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = state.gameMode == mode,
                onClick = { onMode(mode) },
                enabled = !state.isLoading,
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
            id = R.plurals.model_catalogue_note,
            count = state.selectedModel.classCount,
            state.selectedModel.classCount,
        ),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun TimingSettings(
    state: GameState,
    onDuration: (Long) -> Unit,
    autoAdvanceSeconds: Int,
    onAutoAdvance: (Int) -> Unit,
) {
    Text(stringResource(R.string.first_guess_setting, (state.firstGuessDelayMs / MILLIS_PER_SECOND).toInt()))
    Text(stringResource(R.string.guess_interval_setting, (state.guessIntervalMs / MILLIS_PER_SECOND).toInt()))
    Text(stringResource(R.string.round_duration_setting, (state.roundDurationMs / MILLIS_PER_SECOND).toInt()))
    Slider(
        value = state.roundDurationMs / MILLIS_PER_SECOND.toFloat(),
        onValueChange = { onDuration(round(it / DURATION_STEP_SECONDS).toLong() * DURATION_STEP_MS) },
        valueRange = 30f..120f,
        steps = 5,
        modifier = Modifier.testTag("round_duration"),
    )
    Text(stringResource(R.string.starting_points_setting, state.roundMaximumScore))
    Text(stringResource(R.string.auto_advance_setting))
    Column(Modifier.fillMaxWidth()) {
        AUTO_ADVANCE_DELAYS.forEach { seconds ->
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
