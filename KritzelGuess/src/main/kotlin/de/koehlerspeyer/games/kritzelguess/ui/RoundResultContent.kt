/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import kotlinx.coroutines.delay

private const val RESULT_COUNTDOWN_INTERVAL_MS = 1000L
private const val SUCCESS_TILT_DEGREES = -8f

internal data class ResultCountdown(val secondsLeft: Int, val onCancel: () -> Unit)

/** [isCompact] shows the result in the drawing tools' place. Meanwhile the example may cover the paper. */
internal data class RoundResultLook(val isCompact: Boolean = false, val isExampleShown: Boolean = false)

internal data class RoundResultActions(val onNext: () -> Unit, val onExit: () -> Unit, val onHistory: () -> Unit)

@Composable
internal fun RoundResultContent(
    state: GameState,
    autoAdvanceSeconds: Int,
    actions: RoundResultActions,
    drawing: () -> DrawingSnapshot,
    look: RoundResultLook = RoundResultLook(),
) {
    val result = state.roundResults.last()
    val isRecognized = result.outcome == RoundOutcome.RECOGNIZED
    val isAutoAdvanceAvailable = isRecognized && !state.areAllTurnsFinished && autoAdvanceSeconds > 0
    // Saved, so a share cancelled before the Activity is recreated does not restart the countdown.
    var isAutoAdvance by rememberSaveable(result, autoAdvanceSeconds) { mutableStateOf(isAutoAdvanceAvailable) }
    var secondsLeft by rememberSaveable(result, autoAdvanceSeconds) { mutableIntStateOf(autoAdvanceSeconds) }
    val isCountingDown = isAutoAdvance && !state.isPaused
    LaunchedEffect(result, isCountingDown) {
        if (isCountingDown) {
            while (secondsLeft > 0) {
                delay(RESULT_COUNTDOWN_INTERVAL_MS)
                secondsLeft--
            }
            actions.onNext()
        }
    }
    // Whoever looks at the example takes the time for it.
    LaunchedEffect(look.isExampleShown) { if (look.isExampleShown) isAutoAdvance = false }
    val share = rememberRoundShare(state = state, result = result, drawing = drawing)
    // The share sheet takes a while, so the next round must not start behind it.
    val onShare = {
        isAutoAdvance = false
        share.request()
    }
    // One dialog at a time: the age check never ends up below this card, also after the Activity is recreated.
    if (share.isPending) return
    val countdown = if (isAutoAdvance) ResultCountdown(secondsLeft) { isAutoAdvance = false } else null
    if (look.isCompact) {
        CompactRoundResult(
            state = state,
            result = result,
            countdown = countdown,
            actions = actions,
            onShare = onShare.takeIf { share.isOffered },
        )
    } else {
        RoundResultDialog(
            state = state,
            countdown = countdown,
            actions = actions,
            onShare = onShare.takeIf { share.isOffered },
            drawing = drawing,
        )
    }
}

