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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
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
import de.koehlerspeyer.games.kritzelguess.ui.EraserButton
import de.koehlerspeyer.games.kritzelguess.ui.InkPicture
import de.koehlerspeyer.games.kritzelguess.ui.ToolButton
import de.koehlerspeyer.games.kritzelguess.ui.ToolFace
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.phraseBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private val ChoicePictureSize = 36.dp
/** How much wider the main button is than one beside it. */
internal const val MAIN_WEIGHT = 1.4f

/** Everything the tools' place shows while the player draws, in the order in which [PaperTools] lists its panels. */
private enum class PaperPanelKind {
    Tools,
    Finishing,
    Help,
    HelpWithExample,
    TimeUp,
}

private fun panelFor(attempt: CampaignAttempt) =
    when {
        attempt.isGuessed -> PaperPanelKind.Finishing
        attempt.isTimeUpShown -> PaperPanelKind.TimeUp
        attempt.isHelpShown && attempt.isExampleAllowed -> PaperPanelKind.HelpWithExample
        attempt.isHelpShown -> PaperPanelKind.Help
        else -> PaperPanelKind.Tools
    }

/**
 * The drawing tools, or the robot's help or praise in their place. Beyond [maxHeight] they scroll, as with large text.
 * Without a limit the panel around them scrolls. [isShort] keeps the praise small.
 */
@Composable
internal fun PaperTools(model: PaperModel, isShort: Boolean, maxHeight: Dp? = null) {
    val shown = panelFor(model.attempt)
    val example = examplePicture(model.attempt.place.promptId, isThumbnail = true)
    val scroll = rememberScrollState()
    LaunchedEffect(shown, model.attempt.isSuccessShown) { scroll.scrollTo(0) }
    val modifier = if (maxHeight == null) Modifier else Modifier.heightIn(max = maxHeight).verticalScroll(scroll)
    // The pen is up when the robot announces its success. So the panel may grow, and the paper fits itself above it.
    if (model.attempt.isSuccessShown) {
        SuccessPanel(model, isShort, modifier.padding(PanelPadding))
        return
    }
    SteadyPanels(
        shown = shown.ordinal,
        panels =
            PaperPanelKind.entries.map { kind ->
                {
                    when (kind) {
                        PaperPanelKind.Tools,
                        PaperPanelKind.Finishing -> ToolsPanel(model, isGuessed = kind == PaperPanelKind.Finishing)
                        PaperPanelKind.Help -> HelpPanel(model)
                        PaperPanelKind.HelpWithExample -> HelpPanel(model) { ExampleChoice(model, example) }
                        PaperPanelKind.TimeUp -> TimeUpPanel(model)
                    }
                }
            },
        modifier = modifier,
    )
}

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
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val ink = rememberPaperInk(model.document, attempt)
        RobotOrNotice(model, ink.isBlank)
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton(
                face = ToolFace(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), isLabelShown = false),
                enabled = ink.isUndoAvailable,
                onClick = model.actions::undo,
                modifier = Modifier.fillMaxHeight().testTag("journey_undo"),
            )
            // The robot's success stands, so a guessed drawing can only grow.
            if (!isGuessed) {
                EraserButton(
                    isSelected = ink.isErasing,
                    enabled = ink.isClearAvailable,
                    onClick = model.actions::toggleEraser,
                    modifier = Modifier.fillMaxHeight().testTag("journey_eraser"),
                    isLabelShown = false,
                )
                ToolButton(
                    face = ToolFace(Icons.Rounded.DeleteOutline, stringResource(R.string.clear), isLabelShown = false),
                    enabled = ink.isClearAvailable,
                    onClick = model.actions::clear,
                    modifier = Modifier.fillMaxHeight().testTag("journey_clear"),
                )
            }
            if (isGuessed) {
                MainTool(placeOnScene(model), ButtonDefaults.buttonColors())
            } else {
                // While the robot looks again, there is nothing to press.
                val isReady = !ink.isBlank && !attempt.isChecking && model.state.engine != CampaignEngine.Loading
                val colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    )
                MainTool(finishDrawing(model, isReady), colors)
            }
        }
    }
}

// Only a picture, like the tools beside it.
@Composable
private fun RowScope.MainTool(action: JourneyAction, colors: ButtonColors) {
    val shape = MaterialTheme.shapes.medium
    Button(
        onClick = action.onClick,
        enabled = action.isEnabled,
        modifier =
            Modifier.weight(MAIN_WEIGHT)
                .fillMaxHeight()
                .heightIn(min = 52.dp)
                .comicShadow(
                    shape = shape,
                    color = LocalDoodlePalette.current.shadow,
                    offset = 3.dp,
                    visible = action.isEnabled,
                )
                .testTag(action.tag),
        shape = shape,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        border = if (action.isEnabled) inkBorder() else null,
    ) {
        if (action.picture == null) {
            Icon(action.icon, contentDescription = action.label, modifier = Modifier.size(30.dp))
        } else {
            ActionPicture(action, height = 36.dp)
        }
    }
}

internal data class PaperInk(
    val isBlank: Boolean,
    val isUndoAvailable: Boolean,
    val isClearAvailable: Boolean,
    val isErasing: Boolean,
)

/**
 * What is on the paper and so what can be done with it. A line under the pen changes nothing, because the paper ignores
 * the tools until it is finished. The buttons would only blink with every line.
 */
@Composable
internal fun rememberPaperInk(document: DrawingDocument, attempt: CampaignAttempt): PaperInk {
    val version by document.version.collectAsStateWithLifecycle()
    return remember(document, attempt, version) {
        val drawnBeforeGuess = attempt.guessedStrokes ?: -1
        var strokes = 0
        document.forEachStroke { _, _ -> strokes++ }
        val hasNewLines = document.hasSteps && strokes > drawnBeforeGuess
        PaperInk(
            isBlank = strokes == 0,
            isUndoAvailable = attempt.isPaperOpen && (hasNewLines || attempt.replaced != null),
            isClearAvailable = attempt.isPaperOpen && strokes > 0,
            isErasing = document.isEraser,
        )
    }
}

@Composable
private fun HelpPanel(model: PaperModel, exampleChoice: @Composable RowScope.() -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_help_bubble"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RobotSays(stringResource(R.string.campaign_help_stuck))
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ink = rememberPaperInk(model.document, model.attempt)
            HelpChoice(
                label = stringResource(R.string.campaign_help_keep),
                tag = "journey_help_keep",
                onClick = model.actions::closeHelp,
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(ChoicePictureSize))
            }
            exampleChoice()
            // The button shows the child's own drawing.
            HelpChoice(
                label = stringResource(R.string.campaign_help_use),
                tag = "journey_help_use",
                onClick = model.actions::useMyDrawing,
                isEnabled = !ink.isBlank && !model.state.isDemo,
            ) {
                InkPicture(Modifier.size(ChoicePictureSize)) { model.document.snapshot() }
            }
        }
    }
}

@Composable
private fun RowScope.ExampleChoice(model: PaperModel, example: Bitmap?) {
    HelpChoice(
        label = stringResource(R.string.campaign_help_example),
        tag = "journey_help_example",
        onClick = { model.actions.showExample(true) },
    ) {
        ExampleImage(example, Modifier.size(ChoicePictureSize))
    }
}

/** One of the ways on that the robot offers. */
@Composable
internal fun RowScope.HelpChoice(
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
