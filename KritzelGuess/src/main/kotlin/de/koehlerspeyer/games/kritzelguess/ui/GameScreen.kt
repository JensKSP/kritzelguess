/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.HighScoreEntry
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
internal fun GameScreen(
    viewModel: GameViewModel,
    highScores: List<HighScoreEntry>,
    autoAdvanceSeconds: Int,
    onReplay: () -> Unit = { viewModel.playAgain() },
    navigation: GameNavigation,
) {
    val names = rememberDoodleNames()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val revision by viewModel.document.version.collectAsStateWithLifecycle()
    var isHistoryOpen by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    val isShowPrompt = rememberPromptFlash(state)
    val isShowWrongGuess = rememberWrongGuessFlash(state)
    if (state.phase == GamePhase.GameComplete) {
        GameSummaryContent(
            state = state,
            highScores = highScores,
            displayName = {
                names.displayName(it)
            },
            navigation =
                ResultsNavigation(
                    onReplay = onReplay,
                    onHome = viewModel::home,
                    onHighScores = navigation.onHighScores,
                ),
        )
        return
    }
    GamePlayContent(
        presentation =
            GamePresentation(
                state = state,
                viewModel = viewModel,
                revision = revision,
                isShowPrompt = isShowPrompt,
                isShowWrongGuess = isShowWrongGuess,
            ),
        onExit = navigation.onExit,
        onHistory = { isHistoryOpen = true },
    )
    if (state.isTerminal) {
        RoundResultContent(
            state = state,
            autoAdvanceSeconds = autoAdvanceSeconds,
            actions =
                RoundResultActions(
                    onNext = viewModel::nextRound,
                    onExit = navigation.onExit,
                    onHistory = { isHistoryOpen = true },
                ),
            drawing = viewModel.document::snapshot,
        )
    }
    if (isHistoryOpen) {
        GuessHistoryDialog(
            history = state.guessHistory,
            isDemo = state.isDemo,
            onClose = { isHistoryOpen = false },
            displayName = { label -> names.displayName(label) },
            state = state,
        )
    }
}

@Composable
internal fun timeText(ms: Long): String = stringResource(R.string.time_value, ms / MILLIS_PER_SECOND.toDouble())
