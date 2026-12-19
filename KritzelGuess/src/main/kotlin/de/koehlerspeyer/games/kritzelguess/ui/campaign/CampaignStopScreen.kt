/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.canDraw
import de.koehlerspeyer.games.kritzelguess.game.campaign.canOpen
import de.koehlerspeyer.games.kritzelguess.game.campaign.isNight
import de.koehlerspeyer.games.kritzelguess.game.campaign.openStages
import de.koehlerspeyer.games.kritzelguess.game.campaign.placesIn
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder

private val SidePanelWidth = 300.dp
private val ShortHeight = 480.dp
private val ShapeSize = 48.dp
private val MarkSize = 22.dp
private val StarSize = 14.dp
private val CardMaxWidth = 150.dp
private val CardPadding = 4.dp
private const val CARDS_IN_ROW = 3

// A fourth card peeks in, so a child sees that there is more to the side.
private const val PEEK = .3f

/**
 * A stop's picture as large as the screen allows, the robot's request above it and the things to draw below it, so
 * nobody has to hit a small part of the picture.
 */
@Composable
internal fun CampaignStopScreen(
    stop: CampaignStop,
    state: CampaignUiState,
    actions: CampaignActions,
    onBack: () -> Unit,
) {
    var viewedPlaceId by rememberSaveable(stop.id) { mutableStateOf<String?>(null) }
    val open = { placeId: String ->
        if (placeId in state.progress.placed) {
            viewedPlaceId = placeId
        } else if (state.canDraw(placeId)) {
            actions.draw(placeId)
        }
    }
    val next = state.progress.nextPlace(stop)
    val name = stopName(stop.id)
    val picture: @Composable (Modifier) -> Unit = {
        StopScene(stop = stop, state = state, modifier = it, onPlace = open, onNewDay = actions::startNewDay)
    }
    val prompts = PromptCards(stop = stop, state = state, nextPlaceId = next?.id, onPlace = open)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = name }.testTag("journey_scene")) {
        // A phone on its side keeps the next three things in view. Finished ones follow to the side.
        val isShort = maxHeight < ShortHeight
        if (isSideBySide(width = maxWidth, height = maxHeight)) {
            Row(Modifier.fillMaxSize().padding(JourneyGap), horizontalArrangement = Arrangement.spacedBy(JourneyGap)) {
                picture(Modifier.weight(1f).fillMaxHeight())
                Column(
                    Modifier.width(SidePanelWidth).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(JourneyGap),
                ) {
                    StopRequest(stop = stop, state = state, actions = actions, onBack = onBack)
                    if (isShort) PromptRow(prompts) else PromptGrid(prompts)
                }
            }
        } else {
            PictureColumn(
                above = { StopRequest(stop = stop, state = state, actions = actions, onBack = onBack) },
                below = { PromptRow(prompts) },
                modifier = Modifier.fillMaxSize().padding(JourneyGap),
            ) {
                picture(Modifier)
            }
        }
    }
    val viewedId = viewedPlaceId ?: return
    val viewed = state.progress.placed[viewedId] ?: return
    PlacedDrawingDialog(
        drawing = viewed,
        isRedrawn = viewedId in state.progress.unfinished,
        onDraw = {
                viewedPlaceId = null
                actions.draw(viewedId)
            }
                .takeIf { state.canDraw(viewedId) },
        onClose = { viewedPlaceId = null },
    )
}

@Composable
private fun StopScene(
    stop: CampaignStop,
    state: CampaignUiState,
    modifier: Modifier,
    onPlace: (String) -> Unit,
    onNewDay: () -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Surface(modifier, shape = shape, border = inkBorder()) {
        CampaignSceneView(
            picture =
                CampaignPicture(
                    stop = stop,
                    progress = state.progress,
                    highlightedPlaceId = state.progress.nextPlace(stop)?.id,
                    closedPlaceIds = stop.places.map { it.id }.filterNot(state::canOpen).toSet(),
                ),
            modifier = Modifier.fillMaxSize().clip(shape),
            onPlace = onPlace,
        )
        // In the sky, where no drawing has its place.
        FlowRow(
            Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top).padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StarGoal(stop, state.progress)
            if (state.progress.isNight(stop)) NewDayButton(onNewDay)
        }
    }
}

@Composable
private fun NewDayButton(onNewDay: () -> Unit) {
    JourneyMainButton(
        JourneyAction(
            icon = Icons.Rounded.WbSunny,
            label = stringResource(R.string.campaign_new_day),
            tag = "journey_new_day",
            onClick = onNewDay,
        ),
    )
}

