/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState

private const val MAX_EARLIER_GUESSES = 4

/**
 * The robot beside the paper of a game: how to begin, and what it takes the drawing for. A tap shows all its guesses.
 */
@Composable
internal fun GuessPanel(state: GameState, isBlank: Boolean, onHistory: () -> Unit) =
    RobotBubble(words = robotWords(state, isBlank), round = state, isBlank = isBlank, onHistory = onHistory)

@Composable
private fun robotWords(state: GameState, isBlank: Boolean): RobotWords {
    val guess = state.guessHistory.lastOrNull()
    return when {
        state.isLoading -> RobotWords(stringResource(R.string.model_loading))
        state.phase == GamePhase.WaitingToDraw -> RobotWords(stringResource(R.string.press_start_first))
        guess != null && state.phase == GamePhase.Recognized ->
            RobotWords(stringResource(R.string.campaign_guessed, doodleName(guess.label)))
        isBlank -> RobotWords(stringResource(R.string.campaign_draw_hint))
        guess == null ->
            RobotWords(stringResource(if (state.isDemo) R.string.demo_no_model else R.string.campaign_watching))
        else ->
            RobotWords(
                text = stringResource(R.string.campaign_guess_question, doodleName(guess.label)),
                advice = stringResource(R.string.campaign_guess_wrong).takeIf { state.isDrawingEnabled },
            )
    }
}

@Composable
private fun confidenceText(confidence: Float): String =
    stringResource(R.string.guess_percentage, (confidence * CONFIDENCE_PERCENT_SCALE).toInt())

@Composable
private fun ConfidenceBar(confidence: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { confidence },
        modifier = modifier.height(5.dp),
        color = MaterialTheme.colorScheme.tertiary,
        // The default track is the mustard container, which would read as a second bar.
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}

/** Wide side panels have room to keep the last few guesses in view instead of an empty gap. */
@Composable
internal fun EarlierGuesses(state: GameState, modifier: Modifier = Modifier) {
    val earlier = state.guessHistory.dropLast(1).asReversed().take(MAX_EARLIER_GUESSES)
    if (earlier.isEmpty()) return
    // Only whole rows that fit the room left above the tools appear, so new guesses never push the tools away.
    WholeRows(modifier.fillMaxWidth().testTag("earlier_guesses"), gap = 4.dp) {
        Text(
            stringResource(R.string.guess_history),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        earlier.forEach { guess ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = doodleName(guess.label),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ConfidenceBar(guess.confidence, Modifier.width(48.dp))
                Text(
                    confidenceText(guess.confidence),
                    Modifier.width(40.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

// Stacks rows top-down and leaves out any row that would not fit whole; a heading without a row under it goes too.
@Composable
private fun WholeRows(modifier: Modifier, gap: Dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val space = gap.roundToPx()
        val rows = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val bottoms = rows.runningFold(-space) { bottom, row -> bottom + space + row.height }.drop(1)
        val count = bottoms.count { it <= constraints.maxHeight }.takeIf { it >= 2 } ?: 0
        val height = if (count == 0) 0 else bottoms[count - 1]
        layout(
            width = constraints.maxWidth,
            height = height.coerceIn(minimumValue = constraints.minHeight, maximumValue = constraints.maxHeight),
        ) {
            rows.take(count).forEachIndexed { index, row -> row.placeRelative(x = 0, y = bottoms[index] - row.height) }
        }
    }
}

/** A rounded box with a small tail on the start side, pointing at the avatar. */
internal class SpeechBubbleShape(private val tail: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tailPx = with(density) { tail.toPx() }
        val radius = with(density) { corner.toPx() }.coerceAtMost(size.height / 2)
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val left = if (isRtl) 0f else tailPx
        val right = if (isRtl) size.width - tailPx else size.width
        val body =
            Path().apply {
                addRoundRect(
                    RoundRect(
                        left = left,
                        top = 0f,
                        right = right,
                        bottom = size.height,
                        cornerRadius = CornerRadius(radius),
                    ),
                )
            }
        val middle = size.height / 2
        // The tail overlaps the body by a pixel so the union leaves no seam in the outline.
        val base = if (isRtl) right - 1f else left + 1f
        val tip = if (isRtl) size.width else 0f
        val pointer =
            Path().apply {
                moveTo(x = base, y = middle - tailPx)
                lineTo(x = tip, y = middle)
                lineTo(x = base, y = middle + tailPx)
                close()
            }
        return Outline.Generic(Path.combine(operation = PathOperation.Union, path1 = body, path2 = pointer))
    }
}
