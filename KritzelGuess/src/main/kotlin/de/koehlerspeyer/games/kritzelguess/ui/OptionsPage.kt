/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private val OPTIONS_MAX_WIDTH = 520.dp
private val WIDE_OPTIONS_MAX_WIDTH = 1080.dp
private val WIDE_OPTIONS = 760.dp
private val ROW_HEIGHT = 48.dp
private val ROW_PADDING = 16.dp

/** The settings, apart from the games, so children do not change them by accident. */
@Composable
internal fun OptionsPage(preferences: HomePreferences, actions: HomeActions, onBack: () -> Unit) {
    HomePageFrame(title = stringResource(R.string.options), onBack = onBack) { width, _ ->
        // Two columns need room for long words beside the switches, also with large text.
        if (width >= WIDE_OPTIONS * LocalDensity.current.fontScale.coerceAtLeast(1f)) {
            Row(
                Modifier.widthIn(max = WIDE_OPTIONS_MAX_WIDTH),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SECTION_GAP)) {
                    SoundSection(preferences)
                    MoreSection(actions)
                }
                Column(Modifier.weight(1f)) { QuickGameSection(preferences) }
            }
        } else {
            Column(
                Modifier.widthIn(max = OPTIONS_MAX_WIDTH),
                verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
            ) {
                SoundSection(preferences)
                QuickGameSection(preferences)
                MoreSection(actions)
            }
        }
    }
}

private val SECTION_GAP = 10.dp

@Composable
private fun SoundSection(preferences: HomePreferences) {
    OptionsSection(stringResource(R.string.options_sound)) {
        SwitchRow(
            label = stringResource(R.string.music),
            isOn = preferences.isMusicEnabled,
            onChange = preferences.onMusicEnabled,
            tag = "music_toggle",
        )
        HorizontalDivider()
        LanguageAndVoiceSettings(preferences)
    }
}

@Composable
private fun QuickGameSection(preferences: HomePreferences) {
    OptionsSection(stringResource(R.string.quick_game)) {
        Column(Modifier.padding(horizontal = ROW_PADDING, vertical = 8.dp)) {
            DrawingTimeControl(preferences.timePercent, preferences.onTimePercent)
        }
        HorizontalDivider()
        Column(Modifier.padding(horizontal = ROW_PADDING, vertical = 8.dp)) { AutoAdvanceSettings(preferences) }
    }
}

@Composable
private fun MoreSection(actions: HomeActions) {
    OptionsSection(stringResource(R.string.options_more)) {
        LinkRow(label = stringResource(R.string.about_privacy), tag = "about", onClick = actions.onAbout)
        HorizontalDivider()
        ResetGameRow(actions.onReset)
    }
}

@Composable
private fun ResetGameRow(onReset: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    LinkRow(label = stringResource(R.string.game_reset), tag = "game_reset", onClick = { isAsking = true })
    if (isAsking) {
        ResetGameDialog(
            onReset = {
                isAsking = false
                onReset()
            },
            onDismiss = { isAsking = false },
        )
    }
}

@Composable
private fun OptionsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(end = 4.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val shape = MaterialTheme.shapes.medium
        Surface(
            modifier = Modifier.fillMaxWidth().comicShadow(shape, LocalDoodlePalette.current.shadow),
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = inkBorder(),
        ) {
            Column(content = content)
        }
    }
}

/** An option that is on or off. The whole row switches it. */
@Composable
internal fun SwitchRow(label: String, isOn: Boolean, onChange: (Boolean) -> Unit, tag: String) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
            .testTag(tag)
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/** An option that opens something else. */
@Composable
internal fun LinkRow(label: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag)
            .heightIn(min = ROW_HEIGHT)
            .padding(horizontal = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
private fun AutoAdvanceSettings(preferences: HomePreferences) {
    Text(
        stringResource(R.string.auto_advance_setting),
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
