/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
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
private const val AVATAR_ICON_INSET = .2f
private val BubbleTail = 8.dp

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

/** The guesser itself: a mustard robot sticker, shared by the bubble and the wrong-guess banner. */
@Composable
internal fun GuesserAvatar(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = inkBorder(1.5.dp),
    ) {
        Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.padding(size * AVATAR_ICON_INSET))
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
                    GuessLine(stringResource(placeholder(state)), isGuess = false)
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
    Text(
        text = text,
        modifier = Modifier.weight(1f).testTag("fullscreen_guess"),
        style = if (isGuess) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        color = if (isGuess) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun confidenceText(confidence: Float): String =
    stringResource(R.string.guess_percentage, (confidence * CONFIDENCE_PERCENT_SCALE).toInt())

private fun placeholder(state: GameState): Int =
    when {
        state.phase == GamePhase.WaitingToDraw -> R.string.press_start_first
        state.isDemo -> R.string.demo_no_model
        else -> R.string.no_guess_yet
    }

@Composable
private fun ConfidenceBar(confidence: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { confidence },
        modifier = modifier.height(5.dp),
        color = MaterialTheme.colorScheme.primary,
        // The default track is the mustard container, which would read as a second bar.
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}

@Composable
private fun GuessCountdown(state: GameState, modifier: Modifier = Modifier) {
    val remaining = (state.nextGuessAtMs - state.elapsedMilliseconds).coerceAtLeast(0)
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
        overflow = TextOverflow.Ellipsis,
    )
}

/** Wide side panels have room to keep the last few guesses in view instead of an empty gap. */
@Composable
internal fun EarlierGuesses(state: GameState, modifier: Modifier = Modifier) {
    val earlier = state.guessHistory.dropLast(1).asReversed().take(MAX_EARLIER_GUESSES)
    if (earlier.isEmpty()) return
    Column(modifier.fillMaxWidth().testTag("earlier_guesses"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

/** A rounded box with a small tail on the start side, pointing at the avatar. */
private class SpeechBubbleShape(private val tail: Dp, private val corner: Dp) : Shape {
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
