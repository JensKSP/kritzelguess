/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerLimits
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings

/** The host changes the game in a popup so the lobby itself stays short enough to fit on a phone. */
@Composable
internal fun SettingsDialog(
    settings: MultiplayerSettings,
    onSettings: (MultiplayerSettings) -> Unit,
    onDone: () -> Unit,
) {
    // No hero icon: the editor needs the height on phones and landscape tablets.
    DoodleDialog(
        title = stringResource(R.string.mp_settings),
        onDismiss = onDone,
    ) {
        MultiplayerSettingsEditor(settings, onSettings)
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("multiplayer_settings_done"),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null)
            Text(stringResource(R.string.mp_ok), Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun MultiplayerSettingsEditor(settings: MultiplayerSettings, onSettings: (MultiplayerSettings) -> Unit) {
    // The host picks the game, difficulty, rounds and time; every change resets readiness.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GameFormat.entries.forEach { format ->
                FormatChoice(
                    format,
                    isSelected = settings.format == format,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    // All you can draw needs one fixed difficulty; keep the current one when it is fixed.
                    val isModeKept = format == GameFormat.POINTS_CHALLENGE || settings.mode.fixedModel != null
                    val mode = settings.mode.takeIf { isModeKept } ?: GameMode.EASY
                    onSettings(settings.copy(format = format, mode = mode))
                }
            }
        }
        DifficultySelector(settings.format, settings.mode) { onSettings(settings.copy(mode = it)) }
        if (settings.format == GameFormat.POINTS_CHALLENGE) {
            RoundStepper(settings.rounds) { onSettings(settings.copy(rounds = it)) }
        }
        DrawingTimeControl(settings.timePercent) { onSettings(settings.copy(timePercent = it)) }
    }
}

@Composable
private fun FormatChoice(format: GameFormat, isSelected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect),
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerLow,
        contentColor = if (isSelected) scheme.onPrimaryContainer else scheme.onSurface,
        border = if (isSelected) inkBorder() else BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 10.dp).heightIn(min = 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(formatIcon(format), contentDescription = null)
            Text(
                text = stringResource(formatName(format)),
                style = MaterialTheme.typography.titleSmall,
                maxLines = if (LocalDensity.current.fontScale > 1f) 2 else 1,
                autoSize =
                    TextAutoSize.StepBased(
                        minFontSize = 11.sp,
                        maxFontSize = MaterialTheme.typography.titleSmall.fontSize,
                    ),
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(formatRule(format)),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RoundStepper(rounds: Int, onRounds: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().testTag("multiplayer_round_count"), verticalAlignment = Alignment.CenterVertically) {
        SettingLabel(Icons.Rounded.Repeat, stringResource(R.string.mp_rounds), Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onRounds(rounds - 1) }, enabled = rounds > 1) {
            Icon(Icons.Rounded.Remove, stringResource(R.string.mp_fewer_rounds))
        }
        Text(
            text = rounds.toString(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 40.dp),
        )
        FilledTonalIconButton(onClick = { onRounds(rounds + 1) }, enabled = rounds < MultiplayerLimits.MAX_ROUNDS) {
            Icon(Icons.Rounded.Add, stringResource(R.string.mp_more_rounds))
        }
    }
}

@Composable
private fun SettingLabel(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

internal fun formatIcon(format: GameFormat): ImageVector =
    when (format) {
        GameFormat.POINTS_CHALLENGE -> Icons.Rounded.Star
        GameFormat.ALL_YOU_CAN_DRAW -> Icons.Rounded.AllInclusive
    }

internal fun formatName(format: GameFormat): Int =
    when (format) {
        GameFormat.POINTS_CHALLENGE -> R.string.points_challenge
        GameFormat.ALL_YOU_CAN_DRAW -> R.string.all_you_can_draw
    }

internal fun formatRule(format: GameFormat): Int =
    when (format) {
        GameFormat.POINTS_CHALLENGE -> R.string.mp_points_rules
        GameFormat.ALL_YOU_CAN_DRAW -> R.string.mp_survival_rules
    }