@Composable
private fun RoundResultDialog(
    state: GameState,
    countdown: ResultCountdown?,
    actions: RoundResultActions,
    onShare: (() -> Unit)?,
    drawing: () -> DrawingSnapshot,
) {
    val result = state.roundResults.last()
    var isShown by remember(result) { mutableStateOf(false) }
    LaunchedEffect(result) { isShown = true }
    val scale by animateFloatAsState(if (isShown) 1f else .85f, spring(), label = "success")
    CountOpenDialog()
    FullScreenDialog(onDismissRequest = actions.onExit) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            border = inkBorder(),
            modifier =
                Modifier.widthIn(max = 460.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            BoxWithConstraints {
                // Short windows, such as tablets in landscape, get a smaller example so the card does not scroll.
                val pictureSize = if (maxHeight < 640.dp) 88.dp else 132.dp
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    RautenBand()
                    Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RoundOutcomeParts(state = state, result = result, pictureSize = pictureSize, drawing = drawing)
                        countdown?.let { AutoAdvanceCountdown(it.secondsLeft, it.onCancel) }
                        RoundResultNavigation(
                            state = state,
                            actions = actions,
                            onShare = onShare,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundOutcomeParts(state: GameState, result: RoundResult, pictureSize: Dp, drawing: () -> DrawingSnapshot) {
    RoundResultTitle(state, result)
    // Whoever lost the round gets to see one way to draw the object, and what they drew.
    if (result.outcome != RoundOutcome.RECOGNIZED) RoundPictures(result.target, pictureSize, drawing)
    RobotRemark(roundRemark(state))
    RoundResultScore(state, result)
}

@Composable
private fun RoundResultTitle(state: GameState, result: RoundResult) {
    val isRecognized = result.outcome == RoundOutcome.RECOGNIZED
    Text(
        stringResource(
            if (state.isAllYouCanDraw && state.areAllTurnsFinished) {
                R.string.summary_caption
            } else {
                R.string.result_caption
            },
        ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
    if (state.isMultiplayer) {
        Text(state.players[result.playerIndex], style = MaterialTheme.typography.titleLarge)
    }
    if (isRecognized) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(56.dp).rotate(SUCCESS_TILT_DEGREES),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
    Text(
        outcomeText(result.outcome),
        style = MaterialTheme.typography.headlineLarge,
        modifier = Modifier.testTag("result_title"),
    )
    Text(
        humanizeLabel(result.target),
        style = MaterialTheme.typography.titleLarge.syllableBreaks(),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun RoundResultScore(state: GameState, result: RoundResult) {
    if (state.isAllYouCanDraw) {
        Text(
            text = stringResource(R.string.streak_score, state.totalScore),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag("streak_score"),
        )
        return
    }
    Text(
        text = stringResource(R.string.floating_points, result.points),
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.testTag("round_points_awarded"),
    )
    Text(stringResource(R.string.result_time_points, timeText(result.elapsedMilliseconds), result.points))
    if (state.isDemo && result.outcome == RoundOutcome.RECOGNIZED) {
        Text(stringResource(R.string.demo_result_note), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AutoAdvanceCountdown(secondsLeft: Int, onCancel: () -> Unit) {
    Text(
        stringResource(R.string.auto_advance_countdown, secondsLeft),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.testTag("auto_advance_countdown"),
    )
    TextButton(onClick = onCancel, modifier = Modifier.testTag("cancel_auto_advance")) {
        Text(stringResource(R.string.cancel_auto_advance))
    }
}

@Composable
internal fun RoundResultNavigation(
    state: GameState,
    actions: RoundResultActions,
    onShare: (() -> Unit)?,
    onCancelAuto: (() -> Unit)? = null,
) {
    RoundResultActionsRow(actions = actions, onShare = onShare, onCancelAuto = onCancelAuto)
    NextRoundButton(state = state, onNext = actions.onNext, modifier = Modifier.fillMaxWidth())
}

/** The main way on from a result: the next round, the next player or the summary. */
@Composable
internal fun NextRoundButton(
    state: GameState,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 52.dp,
) {
    Button(
        onClick = onNext,
        modifier =
            modifier
                .heightIn(min = minHeight)
                .comicShadow(ButtonDefaults.shape, LocalDoodlePalette.current.shadow)
                .testTag("next_round_button"),
        border = inkBorder(),
        // Slimmer sides than Material's 24 dp let "Next Player" share a row with History and Share on small phones.
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            stringResource(
                when {
                    state.areAllTurnsFinished -> R.string.view_summary
                    state.isMultiplayer -> R.string.next_player
                    else -> R.string.next_round
                },
            ),
        )
    }
}

@Composable
private fun RoundResultActionsRow(actions: RoundResultActions, onShare: (() -> Unit)?, onCancelAuto: (() -> Unit)?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        TextButton(onClick = actions.onHistory, modifier = Modifier.testTag("result_history")) {
            Text(stringResource(R.string.guess_history))
        }
        if (onShare != null) {
            RoundShareAction(onShare = onShare, isCompact = false)
        }
        if (onCancelAuto != null) {
            TextButton(onClick = onCancelAuto, modifier = Modifier.testTag("cancel_auto_advance")) {
                Text(stringResource(R.string.cancel_auto_advance))
            }
        }
    }
}

@Composable
internal fun RoundShareAction(onShare: () -> Unit, isCompact: Boolean) {
    TextButton(onClick = onShare, modifier = Modifier.testTag("share_drawing")) {
        Icon(
            Icons.Rounded.Share,
            contentDescription = if (isCompact) stringResource(R.string.share_drawing) else null,
            modifier = Modifier.size(18.dp),
        )
        if (!isCompact) Text(stringResource(R.string.share_drawing), Modifier.padding(start = 6.dp))
    }
}
