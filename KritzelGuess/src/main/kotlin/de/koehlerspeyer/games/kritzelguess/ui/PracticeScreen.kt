/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel

/** Reuse the game's paper and guess bubble. The player already chose the prompt in the collection. */
@Composable
internal fun PracticeScreen(state: GameState, viewModel: GameViewModel) {
    val revision by viewModel.document.version.collectAsStateWithLifecycle()
    var isHistoryOpen by rememberSaveable(state.roundId) { mutableStateOf(false) }
    val result: (@Composable () -> Unit)? =
        if (state.isTerminal) {
            {
                PracticeResult(
                    state = state,
                    onHistory = { isHistoryOpen = true },
                    onRepeat = { viewModel.practice(state.target) },
                )
            }
        } else {
            null
        }
    GamePlayContent(
        presentation =
            GamePresentation(
                state = state,
                viewModel = viewModel,
                revision = revision,
                isShowPrompt = false,
                isShowWrongGuess = false,
            ),
        onExit = { viewModel.practice(null) },
        onHistory = { isHistoryOpen = true },
        extras = GamePlayExtras(isSkipAllowed = false, result = result),
    )
    if (isHistoryOpen) RoundHistory(state) { isHistoryOpen = false }
}

@Composable
private fun PracticeResult(state: GameState, onHistory: () -> Unit, onRepeat: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.phase == GamePhase.Recognized) {
            GuessPanel(state = state, isBlank = false, onHistory = onHistory)
        }
        Button(
            onClick = onRepeat,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("practice_again"),
            border = inkBorder(),
        ) {
            Text(stringResource(R.string.practice_again), style = MaterialTheme.typography.titleMedium)
        }
    }
}
