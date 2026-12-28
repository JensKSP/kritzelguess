/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState

internal val BubbleTail = 8.dp
private val AvatarSize = 48.dp

// Room for a question and what to do about it, so the tools below stay where they are.
private val BubbleMinHeight = 56.dp
private val SignMinHeight = 34.dp
private val LookBarHeight = 4.dp

/**
 * What the robot says, and in smaller letters what the player can do about it. A [text] that is hardly more than a sign
 * is [spoken] as a whole sentence to screen readers.
 */
internal data class RobotWords(val text: String, val advice: String? = null, val spoken: String? = null) {
    val isSign
        get() = spoken != null
}

/**
 * The robot's side of the conversation on every sheet of paper. A bar fills until it looks at the drawing again. A tap
 * shows all its guesses with their percentages.
 */
@Composable
internal fun RobotBubble(words: RobotWords, round: GameState, isBlank: Boolean, onHistory: () -> Unit) {
    val shape = SpeechBubbleShape(tail = BubbleTail, corner = 14.dp)
    val history =
        Modifier.clip(shape)
            .clickable(
                onClickLabel = stringResource(R.string.guess_history),
                role = Role.Button,
                onClick = onHistory,
            )
    Row(
        Modifier.fillMaxWidth().testTag("robot"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GuesserAvatar(size = AvatarSize)
        Surface(
            modifier =
                Modifier.weight(1f).then(if (round.guessHistory.isEmpty()) Modifier else history).testTag("robot_line"),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = inkBorder(1.5.dp),
        ) {
            Column(Modifier.padding(start = BubbleTail + 10.dp, end = 12.dp, top = 6.dp, bottom = 4.dp)) {
                Column(
                    Modifier.heightIn(min = if (words.isSign) SignMinHeight else BubbleMinHeight),
                    verticalArrangement = Arrangement.Center,
                ) {
                    RobotText(words)
                }
                LookBar(if (isBlank) null else round.lookProgress)
            }
        }
    }
}

@Composable
private fun RobotText(words: RobotWords) {
    val spoken = words.spoken
    val typography = MaterialTheme.typography
    Text(
        text = words.text,
        modifier =
            Modifier.then(if (words.isSign) Modifier.fillMaxWidth() else Modifier).testTag("robot_words").semantics {
                if (spoken != null) contentDescription = spoken
            },
        style = (if (words.isSign) typography.titleLarge else typography.titleMedium).phraseBreaks(),
        maxLines = if (words.advice == null) 2 else 1,
        textAlign = if (words.isSign) TextAlign.Center else null,
        overflow = TextOverflow.Ellipsis,
    )
    words.advice?.let { advice ->
        Text(
            text = advice,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// It keeps its place while the robot waits for new lines.
@Composable
private fun LookBar(progress: Float?) {
    Box(Modifier.fillMaxWidth().height(LookBarHeight).clearAndSetSemantics {}) {
        if (progress != null) {
            val colors = MaterialTheme.colorScheme
            Box(Modifier.fillMaxWidth().height(LookBarHeight).background(colors.surfaceVariant, CircleShape))
            Box(Modifier.fillMaxWidth(progress).height(LookBarHeight).background(colors.tertiary, CircleShape))
        }
    }
}

// The share of the wait that is over, or null while the robot does not wait for a moment but for new lines.
private val GameState.lookProgress: Float?
    get() {
        val wait = if (guessAttempts == 0) firstGuessDelayMs else guessIntervalMs
        val left = nextGuessAtMs - elapsedMilliseconds
        return if (isDrawingEnabled && left in 1..wait) 1 - left / wait.toFloat() else null
    }
