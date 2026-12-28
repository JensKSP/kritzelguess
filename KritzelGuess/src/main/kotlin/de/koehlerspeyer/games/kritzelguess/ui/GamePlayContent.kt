/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// Panels float over the squared paper like comic captions.
private val PanelShape = RoundedCornerShape(22.dp)

private data class GameLayout(val isLandscape: Boolean, val isExpandedLandscape: Boolean, val panelWidth: Dp)

/** Extra content for nearby multiplayer: who is still drawing, and whether this device must keep Skip hidden. */
internal data class GamePlayExtras(
    val isSkipAllowed: Boolean = true,
    val result: (@Composable () -> Unit)? = null,
    val example: RoundExample? = null,
    val status: (@Composable () -> Unit)? = null,
)

@Composable
@OptIn(ExperimentalComposeUiApi::class)
internal fun GamePlayContent(
    presentation: GamePresentation,
    onExit: () -> Unit,
    onHistory: () -> Unit,
    extras: GamePlayExtras = GamePlayExtras(),
) {
    KeyShortcutEffect { event ->
        drawingShortcut(event, onUndo = presentation.viewModel::undo, onClear = presentation.viewModel::clear)
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Paper).semantics { testTagsAsResourceId = true }) {
        val isLandscape = maxWidth > maxHeight
        val isExpandedLandscape = isLandscape && maxWidth >= 840.dp
        val panelWidth = if (isExpandedLandscape) 340.dp else 310.dp
        val layout = GameLayout(isLandscape, isExpandedLandscape, panelWidth)
        val playArea =
            if (isExpandedLandscape) {
                Modifier.fillMaxSize().padding(end = panelWidth + 16.dp)
            } else {
                Modifier.fillMaxSize()
            }
        GameCanvas(presentation, layout, playArea)
        if (isLandscape) {
            extras.example?.let { example ->
                RoundExampleOverlay(
                    example,
                    Modifier.matchParentSize().padding(12.dp).padding(end = panelWidth + 12.dp),
                )
            }
            LandscapePanel(
                presentation = presentation,
                actions = PanelActions(onExit, onHistory, extras),
                modifier = Modifier.align(Alignment.CenterEnd).padding(8.dp).width(panelWidth).fillMaxHeight(),
            )
        } else {
            PortraitPanels(presentation, PanelActions(onExit, onHistory, extras))
        }
    }
}

@Composable
private fun GameCanvas(presentation: GamePresentation, layout: GameLayout, modifier: Modifier) {
    val guessLabel = latestGuessLabel(presentation)
    Box(modifier) {
        key(presentation.state.sessionId, presentation.state.roundId) {
            DrawingCanvas(
                document = presentation.viewModel.document,
                enabled = presentation.state.isDrawingEnabled,
                callbacks =
                    DrawingCallbacks(
                        onBegin = presentation.viewModel::begin,
                        onPoint = presentation.viewModel::point,
                        onFinish = presentation.viewModel::finish,
                    ),
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Nearby rounds start together on a shared countdown, never from a local Start button.
        if (presentation.state.phase == GamePhase.WaitingToDraw && !presentation.state.isNetworkGame) {
            ReadyCard(presentation.state, presentation.viewModel, Modifier.align(Alignment.Center))
        }
        PromptFlash(
            presentation.isShowPrompt && presentation.state.phase == GamePhase.Drawing,
            presentation.state.target,
            Modifier.align(Alignment.Center),
        )
        SuccessShine(presentation.state.phase == GamePhase.Recognized, Modifier.matchParentSize()) { paper ->
            DrawingBounds(left = 0f, top = 0f, right = paper.width.toFloat(), bottom = paper.height.toFloat())
        }
        // The end padding centers the stamp in the paper left free beside a floating landscape panel.
        SauberStamp(
            presentation.state.phase == GamePhase.Recognized,
            Modifier.align(Alignment.Center)
                .padding(
                    end = if (layout.isLandscape && !layout.isExpandedLandscape) layout.panelWidth + 16.dp else 0.dp,
                )
                .offset(x = 64.dp, y = 96.dp),
        )
        if (layout.isLandscape) {
            WrongGuessFlash(
                presentation.isShowWrongGuess,
                guessLabel,
                Modifier.align(Alignment.TopStart)
                    .padding(
                        start = 12.dp,
                        top = 12.dp,
                        end = if (layout.isExpandedLandscape) 12.dp else layout.panelWidth + 24.dp,
                    )
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
            )
        }
    }
}

private data class PanelActions(val onExit: () -> Unit, val onHistory: () -> Unit, val extras: GamePlayExtras)

@Composable
private fun LandscapePanel(presentation: GamePresentation, actions: PanelActions, modifier: Modifier) {
    // The panel never grows into the canvas: the word and the status on top, the robot and the drawing tools pinned to
    // the bottom edge where the hand rests.
    Surface(
        modifier = modifier.comicShadow(PanelShape, LocalDoodlePalette.current.shadow).testTag("game_side_panel"),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        FillingScrollColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            GameHeader(presentation.state, actions.onExit, promptMaxLines = 2)
            actions.extras.status?.invoke()
            // Earlier guesses get only the room left above the tools, which stay pinned to the bottom.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (actions.extras.result == null) {
                    EarlierGuesses(presentation.state, Modifier.padding(horizontal = 4.dp))
                }
            }
            DemoNotice(presentation.state.isDemo)
            if (actions.extras.result != null) {
                actions.extras.result.invoke()
            } else {
                GuessPanel(presentation.state, isPaperBlank(presentation), actions.onHistory)
                DrawingTools(
                    vm = presentation.viewModel,
                    state = presentation.state,
                    revision = presentation.revision,
                    allowSkip = actions.extras.isSkipAllowed,
                )
            }
        }
    }
}

