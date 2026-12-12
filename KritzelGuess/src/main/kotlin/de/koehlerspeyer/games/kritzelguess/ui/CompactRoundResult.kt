/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CompactResultHeader(state, result)
        countdown?.let { counting ->
            Text(
                stringResource(R.string.auto_advance_countdown, counting.secondsLeft),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("auto_advance_countdown"),
            )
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
            )
        }
    }
}

@Composable
private fun CompactResultHeader(state: GameState, result: RoundResult) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = outcomeText(result.outcome),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).testTag("result_title").semantics { liveRegion = LiveRegionMode.Polite },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(
                if (state.isAllYouCanDraw) R.string.streak_score else R.string.floating_points,
                if (state.isAllYouCanDraw) state.totalScore else result.points,
            ),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag(if (state.isAllYouCanDraw) "streak_score" else "round_points_awarded"),
        )
    }
}

private val NextMinWidth = 120.dp
