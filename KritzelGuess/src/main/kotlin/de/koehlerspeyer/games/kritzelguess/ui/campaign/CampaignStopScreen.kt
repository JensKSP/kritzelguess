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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.canDraw
import de.koehlerspeyer.games.kritzelguess.game.campaign.canOpen
import de.koehlerspeyer.games.kritzelguess.game.campaign.shownStop
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder

/**
 * A stop's picture on the whole screen. Every drawing in it carries its stars, and everything that is still missing
 * shows its shape with a pencil. The robot waits beside what comes next.
 */
@Composable
internal fun CampaignStopScreen(
    state: CampaignUiState,
    actions: CampaignActions,
    insets: WindowInsets,
    onBack: () -> Unit,
    surprise: SurpriseRun? = null,
) {
    val stop = state.shownStop ?: return
    var viewedPlaceId by rememberSaveable(stop.id) { mutableStateOf<String?>(null) }
    val open = { placeId: String ->
        when {
            // The last picture still lands. The celebration follows by itself.
            state.celebration != null -> Unit
            placeId in state.progress.placed -> viewedPlaceId = placeId
            state.canDraw(placeId) -> actions.draw(placeId)
        }
    }
    val name = stopName(stop.id)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = name }.testTag("journey_scene")) {
        val height = pictureHeight(DpSize(width = maxWidth, height = maxHeight))
        // A picture that is higher than the window starts at its foreground.
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollFromBelow(height))) {
            CampaignSceneView(
                picture =
                    CampaignPicture(
                        stop = stop,
                        progress = state.progress,
                        highlightedPlaceId = state.progress.nextPlace(stop)?.id,
                        landedPlaceId = state.landedPlaceId,
                        closedPlaceIds = stop.everyPlace.map { it.id }.filterNot(state::canOpen).toSet(),
                    ),
                modifier = Modifier.fillMaxWidth().requiredHeight(height),
                play =
                    ScenePlay(
                        robotWords = stringResource(state.progress.stopLine(stop).text),
                        insets = insets,
                        surprise = surprise,
                        onPlace = open,
                    ),
            )
        }
        val isWide = maxWidth >= WideHeader
        val statusScale = if (maxWidth >= LargeScreen) 1.3f else 1f
        val status = @Composable { StopStatus(stop, state.progress, scale = statusScale) }
        Column(
            Modifier.fillMaxWidth().windowInsetsPadding(insets).padding(HeaderEdge),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SceneHeader(name = name, onBack = onBack, isWide = isWide, status = status)
            if (state.engine != CampaignEngine.Ready) {
                MissingRobot(state.engine, actions::retryEngine, Modifier.weight(1f, fill = false))
            }
        }
    }
    val viewed = viewedPlaceId?.let { placedView(state, it) } ?: return
    PlacedDrawingDialog(
        view = viewed,
        onDraw = {
            viewedPlaceId = null
            actions.draw(viewed.placeId)
        },
        onClose = { viewedPlaceId = null },
    )
}

// On a narrow phone, the status has its own line below the name.
@Composable
private fun SceneHeader(name: String, onBack: () -> Unit, isWide: Boolean, status: @Composable () -> Unit) {
    JourneyHeader(name, onBack) { if (isWide) status() }
    if (!isWide) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { status() }
}

// Without the robot nobody can draw anything new, so it says why.
@Composable
private fun MissingRobot(engine: CampaignEngine, onRetry: () -> Unit, modifier: Modifier) {
    Surface(
        modifier = modifier.widthIn(max = NoticeWidth).fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        EngineNotice(engine, onRetry, Modifier.verticalScroll(rememberScrollState()).padding(8.dp))
    }
}

// As high as the screen. A window that is too small for that keeps a useful picture and scrolls.
private fun pictureHeight(window: DpSize): Dp {
    val (width, height) = window
    val isWide = width > height * SceneDesign.WIDE_FROM
    val hasRoom = width >= SmallestWide.width && height >= SmallestWide.height
    return if (isWide && hasRoom) height else maxOf(a = height, b = SmallestTall)
}

private val HeaderEdge = 10.dp
private val WideHeader = 480.dp
private val LargeScreen = 840.dp
private val NoticeWidth = 440.dp
private val SmallestWide = DpSize(width = 590.dp, height = 295.dp)
private val SmallestTall = 600.dp
