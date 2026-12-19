/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute as Route
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.CountOpenDialog
import de.koehlerspeyer.games.kritzelguess.ui.ImmersiveGame

/** The picture journey. The state decides which screen shows; [onHome] follows Back on the map. */
@Composable
internal fun CampaignRoute(
    state: CampaignUiState,
    document: DrawingDocument,
    actions: CampaignActions,
    onHome: () -> Unit,
) {
    val current by rememberUpdatedState(state)
    val back = {
        if (current.celebration != null) actions.closeCelebration() else if (!actions.back()) onHome()
    }
    BackHandler(onBack = back)
    CampaignVoice(state)
    // Like the game, the pictures and the paper get the whole screen.
    if (state.screen != CampaignScreen.Map && state.screen != CampaignScreen.Passport) ImmersiveGame()
    Surface(
        modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        color = MaterialTheme.colorScheme.background,
    ) {
        val celebration = state.celebration
        when {
            // Reading the saved journey takes a moment. An empty map would look as if it were lost.
            !state.isLoaded -> if (state.isUnreadable) UnreadableJourney(back)
            celebration != null -> CampaignCelebrationScreen(celebration, state.progress, actions)
            else -> CurrentScreen(state = state, document = document, actions = actions, onBack = back)
        }
    }
    if (state.save == CampaignSave.Failed && state.screen !is CampaignScreen.Preview) SaveFailedDialog(actions)
}

// The view model keeps trying, so the only thing to do here is to wait or to go Home.
@Composable
private fun UnreadableJourney(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        JourneyHeader(stringResource(R.string.campaign_title), onBack)
        RobotSays(
            stringResource(R.string.campaign_load_failed),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_unreadable"),
        )
    }
}

@Composable
private fun CurrentScreen(
    state: CampaignUiState,
    document: DrawingDocument,
    actions: CampaignActions,
    onBack: () -> Unit,
) {
    when (val screen = state.screen) {
        is CampaignScreen.Map -> CampaignMapScreen(state, actions, onBack)
        is CampaignScreen.Passport -> CampaignPassportScreen(state.progress, onBack)
        is CampaignScreen.Scene ->
            Route.stop(screen.stopId)?.let { stop ->
                CampaignStopScreen(stop = stop, state = state, actions = actions, onBack = onBack)
            }
        is CampaignScreen.Drawing ->
            CampaignDrawingScreen(state = state, document = document, actions = actions, onBack = onBack)
        is CampaignScreen.Preview -> CampaignPreviewScreen(state, actions, onBack)
    }
}

// Clearing the journey or keeping an unfinished drawing can fail as well, away from the preview.
@Composable
private fun SaveFailedDialog(actions: CampaignActions) {
    CountOpenDialog()
    Dialog(
        onDismissRequest = actions::cancelSave,
        properties = DialogProperties(dismissOnClickOutside = false),
    ) {
        SaveFailed(actions)
    }
}
