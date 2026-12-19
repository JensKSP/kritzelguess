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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.EarlierGuesses
import de.koehlerspeyer.games.kritzelguess.ui.FillingScrollColumn
import de.koehlerspeyer.games.kritzelguess.ui.KeepScreenOnEffect
import de.koehlerspeyer.games.kritzelguess.ui.KeyShortcutEffect
import de.koehlerspeyer.games.kritzelguess.ui.LocalPromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.RoundHistory
import de.koehlerspeyer.games.kritzelguess.ui.SpeakerButton
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.drawingShortcut
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.syllableBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// The same panels as over the game's paper.
private val PanelShape = RoundedCornerShape(22.dp)
private val PanelMargin = 12.dp
private val PanelMaxWidth = 600.dp
private val SidePanelWidth = 310.dp
private val WideSidePanelWidth = 340.dp
private val ExpandedWidth = 840.dp
private val WordMinSize = 18.sp

// With large text the tools scroll rather than take more than this share of the height from the paper.
private const val TOOLS_MAX_SHARE = .45f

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
 * tools inside their panel, so nothing ever covers the free paper or makes it jump.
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
    BoxWithConstraints(Modifier.fillMaxSize().background(Paper)) {
        val isWide = maxWidth > maxHeight
        val isExpanded = isWide && maxWidth >= ExpandedWidth
        val panelWidth = if (isExpanded) WideSidePanelWidth else SidePanelWidth
        JourneyPaper(model, Modifier.fillMaxSize().padding(end = if (isExpanded) panelWidth + 16.dp else 0.dp))
        if (isWide) {
            SidePanel(model, Modifier.align(Alignment.CenterEnd).padding(8.dp).width(panelWidth).fillMaxHeight())
        } else {
            TopAndBottomPanels(model, toolsMaxHeight = maxHeight * TOOLS_MAX_SHARE)
        }
    }
    if (attempt.isExampleShown) CampaignExample(attempt.place.promptId) { actions.showExample(false) }
    if (isHistoryOpen) RoundHistory(attempt.round) { isHistoryOpen = false }
}

// A short buzz, as for a recognized drawing in the game.
@Composable
private fun SuccessHaptics(isSuccess: Boolean) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(isSuccess) { if (isSuccess) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
}

@Composable
private fun JourneyPaper(model: PaperModel, modifier: Modifier) {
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
            )
        }
    }
}

@Composable
private fun BoxScope.TopAndBottomPanels(model: PaperModel, toolsMaxHeight: Dp) {
    PaperPanel(Modifier.align(Alignment.TopCenter).testTag("journey_header_panel")) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            JourneyBackButton(model.onBack)
            ShapeTile(model.attempt.place.promptId, size = 48.dp)
            PromptWord(model.attempt.place.promptId, Modifier.weight(1f))
            PromptSpeakerButton(model.attempt.place.promptId)
        }
    }
    PaperPanel(Modifier.align(Alignment.BottomCenter).testTag("journey_tools_panel")) {
        PaperTools(model, toolsMaxHeight)
    }
}

@Composable
private fun PaperPanel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier =
            Modifier.padding(PanelMargin)
                .widthIn(max = PanelMaxWidth)
                .fillMaxWidth()
                .comicShadow(PanelShape, LocalDoodlePalette.current.shadow)
                .then(modifier),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
        content = content,
    )
}

@Composable
private fun SidePanel(model: PaperModel, modifier: Modifier) {
    Surface(
        modifier = modifier.comicShadow(PanelShape, LocalDoodlePalette.current.shadow).testTag("journey_side_panel"),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        FillingScrollColumn(
            contentPadding = PaddingValues(top = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            // The word gets a line of its own, as a long one would not fit between the shape and the loudspeaker.
            Row(
                Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JourneyBackButton(model.onBack)
                ShapeTile(model.attempt.place.promptId, size = 48.dp)
                Spacer(Modifier.weight(1f))
                PromptSpeakerButton(model.attempt.place.promptId)
            }
            PromptWord(model.attempt.place.promptId, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            // Earlier guesses get only the room left above the tools, which stay at the bottom edge.
            Box(Modifier.weight(1f).fillMaxWidth()) {
                EarlierGuesses(model.attempt.round, Modifier.padding(horizontal = 16.dp))
            }
            PaperTools(model)
        }
    }
}

@Composable
private fun PromptWord(promptId: String, modifier: Modifier) {
    // A long word shrinks before it is cut off.
    val style = MaterialTheme.typography.headlineLarge.syllableBreaks()
    Text(
        text = doodleName(promptId),
        modifier = modifier.semantics { heading() }.testTag("journey_word"),
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = WordMinSize, maxFontSize = style.fontSize),
    )
}

@Composable
private fun PromptSpeakerButton(promptId: String) {
    val voice = LocalPromptVoice.current
    val word = doodleName(promptId)
    if (voice.isAvailable) SpeakerButton(isSpeaking = voice.isSpeaking, onClick = { voice.repeat(word) })
}
