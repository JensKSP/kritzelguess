/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private val SETUP_MAX_WIDTH = 480.dp

/**
 * The first start asks for Player 1's nickname and symbol before Home. Every game, lobby and badge uses them from then
 * on; Home can change them later.
 */
@Composable
internal fun ProfileSetupScreen(initial: PlayerProfile, onConfirm: (PlayerProfile) -> Unit) {
    val draft = rememberProfileDraft(initial)
    FillingScrollColumn(
        Modifier.fillMaxSize().safeDrawingPadding().testTag("profile_setup"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Bunting(Modifier.widthIn(max = 400.dp))
        Surface(
            modifier =
                Modifier.widthIn(max = SETUP_MAX_WIDTH)
                    .fillMaxWidth()
                    .comicShadow(MaterialTheme.shapes.extraLarge, LocalDoodlePalette.current.shadow, 6.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = inkBorder(),
        ) {
            Column {
                RautenBand()
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WelcomeHeading(draft)
                    Text(
                        stringResource(R.string.profile_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ProfileEditor(draft)
                    Button(
                        onClick = { onConfirm(draft.toProfile()) },
                        enabled = draft.isComplete,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_confirm"),
                        shape = MaterialTheme.shapes.medium,
                        border = inkBorder(),
                    ) {
                        Text(
                            stringResource(R.string.profile_welcome_confirm),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

// The chosen symbol and initial greet the player beside the question, and change as they type and pick.
@Composable
private fun WelcomeHeading(draft: ProfileDraft) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        PlayerAvatar(name = draft.name, seat = 0, symbol = draft.symbol, status = null, size = 64.dp)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.home_greeting),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.profile_welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}
