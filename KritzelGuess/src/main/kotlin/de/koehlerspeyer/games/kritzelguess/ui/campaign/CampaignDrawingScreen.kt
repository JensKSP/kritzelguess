/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.PaperFit
import de.koehlerspeyer.games.kritzelguess.drawing.visiblePaper
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.EarlierGuesses
import de.koehlerspeyer.games.kritzelguess.ui.FillingScrollColumn
import de.koehlerspeyer.games.kritzelguess.ui.KeepScreenOnEffect
import de.koehlerspeyer.games.kritzelguess.ui.KeyShortcutEffect
import de.koehlerspeyer.games.kritzelguess.ui.RoundHistory
import de.koehlerspeyer.games.kritzelguess.ui.SauberStamp
import de.koehlerspeyer.games.kritzelguess.ui.SuccessShine
import de.koehlerspeyer.games.kritzelguess.ui.WrongGuessFlash
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.drawingShortcut
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.rememberWrongGuessFlash
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// The same panels as over the game's paper.
private val PanelShape = RoundedCornerShape(22.dp)
private val PanelMargin = 12.dp
private val SidePanelMargin = 8.dp
private val PanelMaxWidth = 600.dp
private val SidePanelWidth = 310.dp
private val WideSidePanelWidth = 340.dp
private val ExpandedWidth = 840.dp

// With large text the tools scroll rather than take more than this share of the height from the paper.
private const val TOOLS_MAX_SHARE = .45f

// Below this height, as on a phone on its side, the robot celebrates in less room.
private val ShortHeight = 480.dp

// Below this height, as in half of a phone on its side, the paper needs the room of the tiles.
private val TinyHeight = 380.dp

/**
 * How much of the paper's edges the panels cover. They float over the paper, so the drawing itself knows nothing about
 * them.
 */
private class CoveredPaper {
    var top by mutableIntStateOf(0)
    var end by mutableIntStateOf(0)
    var bottom by mutableIntStateOf(0)

    fun free(paper: IntSize, direction: LayoutDirection): DrawingBounds {
        val isEndLeft = direction == LayoutDirection.Rtl
        return DrawingBounds(
            left = if (isEndLeft) end.toFloat() else 0f,
            top = top.toFloat(),
            right = (if (isEndLeft) paper.width else paper.width - end).toFloat(),
            bottom = (paper.height - bottom).toFloat(),
        )
    }
}

/** What the panels around the paper need. */
internal data class PaperModel(
    val state: CampaignUiState,
    val attempt: CampaignAttempt,
    val document: DrawingDocument,
    val actions: CampaignActions,
    val onBack: () -> Unit,
    val onHistory: () -> Unit,
)

/**
 * Blank paper for one place, with the same panels as in the game. The robot's help and its praise take the place of the
 * tools inside their panel. While the player draws, nothing covers the free paper or makes it jump.
 */
@Composable
internal fun CampaignDrawingScreen(
    state: CampaignUiState,
    document: DrawingDocument,
    actions: CampaignActions,
    onBack: () -> Unit,
) {
    val attempt = state.attempt ?: return
    var isHistoryOpen by rememberSaveable(attempt.round.roundId) { mutableStateOf(false) }
    val model =
        PaperModel(
            state = state,
            attempt = attempt,
            document = document,
            actions = actions,
            onBack = onBack,
            onHistory = { isHistoryOpen = true },
        )
    KeepScreenOnEffect(isOn = true)
    KeyShortcutEffect { event -> drawingShortcut(event, onUndo = actions::undo, onClear = actions::clear) }
    SuccessHaptics(attempt.isSuccessShown)
    PaperAndPanels(model)
    if (attempt.isExampleShown) CampaignExample(attempt.place.promptId) { actions.showExample(false) }
    if (isHistoryOpen) RoundHistory(attempt.round) { isHistoryOpen = false }
}

@Composable
private fun PaperAndPanels(model: PaperModel) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Paper)) {
        val isWide = isSideBySide(width = maxWidth, height = maxHeight)
        val isExpanded = isWide && maxWidth >= ExpandedWidth
        val panelWidth = if (isExpanded) WideSidePanelWidth else SidePanelWidth
        val covered = remember(key1 = isWide, key2 = isExpanded) { CoveredPaper() }
        // Matching the parent, the paper is measured after the panels and so knows what they cover.
        val paper = Modifier.matchParentSize()
        JourneyPaper(model, covered, if (isExpanded) paper.padding(end = panelWidth + SidePanelMargin * 2) else paper)
        val isShort = maxHeight < ShortHeight
        if (isWide) {
            SidePanel(
                model,
                isShort,
                Modifier.align(Alignment.CenterEnd)
                    // Beside the expanded panel the paper ends before it.
                    .onSizeChanged { if (!isExpanded) covered.end = it.width }
                    .padding(SidePanelMargin)
                    .width(panelWidth)
                    .fillMaxHeight(),
            )
        } else {
            TopAndBottomPanels(
                model = model,
                covered = covered,
                isShort = isShort,
                isTiny = maxHeight < TinyHeight,
                toolsMaxHeight = maxHeight * TOOLS_MAX_SHARE,
            )
        }
    }
}

