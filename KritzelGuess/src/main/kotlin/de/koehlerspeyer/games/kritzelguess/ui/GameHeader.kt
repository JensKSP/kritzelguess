/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val HIDDEN_PROMPT_WIDTH = .85f
private const val QUESTION_TILT_DEGREES = -6f
private const val SCRIBBLE_MARGIN = .06f
private const val SCRIBBLE_STEP = .45f
private val PROMPT_MIN_SIZE = 20.sp

/**
 * The drawing screen's header: who draws, which round and how hard, the points at stake, then the prompt and the clock.
 * Everything else, such as the model name or banked totals, waits for the round result.
 */
@Composable
internal fun GameHeader(state: GameState, onExit: () -> Unit, promptMaxLines: Int) {
    if (state.isPractice) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onExit, modifier = Modifier.testTag("practice_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
            }
            DrawingPrompt(state, promptMaxLines)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = onExit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.exit_game))
            }
            Column(Modifier.weight(1f)) {
                if (state.isMultiplayer) {
                    Text(
                        text = stringResource(R.string.player_turn, state.players[state.currentPlayerIndex]),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("current_player"),
                    )
                }
                RoundLine(state)
            }
            ScoreHeart(state)
        }
        DrawingPrompt(state, promptMaxLines)
        if (state.roundDurationMs > 0) {
            MaypoleTimer(
                fraction = state.roundTimeLeftMs / state.roundDurationMs.toFloat(),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }
    }
}

// On a narrow phone the difficulty moves under the round rather than cutting the round number off.
@Composable
private fun RoundLine(state: GameState) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(
            text =
                if (state.isAllYouCanDraw) {
                    stringResource(R.string.all_you_can_draw)
                } else {
                    stringResource(R.string.round_label, state.currentRound, state.totalRounds)
                },
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = " · ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(
                text = modelDifficultyName(state.selectedModel),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier.testTag("round_difficulty"),
            )
        }
    }
}

// Points at stake, or the streak in All you can draw, piped on a gingerbread heart; screen readers hear it in full.
@Composable
private fun ScoreHeart(state: GameState) {
    val label =
        if (state.isAllYouCanDraw) {
            stringResource(R.string.streak_score, state.totalScore)
        } else {
            stringResource(R.string.points_label, state.remainingScore)
        }
    GingerbreadHeart(
        text = (if (state.isAllYouCanDraw) state.totalScore else state.remainingScore).toString(),
        modifier =
            Modifier.clearAndSetSemantics {
                text = AnnotatedString(label)
                testTag = "fullscreen_points"
            },
        size = DpSize(width = 58.dp, height = 52.dp),
        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
    )
}

@Composable
internal fun modelDifficultyName(model: DrawingDifficulty): String =
    stringResource(
        when (model) {
            DrawingDifficulty.EASY -> R.string.mode_easy
            DrawingDifficulty.MEDIUM -> R.string.mode_medium
            DrawingDifficulty.HARD -> R.string.mode_difficult
        },
    )

@Composable
private fun DrawingPrompt(state: GameState, promptMaxLines: Int) {
    val voice = LocalPromptVoice.current
    val word = doodleName(state.target)
    val isWordShown = state.phase != GamePhase.WaitingToDraw
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    when {
                        state.isPractice -> R.string.practice_title
                        state.phase == GamePhase.WaitingToDraw -> R.string.prompt_hidden_label
                        else -> R.string.draw_label
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (!isWordShown) {
                HiddenPrompt()
            } else {
                // A long word shrinks before it is cut off, also where the speaker takes room from it.
                val style = MaterialTheme.typography.headlineLarge.syllableBreaks()
                Text(
                    text = word,
                    style = style,
                    maxLines = promptMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = PROMPT_MIN_SIZE, maxFontSize = style.fontSize),
                    modifier = Modifier.testTag("target"),
                )
            }
        }
        if (isWordShown && voice.isAvailable) {
            SpeakerButton(isSpeaking = voice.isSpeaking, onClick = { voice.repeat(word) })
        }
        if (!state.isPractice) RoundClock(state)
    }
}

// The covered prompt: a scribbled-over ink bar with a question-mark sticker, so it reads as
// "secret word" at a glance. Screen readers still hear the explanation.
@Composable
private fun HiddenPrompt() {
    val description = stringResource(R.string.prompt_hidden)
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.padding(top = 4.dp)
            .widthIn(max = 260.dp)
            .fillMaxWidth(HIDDEN_PROMPT_WIDTH)
            .height(40.dp)
            .clip(shape)
            .background(Ink)
            .clearAndSetSemantics {
                contentDescription = description
                testTag = "target"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            // Pencil scribbles across the bar, like a word crossed out on paper.
            val scribble =
                Path().apply {
                    moveTo(x = size.width * SCRIBBLE_MARGIN, y = size.height * .7f)
                    var x = size.width * SCRIBBLE_MARGIN
                    var isUp = true
                    while (x < size.width * (1 - SCRIBBLE_MARGIN)) {
                        x += size.height * SCRIBBLE_STEP
                        lineTo(x = x, y = size.height * if (isUp) .3f else .7f)
                        isUp = !isUp
                    }
                }
            drawPath(
                scribble,
                Himmelblau,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Surface(
            modifier = Modifier.rotate(QUESTION_TILT_DEGREES),
            shape = CircleShape,
            color = Senf,
            contentColor = Ink,
            border = BorderStroke(2.dp, Ink),
        ) {
            Text(
                text = "?",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
