/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundResult

/** The drawing is the reward: celebrate in the tools' existing footprint instead of covering it. */
@Composable
internal fun CompactRoundResult(
    state: GameState,
    result: RoundResult,
    countdown: ResultCountdown?,
    actions: RoundResultActions,
    onShare: (() -> Unit)?,
) {
    Column(
        Modifier.fillMaxWidth().testTag("recognized_result"),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        // The robot stays where it guessed from, and now has its say.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val isOutcomeShown = countdown == null && !state.isAllYouCanDraw
            GuesserAvatar(size = 44.dp, modifier = if (isOutcomeShown) Modifier else Modifier.announce(result))
            Column(Modifier.weight(1f)) {
                CompactResultHeader(state, result, countdown?.secondsLeft)
                CompactRemark(roundRemark(state))
            }
        }
        // One row keeps the way on inside the slim tools' footprint. While auto-advance counts down, its Cancel takes
        // History's place. When large text leaves Next too little width, it moves to a full-width row of its own.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (countdown != null) {
                TextButton(
                    onClick = countdown.onCancel,
                    modifier = Modifier.align(Alignment.CenterVertically).testTag("cancel_auto_advance"),
                ) {
                    Text(stringResource(R.string.cancel_auto_advance))
                }
            } else {
                TextButton(
                    onClick = actions.onHistory,
                    modifier = Modifier.align(Alignment.CenterVertically).testTag("result_history"),
                ) {
                    Text(stringResource(R.string.history_short))
                }
            }
            if (onShare != null) {
                Box(Modifier.align(Alignment.CenterVertically)) {
                    RoundShareAction(onShare = onShare, isCompact = true)
                }
            }
            NextRoundButton(
                state = state,
                onNext = actions.onNext,
                modifier = Modifier.weight(1f).widthIn(min = NextMinWidth),
                minHeight = 48.dp,
            )
        }
    }
}

// The countdown or the streak takes the place of the outcome, so screen readers hear the outcome from the robot.
@Composable
private fun Modifier.announce(result: RoundResult): Modifier {
    val outcome = outcomeText(result.outcome)
    return testTag("result_title").semantics {
        contentDescription = outcome
        liveRegion = LiveRegionMode.Polite
    }
}

// Keep the countdown on one line at the default size. With larger text, wrap so the seconds remain visible.
@Composable
private fun CompactResultHeader(state: GameState, result: RoundResult, secondsLeft: Int?) {
    val style = MaterialTheme.typography.titleSmall
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (secondsLeft != null) {
            Text(
                text = stringResource(R.string.auto_advance_countdown, secondsLeft),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f).testTag("auto_advance_countdown"),
                maxLines = if (LocalDensity.current.fontScale > 1f) Int.MAX_VALUE else 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp),
            )
        } else if (state.isAllYouCanDraw) {
            Text(
                text = stringResource(R.string.streak_score, state.totalScore),
                style = style,
                modifier = Modifier.weight(1f).testTag("streak_score"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                text = outcomeText(result.outcome),
                style = style,
                modifier = Modifier.weight(1f).testTag("result_title").semantics { liveRegion = LiveRegionMode.Polite },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!state.isAllYouCanDraw) {
            Text(
                text = stringResource(R.string.floating_points, result.points),
                style = style,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("round_points_awarded"),
            )
        }
    }
}

// Keep the default height within the drawing tools. At larger font sizes the panel scrolls, so allow wrapping.
// The tight mode gives both lines exactly their line height. By default the font's taller ascent and descent stay above
// the first and below the last line, and at some screen densities their rounding made the result outgrow the tools.
// The top alignment takes that space from above the text, so its descenders keep their distance to the buttons.
@Composable
private fun CompactRemark(text: String) {
    val style = MaterialTheme.typography.bodyMedium
    Text(
        text = text,
        modifier = Modifier.testTag("robot_remark"),
        style =
            style.copy(
                lineHeight = 16.sp,
                lineHeightStyle =
                    LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Top,
                        trim = LineHeightStyle.Trim.Both,
                        mode = LineHeightStyle.Mode.Tight,
                    ),
            ),
        maxLines = if (LocalDensity.current.fontScale > 1f) Int.MAX_VALUE else 2,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
    )
}

private val NextMinWidth = 120.dp