// A short buzz, as for a recognized drawing in the game.
@Composable
private fun SuccessHaptics(isSuccess: Boolean) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(isSuccess) { if (isSuccess) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
}

@Composable
private fun JourneyPaper(model: PaperModel, covered: CoveredPaper, modifier: Modifier) {
    val direction = LocalLayoutDirection.current
    Box(modifier.testTag("journey_paper")) {
        key(model.attempt.round.sessionId, model.attempt.round.roundId, model.attempt.place.id) {
            DrawingCanvas(
                document = model.document,
                enabled = model.attempt.isPaperOpen,
                callbacks =
                    DrawingCallbacks(
                        onBegin = model.actions::begin,
                        onPoint = model.actions::point,
                        onFinish = model.actions::finish,
                    ),
                modifier = Modifier.fillMaxSize(),
                fit =
                    PaperFit(freeArea = { listOf(covered.top, covered.end, covered.bottom) }) { size ->
                        visiblePaper(
                            strokes = model.document.snapshot().strokes,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                            free = covered.free(size, direction),
                        )
                    },
            )
        }
        val free =
            with(LocalDensity.current) {
                PaddingValues(top = covered.top.toDp(), end = covered.end.toDp(), bottom = covered.bottom.toDp())
            }
        SuccessShine(model.attempt.isSuccessShown, Modifier.matchParentSize()) { covered.free(it, direction) }
        Box(Modifier.matchParentSize().padding(free)) {
            SauberStamp(model.attempt.isSuccessShown, Modifier.align(Alignment.Center).offset(x = 64.dp, y = 96.dp))
            JourneyGuessFlash(model.attempt.round, Modifier.align(Alignment.TopCenter))
        }
        StartHint(model, Modifier.matchParentSize().padding(free))
    }
}

// A guess shows over the paper as in the games against the clock.
@Composable
private fun JourneyGuessFlash(round: GameState, modifier: Modifier) {
    WrongGuessFlash(
        isVisible = rememberWrongGuessFlash(round),
        label = round.guessHistory.lastOrNull()?.let { doodleName(it.label) }.orEmpty(),
        modifier =
            modifier.padding(horizontal = PanelMargin, vertical = 6.dp).widthIn(max = GuessMaxWidth).fillMaxWidth(),
    )
}

private val GuessMaxWidth = 360.dp

@Composable
private fun BoxScope.TopAndBottomPanels(
    model: PaperModel,
    covered: CoveredPaper,
    isShort: Boolean,
    isTiny: Boolean,
    toolsMaxHeight: Dp,
) {
    PaperPanel(
        modifier = Modifier.align(Alignment.TopCenter).onSizeChanged { covered.top = it.height },
        tag = "journey_header_panel",
    ) {
        PaperHeader(model, isTiny, Modifier.padding(8.dp))
    }
    PaperPanel(
        modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { covered.bottom = it.height },
        tag = "journey_tools_panel",
        color = panelColor(model.attempt),
    ) {
        PaperTools(model, isShort, toolsMaxHeight)
    }
}

@Composable
private fun panelColor(attempt: CampaignAttempt) =
    if (attempt.isSuccessShown) successColor else MaterialTheme.colorScheme.surface

@Composable
private fun PaperPanel(
    tag: String,
    modifier: Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier =
            modifier
                .padding(PanelMargin)
                .widthIn(max = PanelMaxWidth)
                .fillMaxWidth()
                .comicShadow(PanelShape, LocalDoodlePalette.current.shadow)
                .testTag(tag),
        shape = PanelShape,
        color = color,
        border = inkBorder(),
        content = content,
    )
}

@Composable
private fun SidePanel(model: PaperModel, isShort: Boolean, modifier: Modifier) {
    Surface(
        modifier = modifier.comicShadow(PanelShape, LocalDoodlePalette.current.shadow).testTag("journey_side_panel"),
        shape = PanelShape,
        color = panelColor(model.attempt),
        border = inkBorder(),
    ) {
        FillingScrollColumn(
            contentPadding = PaddingValues(top = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            PaperHeader(model, isTiny = false, Modifier.padding(horizontal = 8.dp))
            // Earlier guesses get only the room left above the tools, which stay at the bottom edge.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                EarlierGuesses(model.attempt.round, Modifier.padding(horizontal = 16.dp))
            }
            PaperTools(model, isShort)
        }
    }
}
