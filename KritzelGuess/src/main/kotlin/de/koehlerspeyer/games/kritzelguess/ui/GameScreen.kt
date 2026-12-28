/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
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
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

@Composable
internal fun GameScreen(
    viewModel: GameViewModel,
    highScores: List<HighScoreEntry>,
    autoAdvanceSeconds: Int,
    onReplay: () -> Unit = { viewModel.playAgain() },
    navigation: GameNavigation,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val revision by viewModel.document.version.collectAsStateWithLifecycle()
    var isHistoryOpen by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    var isExampleShown by rememberSaveable(state.sessionId, state.roundId) { mutableStateOf(false) }
    val isShowPrompt = rememberPromptFlash(state)
    val isShowWrongGuess = rememberWrongGuessFlash(state)
    val resultActions =
        RoundResultActions(
            onNext = viewModel::nextRound,
            onExit = navigation.onExit,
            onHistory = { isHistoryOpen = true },
        )
    val names = rememberDoodleNames()
    if (state.phase == GamePhase.GameComplete) {
        GameSummaryContent(
            state = state,
            highScores = highScores,
            displayName = names::displayName,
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
        extras =
            recognizedExtras(
                state = state,
                autoAdvanceSeconds = autoAdvanceSeconds,
                actions = resultActions,
                drawing = viewModel.document::snapshot,
                example = RoundExample(state.target, isExampleShown) { isExampleShown = it },
            ),
    )
    if (state.isTerminal && state.phase != GamePhase.Recognized) {
        RoundResultContent(
            state = state,
            autoAdvanceSeconds = autoAdvanceSeconds,
            actions = resultActions,
            drawing = viewModel.document::snapshot,
        )
    }
    if (isHistoryOpen) RoundHistory(state) { isHistoryOpen = false }
}

@Composable
internal fun timeText(ms: Long): String = stringResource(R.string.time_value, ms / MILLIS_PER_SECOND.toDouble())

private fun recognizedExtras(
    state: GameState,
    autoAdvanceSeconds: Int,
    actions: RoundResultActions,
    drawing: () -> DrawingSnapshot,
    example: RoundExample,
): GamePlayExtras =
    GamePlayExtras(
        example = example.takeIf { state.phase == GamePhase.Recognized },
        result =
            if (state.phase == GamePhase.Recognized) {
                {
                    RoundResultContent(
                        state = state,
                        autoAdvanceSeconds = autoAdvanceSeconds,
                        actions = actions,
                        drawing = drawing,
                        look = RoundResultLook(isCompact = true, isExampleShown = example.isShown),
                    )
                }
            } else {
                null
            },
    )

@Composable
internal fun RoundHistory(state: GameState, onClose: () -> Unit) {
    val names = rememberDoodleNames()
    GuessHistoryDialog(
        history = state.guessHistory,
        isDemo = state.isDemo,
        onClose = onClose,
        displayName = names::displayName,
        state = state.takeUnless { it.isPractice },
    )
}
