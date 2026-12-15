/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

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

/**
 * Phones show the options as a dialog, so opening them never pushes the home screen past one page. A note such as the
 * missing voice takes the room of the icon, so the dialog still fits [isCrowded].
 */
@Composable
internal fun OptionsDialog(onClose: () -> Unit, isCrowded: Boolean = false, content: @Composable () -> Unit) {
    // Scrolling is only a fallback for very small screens or large font sizes.
    val icon: @Composable () -> Unit = { DialogIcon(Icons.Rounded.Tune) }
    DoodleDialog(
        title = stringResource(R.string.options),
        onDismiss = onClose,
        parts =
            DialogParts(
                icon = icon.takeUnless { isCrowded },
                buttons = {
                    DialogCloseButton(stringResource(R.string.close), onClose, Modifier.testTag("close_options"))
                },
            ),
    ) {
        content()
    }
}

/** Wide screens show the options as a card in place of the logo, next to the unchanged buttons. */
@Composable
internal fun OptionsPanel(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit,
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
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.close))
                    }
                }
                BoxWithConstraints(Modifier.padding(end = 12.dp)) {
                    // Leave room for three durations and the segmented buttons in the timing column.
                    content(maxWidth >= 448.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
                }
            }
        }
    }
}

private const val TIMING_COLUMN_WEIGHT = 0.55f

@Composable
internal fun OptionsContent(twoColumns: Boolean, preferences: HomePreferences) {
    if (twoColumns) {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(1f - TIMING_COLUMN_WEIGHT), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageAndVoiceSettings(preferences, isStacked = true)
            }
            Column(Modifier.weight(TIMING_COLUMN_WEIGHT), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimingSettings(preferences)
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguageAndVoiceSettings(preferences)
            TimingSettings(preferences)
        }
    }
}

@Composable
private fun TimingSettings(preferences: HomePreferences) {
    DrawingTimeControl(preferences.timePercent, preferences.onTimePercent)
    AutoAdvanceSettings(preferences)
}

@Composable
private fun AutoAdvanceSettings(preferences: HomePreferences) {
    Text(
        stringResource(R.string.auto_advance_setting),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
    )
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val insets = with(LocalDensity.current) { 36.dp.toPx() }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        AUTO_ADVANCE_DELAYS.forEachIndexed { index, seconds ->
            val label =
                if (seconds == 0) stringResource(R.string.off) else stringResource(R.string.seconds_short, seconds)
            // Reserve room for the check mark even before the player selects this option.
            val width = measurer.measure(label, style, maxLines = 1).size.width + insets
            SegmentedButton(
                selected = preferences.autoAdvanceSeconds == seconds,
                onClick = { preferences.onAutoAdvance(seconds) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = AUTO_ADVANCE_DELAYS.size),
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.weight(width).testTag("auto_advance_$seconds"),
            ) {
                Text(label, style = style)
            }
        }
    }
}
