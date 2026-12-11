/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import kotlin.math.round

private const val DURATION_STEP_SECONDS = 15
private const val DURATION_STEP_MS = 15_000L

/** The Options button; it shares a row with the music switch, so it is as tall. */
@Composable
internal fun OptionsButton(open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (open) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        TextButton(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("options_button"),
        ) {
            Text(stringResource(R.string.options))
        }
    }
}

/** Phones show the options as a dialog, so opening them never pushes the home screen past one page. */
@Composable
internal fun OptionsDialog(onClose: () -> Unit, onParents: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.options)) },
        // Scrolling is only a fallback for very small screens or large font sizes.
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onParents, modifier = Modifier.testTag("options_parents")) {
                    Text(stringResource(R.string.parent_open))
                }
                TextButton(onClick = onClose, modifier = Modifier.testTag("close_options")) {
                    Text(stringResource(R.string.close))
                }
            }
        },
    )
}

/** Wide screens show the options as a card in place of the logo, next to the unchanged buttons. */
@Composable
internal fun OptionsPanel(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onParents: () -> Unit,
    content: @Composable () -> Unit,
) {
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
                    IconButton(onClick = onParents, modifier = Modifier.testTag("options_parents")) {
                        Icon(Icons.Rounded.Lock, stringResource(R.string.parent_open))
                    }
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
internal fun OptionsContent(state: GameState, twoColumns: Boolean, preferences: HomePreferences) {
    if (twoColumns) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeSettings(state, preferences.onMode)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimingSettings(state, preferences)
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeSettings(state, preferences.onMode)
            TimingSettings(state, preferences)
        }
    }
}

@Composable
private fun ModeSettings(state: GameState, onMode: (GameMode) -> Unit) {
    LanguageSettings()
    if (!state.isAllYouCanDraw) DifficultySelector(state, onMode)
}

@Composable
internal fun DifficultySelector(state: GameState, onMode: (GameMode) -> Unit) {
    Text(stringResource(R.string.game_mode_setting), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GameMode.entries
            .filter { !state.isAllYouCanDraw || it.fixedModel != null }
            .forEach { mode ->
                FilterChip(
                    selected = state.gameMode == mode,
                    onClick = { onMode(mode) },
                    label = { Text(modeName(mode)) },
                    enabled = !state.isLoading,
                    modifier = Modifier.testTag("mode_${mode.name.lowercase()}"),
                )
            }
    }
    Text(
        modeDescription(state.gameMode),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TimingSettings(state: GameState, preferences: HomePreferences) {
    Text(
        stringResource(R.string.round_duration_setting, (state.roundDurationMs / MILLIS_PER_SECOND).toInt()),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
    )
    val seconds = state.roundDurationMs / MILLIS_PER_SECOND.toFloat()
    val sliderState = rememberSliderState(value = seconds, steps = 5, trackRange = 30f..120f)
    SideEffect { sliderState.value = seconds }
    Slider(
        state = sliderState,
        onValueChange = { preferences.onDuration(round(it / DURATION_STEP_SECONDS).toLong() * DURATION_STEP_MS) },
        modifier = Modifier.testTag("round_duration"),
    )
    Text(
        listOfNotNull(
                if (state.isAllYouCanDraw) {
                    null
                } else {
                    stringResource(R.string.starting_points_setting, state.roundMaximumScore)
                },
                stringResource(R.string.first_guess_setting, (state.firstGuessDelayMs / MILLIS_PER_SECOND).toInt()),
                stringResource(R.string.guess_interval_setting, (state.guessIntervalMs / MILLIS_PER_SECOND).toInt()),
            )
            .joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
    )
    AutoAdvanceSettings(preferences)
}

@Composable
private fun AutoAdvanceSettings(preferences: HomePreferences) {
    Text(
        stringResource(R.string.auto_advance_setting),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        AUTO_ADVANCE_DELAYS.forEachIndexed { index, seconds ->
            SegmentedButton(
                selected = preferences.autoAdvanceSeconds == seconds,
                onClick = { preferences.onAutoAdvance(seconds) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = AUTO_ADVANCE_DELAYS.size),
                modifier = Modifier.testTag("auto_advance_$seconds"),
            ) {
                Text(
                    if (seconds == 0) stringResource(R.string.off) else stringResource(R.string.seconds_short, seconds),
                )
            }
        }
    }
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
