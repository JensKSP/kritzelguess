/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.ui.GuessPanel
import de.koehlerspeyer.games.kritzelguess.ui.ToolButton
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private val ChoicePictureSize = 36.dp
private const val SEE_WEIGHT = 1.4f

/** Everything the tools' place shows during one drawing, in the order in which [PaperTools] lists its panels. */
private enum class PaperPanelKind {
    Tools,
    Finishing,
    HelpAsked,
    HelpStuck,
    HelpGuessed,
    Success,
}

private fun panelFor(attempt: CampaignAttempt) =
    when {
        attempt.isSuccessShown -> PaperPanelKind.Success
        attempt.isHelpShown && attempt.isGuessed -> PaperPanelKind.HelpGuessed
        attempt.isHelpShown && attempt.isStuck -> PaperPanelKind.HelpStuck
        attempt.isHelpShown -> PaperPanelKind.HelpAsked
        attempt.isGuessed -> PaperPanelKind.Finishing
        else -> PaperPanelKind.Tools
    }

/**
 * The drawing tools, or the robot's help or praise in their place. Beyond [maxHeight] they scroll, as with large text.
 * Without a limit the panel around them scrolls.
 */
@Composable
internal fun PaperTools(model: PaperModel, maxHeight: Dp? = null) {
    val shown = panelFor(model.attempt)
    val example = examplePicture(model.attempt.place.promptId, isThumbnail = true)
    val scroll = rememberScrollState()
    LaunchedEffect(shown) { scroll.scrollTo(0) }
    SteadyPanels(
        shown = shown.ordinal,
        panels =
            PaperPanelKind.entries.map { kind ->
                {
                    when (kind) {
                        PaperPanelKind.Tools,
                        PaperPanelKind.Finishing -> ToolsPanel(model, isGuessed = kind == PaperPanelKind.Finishing)
                        PaperPanelKind.HelpAsked,
                        PaperPanelKind.HelpStuck,
                        PaperPanelKind.HelpGuessed -> HelpPanel(model, kind.helpTexts(), example)
                        PaperPanelKind.Success -> SuccessPanel(model)
                    }
                }
            },
        modifier = if (maxHeight == null) Modifier else Modifier.heightIn(max = maxHeight).verticalScroll(scroll),
    )
}

private fun PaperPanelKind.helpTexts() =
    HelpTexts(isStuck = this == PaperPanelKind.HelpStuck, isGuessed = this == PaperPanelKind.HelpGuessed)

// Shows one of the panels in the room that the tallest one needs. The paper beside them keeps its size whichever shows,
// so nothing jumps under the child's finger.
@Composable
private fun SteadyPanels(shown: Int, panels: List<@Composable () -> Unit>, modifier: Modifier) {
    Layout(
        contents =
            panels.mapIndexed { index, panel ->
                {
                    // The others only lend their height. They are neither drawn nor exposed to touch or screen readers.
                    Box(if (index == shown) Modifier else Modifier.clearAndSetSemantics {}) { panel() }
                }
            },
        modifier = modifier.padding(PanelPadding),
    ) { slots, constraints ->
        val placeables = slots.map { it.single().measure(constraints.copy(minHeight = 0)) }
        val height = placeables.maxOf { it.height }
        layout(width = constraints.maxWidth, height = height) {
            placeables[shown].placeRelative(x = 0, y = (height - placeables[shown].height) / 2)
        }
    }
}

// A scroll container clips at its edge, so the content keeps room for the comic shadow under its main button.
private val PanelPadding = PaddingValues(start = 8.dp, top = 8.dp, end = 12.dp, bottom = 10.dp)

@Composable
private fun ToolsPanel(model: PaperModel, isGuessed: Boolean) {
    val attempt = model.attempt
    val engine = model.state.engine
    // A new drawing waits for the robot. One that it has guessed goes on meanwhile.
    val isWaiting = engine == CampaignEngine.Loading && !attempt.isGuessed
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (isWaiting || engine == CampaignEngine.Unavailable) {
            EngineNotice(engine, model.actions::retryEngine)
        } else {
            // A drawing guessed on an earlier visit comes back without the robot's guesses.
            val guess = attempt.place.promptId.takeIf { attempt.isGuessed }
            GuessPanel(attempt.round, model.onHistory, earlierGuess = guess)
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ink = rememberPaperInk(model.document, attempt)
            ToolButton(
                icon = Icons.AutoMirrored.Rounded.Undo,
                label = stringResource(R.string.undo),
                enabled = ink.isUndoAvailable,
                onClick = model.actions::undo,
                modifier = Modifier.fillMaxHeight().testTag("journey_undo"),
            )
            // The robot's success stands, so a guessed drawing can only grow.
            if (!isGuessed) {
                ToolButton(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.clear),
                    enabled = ink.isClearAvailable,
                    onClick = model.actions::clear,
                    modifier = Modifier.fillMaxHeight().testTag("journey_clear"),
                )
            }
            ToolButton(
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                label = stringResource(R.string.campaign_help),
                enabled = true,
                onClick = model.actions::openHelp,
                modifier = Modifier.fillMaxHeight().testTag("journey_help"),
            )
            if (isGuessed) SeeSceneTool(model)
        }
    }
}

