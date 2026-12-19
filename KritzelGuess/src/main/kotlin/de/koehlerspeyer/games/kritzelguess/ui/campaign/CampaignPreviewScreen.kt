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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder

private val SidePanelWidth = 300.dp

/** The finished drawing in its place, before the player accepts it. Nothing is saved until then. */
@Composable
internal fun CampaignPreviewScreen(state: CampaignUiState, actions: CampaignActions, onBack: () -> Unit) {
    val preview = state.preview ?: return
    val picture: @Composable (Modifier) -> Unit = { modifier ->
        val shape = MaterialTheme.shapes.large
        Surface(modifier, shape = shape, border = inkBorder()) {
            CampaignSceneView(
                picture =
                    CampaignPicture(
                        stop = CampaignRoute.stopOf(preview.place),
                        progress = state.progress,
                        preview = preview,
                    ),
                modifier = Modifier.fillMaxSize().clip(shape),
            )
            Box(Modifier.fillMaxSize().padding(8.dp), Alignment.TopCenter) { StarSign(preview.drawing.stars, 28.dp) }
        }
    }
    val question: @Composable () -> Unit = { RobotSays(stringResource(R.string.campaign_preview_question)) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(JourneyGap).testTag("journey_preview")) {
        if (isSideBySide(width = maxWidth, height = maxHeight)) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(JourneyGap)) {
                picture(Modifier.weight(1f).fillMaxHeight())
                Column(
                    Modifier.width(SidePanelWidth).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(JourneyGap),
                ) {
                    question()
                    PreviewChoices(state, actions, onBack)
                }
            }
        } else {
            PictureColumn(
                above = question,
                below = { PreviewChoices(state, actions, onBack) },
                modifier = Modifier.fillMaxSize(),
            ) {
                picture(Modifier)
            }
        }
    }
}

@Composable
private fun PreviewChoices(state: CampaignUiState, actions: CampaignActions, onBack: () -> Unit) {
    if (state.save == CampaignSave.Failed) {
        SaveFailed(actions)
        return
    }
    val isIdle = state.save == CampaignSave.Idle
    // Room for the main button's shadow on the right and at the bottom.
    Column(Modifier.padding(end = 4.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        JourneyMainButton(
            JourneyAction(
                icon = Icons.Rounded.Check,
                label = stringResource(if (isIdle) R.string.campaign_place_it else R.string.campaign_saving),
                tag = "journey_place_it",
                isEnabled = isIdle,
                onClick = actions::placeDrawing,
            ),
            Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            JourneySideButton(
                JourneyAction(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    label = stringResource(R.string.back),
                    tag = "journey_back",
                    isEnabled = isIdle,
                    onClick = onBack,
                ),
                Modifier.weight(1f),
            )
            JourneySideButton(
                JourneyAction(
                    icon = Icons.Rounded.Edit,
                    label = stringResource(R.string.campaign_draw_again),
                    tag = "journey_draw_again",
                    // New paper needs the robot.
                    isEnabled = isIdle && state.engine == CampaignEngine.Ready,
                    onClick = actions::drawAgain,
                ),
                Modifier.weight(1f),
            )
        }
    }
}

/** A failed write keeps the new drawing in view. Trying again loses nothing. */
@Composable
internal fun SaveFailed(actions: CampaignActions, modifier: Modifier = Modifier) {
    Surface(
        modifier =
            modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive }.testTag("journey_save_failed"),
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
