/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.DialogCloseButton
import de.koehlerspeyer.games.kritzelguess.ui.DialogParts
import de.koehlerspeyer.games.kritzelguess.ui.Dismissal
import de.koehlerspeyer.games.kritzelguess.ui.DoodleDialog
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.syllableBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import kotlin.math.roundToInt

/** The card on blank paper where the player chooses what to draw. */
@Composable
internal fun BoxScope.ChoiceCard(model: PaperModel, isShown: Boolean) {
    val place = model.attempt.place
    // It takes the touches, so none leaves ink. It goes at once, so the first line can start while the card still
    // fades.
    if (isShown) Spacer(Modifier.matchParentSize().clearAndSetSemantics {}.pointerInput(Unit) { detectTapGestures() })
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn() + scaleIn(initialScale = SMALL_CARD),
        exit = fadeOut() + scaleOut(targetScale = LARGE_CARD),
    ) {
        Box(Modifier.shrinkToFit().padding(CardMargin), contentAlignment = Alignment.TopCenter) {
            CardFrame(Modifier.padding(bottom = StartButtonSize / 2)) {
                Choices(model)
                WordOnCard(place.promptId)
            }
            StartButton(isShown, model.actions::startDrawing, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** The same choice for a window without room for the card. It scrolls, and Back leaves it for the picture. */
@Composable
internal fun ChoiceDialog(model: PaperModel) {
    val start = model.actions::startDrawing
    DoodleDialog(
        title = doodleName(model.attempt.place.promptId),
        onDismiss = model.onBack,
        parts =
            DialogParts(
                alignment = Alignment.CenterHorizontally,
                dismissal = Dismissal.BackOnly,
                buttons = {
                    DialogCloseButton(
                        stringResource(R.string.profile_welcome_confirm),
                        start,
                        Modifier.testTag("journey_start"),
                    )
                },
            ),
    ) {
        Choices(model)
    }
}

// An extra has only one drawing.
@Composable
private fun Choices(model: PaperModel) {
    val place = model.attempt.place
    if (place.isExtra) {
        ExtraPicture(place.promptId, size = ExtraSize)
    } else {
        LevelChoices(place, model.state.progress.stars(place), onChoose = model.actions::chooseLevel)
    }
}

// The choices and the name of the one that counts.
@Composable
private fun CardFrame(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier =
            modifier
                .comicShadow(CardShape, Ink, offset = 6.dp)
                .background(Paper, CardShape)
                .border(BorderStroke(2.4.dp, Ink), CardShape)
                .widthIn(min = CardWidth, max = CardMaxWidth)
                .padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = StartButtonSize / 2 + 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

// Screen readers find the word in the header.
@Composable
private fun WordOnCard(promptId: String) {
    Text(
        text = doodleName(promptId),
        modifier = Modifier.clearAndSetSemantics {},
        style = MaterialTheme.typography.displaySmall.syllableBreaks(),
        textAlign = TextAlign.Center,
        color = Ink,
    )
}

@Composable
private fun StartButton(isEnabled: Boolean, onStart: () -> Unit, modifier: Modifier) {
    val label = stringResource(R.string.profile_welcome_confirm)
    PencilMark(
        size = StartButtonSize,
        isNext = true,
        modifier =
            modifier
                .testTag("journey_start")
                .clickable(enabled = isEnabled, role = Role.Button, onClick = onStart)
                .semantics { contentDescription = label },
    )
}

private val ExtraSize = 120.dp
private val StartButtonSize = 72.dp
private val CardShape = RoundedCornerShape(22.dp)
private val CardWidth = 230.dp
private val CardMaxWidth = 300.dp
private val CardMargin = 12.dp
private const val SMALL_CARD = .82f
private const val LARGE_CARD = 1.08f

// With large text the card is taller than the paper that is left. It shrinks as a whole, and the button keeps its size.
private fun Modifier.shrinkToFit(): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val share = if (content.height > constraints.maxHeight) constraints.maxHeight.toFloat() / content.height else 1f
    val width = (content.width * share).roundToInt()
    val height = (content.height * share).roundToInt()
    layout(width = width, height = height) {
        content.placeWithLayer(x = (width - content.width) / 2, y = (height - content.height) / 2) {
            scaleX = share
            scaleY = share
        }
    }
}
