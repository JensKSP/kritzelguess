/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.DRAWING_TIME_PERCENT
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.drawingTimeMs
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.text.NumberFormat
import kotlin.math.roundToInt

internal fun modeLabel(mode: GameMode): Int =
    when (mode) {
        GameMode.EASY -> R.string.mode_easy
        GameMode.MEDIUM -> R.string.mode_medium
        GameMode.DIFFICULT -> R.string.mode_difficult
        GameMode.INCREASING -> R.string.mode_increasing
        GameMode.RANDOM -> R.string.mode_random
    }

@Composable
internal fun DifficultySelector(format: GameFormat, selected: GameMode, onSelect: (GameMode) -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge
    Column {
        Text(stringResource(R.string.game_mode_setting), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = 3, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameMode.entries
                .filter { format == GameFormat.POINTS_CHALLENGE || it.fixedModel != null }
                .forEach { mode ->
                    val name = stringResource(modeLabel(mode))
                    val width =
                        measurer.measure(name, style, maxLines = 1).size.width + with(density) { 32.dp.roundToPx() }
                    FilterChip(
                        selected = selected == mode,
                        onClick = { onSelect(mode) },
                        label = {
                            Text(
                                text = name,
                                maxLines = 1,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                                autoSize =
                                    TextAutoSize.StepBased(
                                        minFontSize = 12.sp,
                                        maxFontSize = style.fontSize,
                                    ),
                            )
                        },
                        modifier = Modifier.weight(width.toFloat()).testTag("mode_${mode.name.lowercase()}"),
                    )
                }
        }
    }
}

@Composable
internal fun ModeDescription(mode: GameMode, percent: Int) {
    val format = secondsFormat()
    val levels = mode.fixedModel?.let { listOf(it) } ?: DrawingDifficulty.entries
    val separator = if (mode == GameMode.RANDOM) " / " else " → "
    val times =
        levels.joinToString(separator) { format.format(it.drawingTimeMs(percent) / MILLIS_PER_SECOND.toDouble()) }
    val description =
        when (mode) {
            GameMode.EASY -> R.string.mode_easy_description
            GameMode.MEDIUM -> R.string.mode_medium_description
            GameMode.DIFFICULT -> R.string.mode_difficult_description
            GameMode.INCREASING -> R.string.mode_increasing_description
            GameMode.RANDOM -> R.string.mode_random_description
        }
    Text(
        stringResource(description, stringResource(R.string.drawing_seconds, times)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun secondsFormat(): NumberFormat {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getNumberInstance(locale) }
}

@Composable
internal fun DrawingTimeControl(percent: Int, onPercent: (Int) -> Unit) {
    val label = stringResource(R.string.round_duration_setting, percent)
    val choices = DRAWING_TIME_PERCENT
    val slider =
        rememberSliderState(
            value = percent.toFloat(),
            steps = choices.count() - 2,
            trackRange = choices.first.toFloat()..choices.last.toFloat(),
        )
    SideEffect { slider.value = percent.toFloat() }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Slider(
            state = slider,
            onValueChange = { onPercent((it / choices.step).roundToInt() * choices.step) },
            modifier = Modifier.testTag("round_duration").semantics { stateDescription = label },
        )
        val format = secondsFormat()
        Row(Modifier.fillMaxWidth()) {
            DrawingDifficulty.entries.forEach { level ->
                val seconds = format.format(level.drawingTimeMs(percent) / MILLIS_PER_SECOND.toDouble())
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        modelDifficultyName(level),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(stringResource(R.string.drawing_seconds, seconds), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
