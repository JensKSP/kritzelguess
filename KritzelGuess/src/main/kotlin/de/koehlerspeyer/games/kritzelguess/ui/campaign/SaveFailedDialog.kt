/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.ui.CountOpenDialog
import de.koehlerspeyer.games.kritzelguess.ui.FullScreenDialog
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder

/**
 * A drawing that could not be put into the picture, or a journey that could not be deleted. Trying again loses nothing.
 */
@Composable
internal fun SaveFailedDialog(actions: CampaignActions) {
    CountOpenDialog()
    FullScreenDialog(
        onDismissRequest = actions::cancelSave,
        properties = DialogProperties(dismissOnClickOutside = false),
    ) {
        SaveFailed(actions)
    }
}

@Composable
private fun SaveFailed(actions: CampaignActions) {
    Surface(
        modifier =
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive }.testTag("journey_save_failed"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        border = inkBorder(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RobotSays(
                stringResource(R.string.campaign_save_failed),
                look =
                    BubbleLook(
                        container = MaterialTheme.colorScheme.surface,
                        style = MaterialTheme.typography.bodyLarge,
                    ),
            )
            Row(Modifier.padding(end = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                JourneySideButton(
                    JourneyAction(
                        icon = Icons.Rounded.Close,
                        label = stringResource(R.string.cancel_player_setup),
                        tag = "journey_save_cancel",
                        onClick = actions::cancelSave,
                    ),
                    Modifier.weight(1f),
                )
                JourneyMainButton(
                    JourneyAction(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.retry),
                        tag = "journey_save_retry",
                        onClick = actions::retrySave,
                    ),
                    Modifier.weight(1f),
                )
            }
        }
    }
}
