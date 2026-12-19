/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Approval
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.isClearable
import de.koehlerspeyer.games.kritzelguess.game.campaign.lastOpenStop
import de.koehlerspeyer.games.kritzelguess.ui.DialogAction
import de.koehlerspeyer.games.kritzelguess.ui.DialogButtons
import de.koehlerspeyer.games.kritzelguess.ui.DialogIcon
import de.koehlerspeyer.games.kritzelguess.ui.DialogParts
import de.koehlerspeyer.games.kritzelguess.ui.DoodleDialog
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private val FooterMaxWidth = 480.dp
private val HeaderWayWidth = 280.dp
private val ShortHeight = 480.dp

// The header has to hold the title and three buttons beside the way on.
private val WideHeader = 560.dp

/** The picture map: the path with its six stops, the way on and the way to the stamps. */
@Composable
internal fun CampaignMapScreen(state: CampaignUiState, actions: CampaignActions, onBack: () -> Unit) {
    val progress = state.progress
    var isClearing by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp).testTag("journey_map")) {
        // A phone on its side has no height to spare, so the way on moves up beside the title.
        val isBeside = maxHeight < ShortHeight && maxWidth >= WideHeader
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(JourneyGap),
        ) {
            JourneyHeader(stringResource(R.string.campaign_title), onBack) {
                if (isBeside) WayOn(progress, actions, Modifier.width(HeaderWayWidth))
                if (state.isClearable) ClearButton { isClearing = true }
                PassportButton(actions::openPassport)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                JourneyPath(progress = progress, viewport = maxWidth to maxHeight, onStop = actions::openStop)
            }
            if (!isBeside) WayOn(progress, actions, Modifier.widthIn(max = FooterMaxWidth).fillMaxWidth())
        }
    }
    if (isClearing) {
        ClearJourneyDialog(
            onClear = {
                isClearing = false
                actions.clearJourney()
            },
            onDismiss = { isClearing = false },
        )
    }
}

// The first visit needs a word about where to go. Later one button leads back to the last stop.
@Composable
private fun WayOn(progress: CampaignProgress, actions: CampaignActions, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val last = progress.lastOpenStop()?.id
        if (last == null) {
            RobotSays(stringResource(R.string.campaign_first_stop), Modifier.testTag("journey_first_stop"))
        } else {
            ContinueButton(last) { actions.openStop(last) }
        }
    }
}

@Composable
private fun ClearButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).testTag("journey_clear_all")) {
        Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.campaign_clear))
    }
}

// A round sticker with a rubber stamp, as big as the other buttons beside it.
@Composable
private fun PassportButton(onClick: () -> Unit) {
    val description = stringResource(R.string.campaign_passport)
    Surface(
        onClick = onClick,
        modifier =
            Modifier.padding(end = 4.dp)
                .size(48.dp)
                .comicShadow(CircleShape, LocalDoodlePalette.current.shadow, 3.dp)
                .semantics { contentDescription = description }
                .testTag("journey_passport"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = inkBorder(),
    ) {
        Icon(Icons.Rounded.Approval, contentDescription = null, modifier = Modifier.padding(11.dp))
    }
}

// Shows the picture of the last stop, so a child who cannot read sees where it leads.
@Composable
private fun ContinueButton(stopId: String, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Button(
        onClick = onClick,
        modifier =
            Modifier.padding(end = 4.dp, bottom = 4.dp)
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .comicShadow(shape, LocalDoodlePalette.current.shadow)
                .testTag("journey_continue"),
        shape = shape,
        border = inkBorder(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Text(stringResource(R.string.campaign_continue), style = MaterialTheme.typography.titleMedium)
                Text(stopName(stopId), style = MaterialTheme.typography.labelMedium)
            }
            StopPicture(stopId, Modifier.size(44.dp).clip(MaterialTheme.shapes.small))
        }
    }
}

@Composable
private fun ClearJourneyDialog(onClear: () -> Unit, onDismiss: () -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.campaign_clear_title),
        onDismiss = onDismiss,
        modifier = Modifier.testTag("journey_clear_dialog"),
        parts =
            DialogParts(
                icon = {
                    DialogIcon(
                        Icons.Rounded.DeleteOutline,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                stringResource(R.string.campaign_clear_confirm),
                                onClear,
                                "journey_clear_confirm",
                            ),
                        dismiss =
                            DialogAction(
                                stringResource(R.string.cancel_player_setup),
                                onDismiss,
                                "journey_clear_cancel",
                            ),
                        isDestructive = true,
                    )
                },
            ),
    ) {
        Text(stringResource(R.string.campaign_clear_deleted), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.campaign_clear_kept), style = MaterialTheme.typography.bodyLarge)
    }
}
