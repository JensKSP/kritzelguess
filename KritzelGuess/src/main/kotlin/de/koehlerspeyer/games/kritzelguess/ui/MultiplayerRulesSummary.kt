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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
    StickerCard(Modifier.fillMaxWidth().testTag("multiplayer_rules")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(Icons.Rounded.Settings, stringResource(R.string.mp_settings), Modifier.weight(1f))
            onEdit?.let { EditSettingsButton(it) }
        }
        // One spoken summary; it also keeps these labels apart from the editor's identical choices.
        Column(
            Modifier.clearAndSetSemantics { contentDescription = parts.joinToString(", ") },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RulesSummaryContent(settings)
        }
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
private fun RulesSummaryContent(settings: MultiplayerSettings) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(formatIcon(settings.format), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column {
            Text(stringResource(formatName(settings.format)), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(formatRule(settings.format)), style = MaterialTheme.typography.bodyMedium)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusPill(Icons.Rounded.Speed, stringResource(modeLabel(settings.mode)))
        if (settings.format == GameFormat.POINTS_CHALLENGE) {
            StatusPill(Icons.Rounded.Repeat, settings.rounds.toString())
        }
        StatusPill(Icons.Rounded.Timer, timerLabel(settings))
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
