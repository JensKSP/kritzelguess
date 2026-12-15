/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState

private const val MAX_EARLIER_GUESSES = 4
internal val BubbleTail = 8.dp

/**
 * The guesser's speech bubble: its latest guess with the confidence, and when it will look again. One row beside a
 * small robot avatar keeps the panel short, so the canvas gets the room.
 */
@Composable
internal fun GuessPanel(state: GameState, onHistory: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().testTag("guess_panel"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GuesserAvatar()
        GuessBubble(state, Modifier.weight(1f))
        TextButton(
            onClick = onHistory,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            Text(stringResource(R.string.history_short))
        }
    }
}

@Composable
private fun GuessBubble(state: GameState, modifier: Modifier) {
    val latest = state.guessHistory.lastOrNull()
    Surface(
        modifier = modifier,
        shape = SpeechBubbleShape(tail = BubbleTail, corner = 14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = inkBorder(1.5.dp),
    ) {
        // Both lines always exist, so a new guess never changes the height of the tools underneath.
        Column(Modifier.padding(start = BubbleTail + 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)) {
            Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                if (latest == null) {
                    GuessLine(placeholder(state), isGuess = false)
                } else {
                    GuessLine(doodleName(latest.label), isGuess = true)
                    Text(confidenceText(latest.confidence), style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                latest?.let { ConfidenceBar(it.confidence, Modifier.width(56.dp)) }
                GuessCountdown(state, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun RowScope.GuessLine(text: String, isGuess: Boolean) {
    val style = if (isGuess) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Text(
        text = text,
        modifier = Modifier.weight(1f).testTag("fullscreen_guess"),
        style = style,
        color = if (isGuess) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        // A remark shrinks a little in the narrow landscape panel, because a joke without its end is none.
        autoSize = if (isGuess) null else TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize),
    )
}

@Composable
private fun confidenceText(confidence: Float): String =
    stringResource(R.string.guess_percentage, (confidence * CONFIDENCE_PERCENT_SCALE).toInt())

@Composable
private fun placeholder(state: GameState): String =
    when {
        state.phase == GamePhase.WaitingToDraw -> stringResource(R.string.press_start_first)
        state.isDemo -> stringResource(R.string.demo_no_model)
        else -> waitingLine(state)
    }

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

@Composable
private fun GuessCountdown(state: GameState, modifier: Modifier = Modifier) {
    val remaining = (state.nextGuessAtMs - state.elapsedMilliseconds).coerceAtLeast(0)
    val isCounting = !state.isLoading && remaining > 0
    Text(
        text =
            when {
                state.isLoading -> stringResource(R.string.model_loading)
                remaining > 0 ->
                    stringResource(
                        if (state.guessAttempts == 0) R.string.first_guess_countdown else R.string.next_guess_countdown,
                        remaining / MILLIS_PER_SECOND.toDouble(),
                    )
                else -> stringResource(R.string.waiting_new_ink)
            },
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        // Long translations lose their start rather than the seconds, which are the part that changes.
        overflow = if (isCounting) TextOverflow.StartEllipsis else TextOverflow.Ellipsis,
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
