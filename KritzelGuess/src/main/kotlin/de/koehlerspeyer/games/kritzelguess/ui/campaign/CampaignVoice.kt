/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.LocalPromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.doodleName

/**
 * Reads the word to draw like a new prompt in the game, once per visit to the paper and for each one that the player
 * tries there, as far as reading aloud is turned on. The voice says nothing else on the journey: what to do shows in
 * pictures. A paper that Android recreates stays silent.
 */
@Composable
internal fun CampaignVoice(state: CampaignUiState) {
    val voice = LocalPromptVoice.current
    val place = if (state.screen is CampaignScreen.Drawing) state.attempt?.place else null
    val word = place?.let { doodleName(it.promptId) }
    val prompt = place?.run { "$id/$promptId" }
    var announced by rememberSaveable { mutableStateOf<String?>(null) }
    // Until the journey is read, the state shows a map that nobody opened. The word from before still counts.
    val isWaiting = !state.isLoaded && !state.isUnreadable
    LaunchedEffect(voice, isWaiting, prompt) {
        if (!isWaiting && prompt != announced) {
            announced = prompt
            voice.stop()
            if (word != null) voice.announce(word)
        }
    }
    DisposableEffect(voice) { onDispose { voice.stop() } }
}
