/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.game.GameFormat

/** Switches between the two formats, for example for their high scores. */
@Composable
internal fun FormatChips(shown: GameFormat, isEnabled: Boolean = true, onFormat: (GameFormat) -> Unit) {
    val labels = GameFormat.entries.associateWith { stringResource(formatName(it)) }
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val chip: @Composable (GameFormat, Modifier) -> Unit = { format, modifier ->
        FilterChip(
            selected = shown == format,
            onClick = { onFormat(format) },
            enabled = isEnabled,
            label = {
                Text(
                    text = labels.getValue(format),
                    maxLines = 1,
                    autoSize =
                        TextAutoSize.StepBased(minFontSize = FORMAT_LABEL_MIN_SIZE, maxFontSize = style.fontSize),
                )
            },
            modifier = modifier.testTag("format_${format.name.lowercase()}"),
        )
    }
    BoxWithConstraints {
        // Both formats share one row, and long labels shrink a little. When even the smallest labels do not fit, for
        // example with large system fonts, the chips wrap.
        fun chipWidth(label: String, fontSize: TextUnit) =
            measurer.measure(text = label, style = style.copy(fontSize = fontSize), maxLines = 1).size.width +
                with(density) { FORMAT_CHIP_INSET.roundToPx() }
        val spacing = with(density) { FORMAT_CHIP_SPACING.roundToPx() } * (labels.size - 1)
        if (labels.values.sumOf { chipWidth(it, FORMAT_LABEL_MIN_SIZE) } + spacing <= constraints.maxWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(FORMAT_CHIP_SPACING)) {
                // Weighting by natural width keeps labels that fit at full size and shrinks long ones evenly.
                labels.forEach { (format, label) ->
                    chip(format, Modifier.weight(chipWidth(label, style.fontSize).toFloat(), fill = false))
                }
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FORMAT_CHIP_SPACING)) {
                labels.keys.forEach { chip(it, Modifier) }
            }
        }
    }
}

// Material's filter chip pads a label without icons by 16 dp on each side.
private val FORMAT_CHIP_INSET = 32.dp
private val FORMAT_CHIP_SPACING = 8.dp
private val FORMAT_LABEL_MIN_SIZE = 11.sp
