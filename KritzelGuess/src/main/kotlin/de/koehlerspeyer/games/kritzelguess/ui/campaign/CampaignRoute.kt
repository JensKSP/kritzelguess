/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.shownStop
import de.koehlerspeyer.games.kritzelguess.ui.CountOpenDialog
import kotlinx.coroutines.delay

/**
 * The picture journey. The state decides which screen shows; [onHome] follows Back on the map. The painted pictures
 * fill the whole screen, and [insets] keep everything else away from the camera.
 */
@Composable
internal fun CampaignRoute(
    state: CampaignUiState,
    document: DrawingDocument,
    actions: CampaignActions,
    onHome: () -> Unit,
    insets: WindowInsets = WindowInsets(),
) {
    val current by rememberUpdatedState(state)
    val back = {
        if (current.celebration != null) actions.closeCelebration() else if (!actions.back()) onHome()
    }
    BackHandler(onBack = back)
    CampaignVoice(state)
    // Both start with the landing, so neither waits for the other.
    val surprise = rememberSurprise(state)
    val isLanding = isLastPictureLanding(state)
    // Like the game, the pictures and the paper get the whole screen.
    Surface(
        modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        color = MaterialTheme.colorScheme.background,
    ) {
        val celebration = state.celebration.takeIf { surprise == null && !isLanding }
        when {
            // Reading the saved journey takes a moment. An empty map would look as if it were lost.
            !state.isLoaded -> if (state.isUnreadable) Inside(insets) { UnreadableJourney(back) }
            celebration != null -> Inside(insets) { CampaignCelebrationScreen(celebration, state.progress, actions) }
            state.screen is CampaignScreen.Drawing ->
                Inside(insets) {
                    CampaignDrawingScreen(state = state, document = document, actions = actions, onBack = back)
                }
            else -> PictureScreen(state = state, surprise = surprise, actions = actions, insets = insets, onBack = back)
        }
    }
    if (state.save == CampaignSave.Failed) SaveFailedDialog(actions)
    PinsAfterLanding(state, isSurprising = surprise != null)
}

// New pins for the hat wait while the player draws or a stop is celebrated. They come once the new picture has landed.
@Composable
private fun PinsAfterLanding(state: CampaignUiState, isSurprising: Boolean) {
    val isInPicture = state.isLoaded && state.screen !is CampaignScreen.Drawing
    val isCalm = isInPicture && state.celebration == null && !isSurprising
    var isReady by remember(state.screen, state.landedPlaceId, isCalm) { mutableStateOf(false) }
    LaunchedEffect(state.screen, state.landedPlaceId, isCalm) {
        if (isCalm) {
            delay(PINS_AFTER_MS)
            isReady = true
        }
    }
    if (!isReady) CountOpenDialog()
}

private const val PINS_AFTER_MS = 2 * LANDING_MS

// The last picture lands like the others before the stop is celebrated.
@Composable
private fun isLastPictureLanding(state: CampaignUiState): Boolean {
    val placeId = state.landedPlaceId.takeIf { state.celebration != null }
    var landed by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(placeId) {
        if (placeId != null) delay(LANDING_MS)
        landed = placeId
    }
    return placeId != null && placeId != landed && ValueAnimator.areAnimatorsEnabled()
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
private fun Inside(insets: WindowInsets, content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().windowInsetsPadding(insets)) { content() }

// The map or the picture of a stop. Both are painted behind the camera as well.
@Composable
private fun PictureScreen(
    state: CampaignUiState,
    surprise: SurpriseRun?,
    actions: CampaignActions,
    insets: WindowInsets,
    onBack: () -> Unit,
) {
    if (state.shownStop == null) {
        CampaignMapScreen(state = state, actions = actions, insets = insets, onBack = onBack)
    } else {
        CampaignStopScreen(
            state = state,
            actions = actions,
            insets = insets,
            onBack = onBack,
            surprise = surprise,
        )
    }
}
