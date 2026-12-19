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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCallbacks
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingCanvas
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.PaperFit
import de.koehlerspeyer.games.kritzelguess.drawing.visiblePaper
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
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
private val SidePanelMargin = 8.dp
private val PanelMaxWidth = 600.dp
private val SidePanelWidth = 310.dp
private val WideSidePanelWidth = 340.dp
private val ExpandedWidth = 840.dp
private val WordMinSize = 18.sp

// With large text the tools scroll rather than take more than this share of the height from the paper.
private const val TOOLS_MAX_SHARE = .45f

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
        if (isWide) {
            SidePanel(
                model,
                Modifier.align(Alignment.CenterEnd)
                    // Beside the expanded panel the paper ends before it.
                    .onSizeChanged { if (!isExpanded) covered.end = it.width }
                    .padding(SidePanelMargin)
                    .width(panelWidth)
                    .fillMaxHeight(),
            )
        } else {
            TopAndBottomPanels(model, covered, toolsMaxHeight = maxHeight * TOOLS_MAX_SHARE)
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
    }
}

@Composable
private fun BoxScope.TopAndBottomPanels(model: PaperModel, covered: CoveredPaper, toolsMaxHeight: Dp) {
    PaperPanel(
        modifier = Modifier.align(Alignment.TopCenter).onSizeChanged { covered.top = it.height },
        tag = "journey_header_panel",
    ) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            JourneyBackButton(model.onBack)
            ShapeTile(model.attempt.place.promptId, size = 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PromptWord(model.attempt.place.promptId, Modifier)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DaylightBar(model.attempt.daylightUsedMs, Modifier.weight(1f))
                    StarsInReach(model.attempt)
                }
            }
            PromptSpeakerButton(model.attempt.place.promptId)
        }
    }
    PaperPanel(
        modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { covered.bottom = it.height },
        tag = "journey_tools_panel",
    ) {
        PaperTools(model, toolsMaxHeight)
    }
}

@Composable
private fun PaperPanel(tag: String, modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier =
            modifier
                .padding(PanelMargin)
                .widthIn(max = PanelMaxWidth)
                .fillMaxWidth()
                .comicShadow(PanelShape, LocalDoodlePalette.current.shadow)
                .testTag(tag),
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
                // The sun and the stars take the room that is free anyway, so the panel stays as high as it was.
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StarsInReach(model.attempt)
                    DaylightBar(model.attempt.daylightUsedMs, Modifier.fillMaxWidth())
                }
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

// The stars a guess would earn now. One goes out after too many wrong guesses and another at sunset.
@Composable
private fun StarsInReach(attempt: CampaignAttempt) {
    val stars = attempt.starsInReach
    val text = if (attempt.isGuessed) R.string.campaign_stars else R.string.campaign_stars_in_reach
    StarRow(
        stars = stars,
        size = 20.dp,
        modifier = Modifier.testTag("journey_stars"),
        description = stringResource(text, stars, MAX_STARS),
    )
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