// As wide as the longest word needs, with its picture above the words like the tools beside it.
@Composable
private fun RowScope.SeeSceneTool(model: PaperModel) {
    val action = seeInScene(model)
    val shape = MaterialTheme.shapes.medium
    Button(
        onClick = action.onClick,
        modifier =
            Modifier.weight(SEE_WEIGHT)
                .heightIn(min = 52.dp)
                .comicShadow(shape, LocalDoodlePalette.current.shadow, 3.dp)
                .testTag(action.tag),
        shape = shape,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        border = inkBorder(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(action.icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelMedium.phraseBreaks(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

private data class PaperInk(val isUndoAvailable: Boolean, val isClearAvailable: Boolean, val isUsable: Boolean)

@Composable
private fun rememberPaperInk(document: DrawingDocument, attempt: CampaignAttempt): PaperInk {
    val version by document.version.collectAsStateWithLifecycle()
    return remember(document, attempt, version) {
        val isPenUp = !document.hasActiveStroke
        val drawnBeforeGuess = attempt.guessedStrokes ?: 0
        var strokes = 0
        document.forEachStroke { _, _ -> strokes++ }
        PaperInk(
            isUndoAvailable = isPenUp && attempt.isPaperOpen && strokes > drawnBeforeGuess,
            isClearAvailable = isPenUp && attempt.isPaperOpen && strokes > 0,
            isUsable = isPenUp && strokes > 0,
        )
    }
}

@Composable
private fun seeInScene(model: PaperModel) =
    JourneyAction(
        icon = Icons.Rounded.Landscape,
        label = stringResource(R.string.campaign_farm_see),
        tag = "journey_see_scene",
        onClick = model.actions::seeInScene,
    )

@Composable
private fun HelpPanel(model: PaperModel, texts: HelpTexts, example: Bitmap?) {
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_help_bubble"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RobotSays(text = texts.line(), spoken = texts.speech())
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ink = rememberPaperInk(model.document, model.attempt)
            HelpChoice(
                label = stringResource(R.string.campaign_help_keep),
                tag = "journey_help_keep",
                onClick = model.actions::closeHelp,
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(ChoicePictureSize))
            }
            HelpChoice(
                label = stringResource(R.string.campaign_help_example),
                tag = "journey_help_example",
                onClick = { model.actions.showExample(true) },
            ) {
                ExampleImage(example, Modifier.size(ChoicePictureSize))
            }
            // The button shows the child's own drawing. A guessed one goes to the picture the usual way.
            HelpChoice(
                label = stringResource(texts.lastChoice),
                tag = "journey_help_use",
                onClick = if (texts.isGuessed) model.actions::seeInScene else model.actions::useMyDrawing,
                isEnabled = ink.isUsable && (texts.isGuessed || !model.state.isDemo),
            ) {
                InkPicture(Modifier.size(ChoicePictureSize)) { model.document.snapshot() }
            }
        }
    }
}

@Composable
private fun RowScope.HelpChoice(
    label: String,
    tag: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
    picture: @Composable () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = isEnabled,
        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp).testTag(tag),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        border = if (isEnabled) inkBorder(1.5.dp) else ButtonDefaults.outlinedButtonBorder(enabled = false),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(if (isEnabled) Modifier else Modifier.alpha(DISABLED_ALPHA)) { picture() }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.phraseBreaks(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SuccessPanel(model: PaperModel) {
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_success_bubble"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RobotSays(
            text = stringResource(R.string.campaign_guessed, doodleName(model.attempt.place.promptId)),
            look =
                BubbleLook(
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    style = MaterialTheme.typography.titleMedium,
                ),
        )
        EarnedStars(model.attempt, Modifier.align(Alignment.CenterHorizontally))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            JourneySideButton(
                JourneyAction(
                    icon = Icons.Rounded.Edit,
                    label = stringResource(R.string.campaign_finish_drawing),
                    tag = "journey_finish_drawing",
                    onClick = model.actions::keepDrawing,
                ),
                Modifier.weight(1f),
            )
            JourneyMainButton(seeInScene(model), Modifier.weight(1f))
        }
    }
}