@Composable
private fun PortraitHeader(presentation: GamePresentation, actions: PanelActions, modifier: Modifier) {
    Surface(
        modifier = modifier.comicShadow(PanelShape, LocalDoodlePalette.current.shadow).testTag("game_header_panel"),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Column(Modifier.padding(8.dp)) {
            GameHeader(presentation.state, actions.onExit, promptMaxLines = 1)
            actions.extras.status?.invoke()
            DemoNotice(presentation.state.isDemo)
        }
    }
}

@Composable
private fun BoxScope.PortraitPanels(presentation: GamePresentation, actions: PanelActions) {
    var headerHeight by remember { mutableIntStateOf(0) }
    var toolsHeight by remember { mutableIntStateOf(0) }
    val headerOffset = with(LocalDensity.current) { headerHeight.toDp() } + 18.dp
    val toolsOffset = with(LocalDensity.current) { toolsHeight.toDp() } + 18.dp
    val guessLabel = latestGuessLabel(presentation)
    PortraitHeader(
        presentation,
        actions,
        Modifier.align(Alignment.TopCenter).padding(12.dp).widthIn(max = 600.dp).fillMaxWidth().onSizeChanged { size ->
            headerHeight = size.height
        },
    )
    WrongGuessFlash(
        presentation.isShowWrongGuess,
        guessLabel,
        Modifier.align(Alignment.TopCenter)
            .offset(y = headerOffset)
            .padding(horizontal = 12.dp)
            .widthIn(max = 360.dp)
            .fillMaxWidth(),
    )
    actions.extras.example?.let { example ->
        RoundExampleOverlay(
            example,
            Modifier.matchParentSize().padding(horizontal = 12.dp).padding(top = headerOffset, bottom = toolsOffset),
        )
    }
    Surface(
        modifier =
            Modifier.align(Alignment.BottomCenter)
                .padding(12.dp)
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .onSizeChanged { size -> toolsHeight = size.height }
                .comicShadow(PanelShape, LocalDoodlePalette.current.shadow)
                .testTag("game_tools_panel"),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Column(Modifier.padding(8.dp)) {
            StableDrawingControls(result = actions.extras.result) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GuessPanel(presentation.state, isPaperBlank(presentation), actions.onHistory)
                    DrawingTools(
                        vm = presentation.viewModel,
                        state = presentation.state,
                        revision = presentation.revision,
                        allowSkip = actions.extras.isSkipAllowed,
                    )
                }
            }
        }
    }
}

// Every change of the paper comes with a new revision.
@Composable
private fun isPaperBlank(presentation: GamePresentation): Boolean =
    remember(presentation.viewModel, presentation.revision) { presentation.viewModel.document.isEmpty }

@Composable
private fun latestGuessLabel(presentation: GamePresentation): String =
    presentation.state.guessHistory
        .lastOrNull()
        ?.let { guess ->
            doodleName(guess.label)
        }
        .orEmpty()