// What the robot asks for. Without the robot nobody can draw, so it explains that instead.
@Composable
private fun StopRequest(stop: CampaignStop, state: CampaignUiState, actions: CampaignActions, onBack: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(JourneyGap)) {
        Row(
            verticalAlignment =
                if (state.engine == CampaignEngine.Unavailable) Alignment.Top else Alignment.CenterVertically,
        ) {
            JourneyBackButton(onBack)
            if (state.engine == CampaignEngine.Unavailable) {
                EngineNotice(state.engine, actions::retryEngine, Modifier.weight(1f))
            } else {
                RobotSays(
                    text = stopRequest(state.progress.currentStage(stop), state.progress.isNight(stop)),
                    modifier = Modifier.weight(1f).testTag("journey_request"),
                )
            }
        }
        if (state.engine == CampaignEngine.Loading) EngineNotice(state.engine, actions::retryEngine)
    }
}

/** The things to draw at a stop, each with its shape, its name and whether it is in the picture yet. */
private class PromptCards(
    private val stop: CampaignStop,
    private val state: CampaignUiState,
    private val nextPlaceId: String?,
    val onPlace: (String) -> Unit,
) {
    /** The places of the current request come first, then the finished ones. */
    val places: List<CampaignPlace>
        get() {
            val progress = state.progress
            val current = progress.currentStage(stop)
            return progress.openStages(stop).sortedByDescending { it == current }.flatMap { stop.placesIn(it) }
        }

    val progress: CampaignProgress
        get() = state.progress

    fun isEnabled(place: CampaignPlace) = state.canOpen(place.id)

    fun isNext(place: CampaignPlace) = place.id == nextPlaceId
}

// The current three fill a phone's width. Finished ones follow to the side and can be tapped in the picture as well.
@Composable
private fun PromptRow(cards: PromptCards) {
    val places = cards.places
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val shown = if (places.size > CARDS_IN_ROW) CARDS_IN_ROW + PEEK else CARDS_IN_ROW.toFloat()
        val width = ((maxWidth - JourneyGap * (CARDS_IN_ROW - 1)) / shown).coerceAtMost(CardMaxWidth)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(JourneyGap),
        ) {
            places.forEach { PromptCard(cards, it, width) }
        }
    }
}

@Composable
private fun PromptGrid(cards: PromptCards) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = (maxWidth - JourneyGap * (CARDS_IN_ROW - 1)) / CARDS_IN_ROW
        Column(verticalArrangement = Arrangement.spacedBy(JourneyGap)) {
            cards.places.chunked(CARDS_IN_ROW).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(JourneyGap)) {
                    row.forEach { PromptCard(cards, it, width) }
                }
            }
        }
    }
}

@Composable
private fun PromptCard(cards: PromptCards, place: CampaignPlace, width: Dp) {
    val isEnabled = cards.isEnabled(place)
    val name = doodleName(place.promptId)
    val isDone = place.id in cards.progress.placed
    val isStarted = place.id in cards.progress.unfinished
    val isNext = cards.isNext(place)
    val status =
        stringResource(
            when {
                isDone -> R.string.campaign_place_done
                isStarted -> R.string.campaign_place_started
                else -> R.string.campaign_place_missing
            },
        )
    Surface(
        onClick = { cards.onPlace(place.id) },
        enabled = isEnabled,
        modifier =
            Modifier.width(width)
                .fillMaxHeight()
                .semantics {
                    role = Role.Button
                    stateDescription = status
                }
                .testTag("journey_prompt_${place.id}"),
        shape = MaterialTheme.shapes.medium,
        color =
            when {
                isNext && isEnabled -> MaterialTheme.colorScheme.secondaryContainer
                isDone -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
        border =
            when {
                !isEnabled -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                isNext -> inkBorder(3.dp)
                else -> inkBorder(1.5.dp)
            },
    ) {
        Column(
            Modifier.padding(horizontal = CardPadding, vertical = 8.dp).alpha(if (isEnabled) 1f else DISABLED_ALPHA),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            PlaceShape(place, cards.progress)
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge.fittingName(text = name, width = width - CardPadding * 2),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// The shape with the stars of a drawing in the picture or a pencil for one left halfway.
@Composable
private fun PlaceShape(place: CampaignPlace, progress: CampaignProgress) {
    val placed = progress.placed[place.id]
    Box {
        ShapeTile(place.promptId, size = ShapeSize)
        if (placed != null) {
            StarSign(placed.stars, StarSize, Modifier.align(Alignment.BottomCenter).offset(y = 6.dp))
        } else if (place.id in progress.unfinished) {
            StartedMark(Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun StartedMark(modifier: Modifier) {
    Surface(
        modifier = modifier.offset(x = 6.dp, y = 4.dp).size(MarkSize),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
    ) {
        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.padding(3.dp))
    }
}
