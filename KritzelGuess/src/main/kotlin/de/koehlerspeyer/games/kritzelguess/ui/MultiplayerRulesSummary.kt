/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.durationFor

/** The chosen game as one short card; the host also gets a Change button that opens the editor. */
@Composable
internal fun RulesSummary(settings: MultiplayerSettings, onEdit: (() -> Unit)? = null) {
    val parts =
        listOfNotNull(
            stringResource(formatName(settings.format)),
            stringResource(formatRule(settings.format)),
            stringResource(modeLabel(settings.mode)),
            stringResource(R.string.mp_round_count, settings.rounds).takeIf {
                settings.format == GameFormat.POINTS_CHALLENGE
            },
            timerLabel(settings),
        )
    // TalkBack reads one summary wherever the card is touched; the button stays separate. The cleared labels cannot be
    // mistaken for the editor's identical choices.
    StickerCard(
        Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = parts.joinToString(", ")
                heading()
            }
            .testTag("multiplayer_rules"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                // The button moves below the name where both do not fit side by side.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    GameName(settings.format)
                    onEdit?.let { EditSettingsButton(it) }
                }
                Text(
                    stringResource(formatRule(settings.format)),
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            RulePills(settings, Modifier.clearAndSetSemantics {})
        }
    }
}

@Composable
private fun GameName(format: GameFormat) {
    Row(
        Modifier.padding(end = 8.dp).clearAndSetSemantics { testTag = "multiplayer_rules_name" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = formatIcon(format),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Text(stringResource(formatName(format)), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun EditSettingsButton(onEdit: () -> Unit) {
    FilledTonalButton(
        onClick = onEdit,
        modifier = Modifier.heightIn(min = 40.dp).testTag("multiplayer_settings_edit"),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.mp_change), Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun RulePills(settings: MultiplayerSettings, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        RulePill(Icons.Rounded.Speed, stringResource(modeLabel(settings.mode)))
        if (settings.format == GameFormat.POINTS_CHALLENGE) {
            RulePill(Icons.Rounded.Repeat, settings.rounds.toString())
        }
        RulePill(Icons.Rounded.Timer, timerLabel(settings))
    }
}

// Narrower than a StatusPill, so difficulty, rounds and time share one line on a phone.
@Composable
private fun RulePill(icon: ImageVector, text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun timerLabel(settings: MultiplayerSettings): String {
    val fixed = settings.mode.fixedModel
    return if (fixed == null) {
        stringResource(R.string.drawing_percent, settings.timePercent)
    } else {
        val seconds = settings.durationFor(fixed) / MILLIS_PER_SECOND.toDouble()
        stringResource(R.string.drawing_seconds, secondsFormat().format(seconds))
    }
}
