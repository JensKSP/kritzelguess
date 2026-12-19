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
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.isNight
import de.koehlerspeyer.games.kritzelguess.ui.LocalPromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.PromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.doodleName

private enum class SpokenKind {
    /** The robot's line for a stop. Coming back from the paper does not repeat it. */
    Request,

    /** The word to draw, read twice like a new prompt in the game and once per visit to the paper. */
    Word,

    /** The robot's help or the sunset, once per visit to the paper. The loudspeaker beside the help repeats it. */
    Help,

    /** Anything else the robot says, each time it comes up. */
    Remark,
}

private const val REQUEST_KEY = "request:"

private data class SpokenLine(val key: String, val text: String, val kind: SpokenKind)

/**
 * Reads what a child has to know on each screen, as far as reading aloud is turned on. A new line or screen ends the
 * one before, and a screen that Android recreates stays silent.
 */
@Composable
internal fun CampaignVoice(state: CampaignUiState) {
    val voice = LocalPromptVoice.current
    val line =
        when {
            state.isLoaded -> spokenLine(state)
            state.isUnreadable ->
                SpokenLine(
                    key = "unreadable",
                    text = stringResource(R.string.campaign_load_failed),
                    kind = SpokenKind.Remark,
                )
            else -> null
        }
    var latest by rememberSaveable { mutableStateOf<String?>(null) }
    var heard by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // Until the journey is read, the state shows a map that nobody opened. What was heard before still counts.
    val isWaiting = !state.isLoaded && !state.isUnreadable
    LaunchedEffect(voice, state.isLoaded, state.screen) {
        if (state.isLoaded) heard = stillHeard(heard, state.screen)
    }
    LaunchedEffect(voice, isWaiting, line?.key) {
        if (!isWaiting && line?.key != latest) {
            latest = line?.key
            voice.stop()
            if (line != null && line.key !in heard) voice.read(line)
            if (line != null && line.kind != SpokenKind.Remark) heard += line.key
        }
    }
    DisposableEffect(voice) { onDispose { voice.stop() } }
}

private fun PromptVoice.read(line: SpokenLine) =
    if (line.kind == SpokenKind.Word) announce(line.text) else repeat(line.text)

// The map forgets everything. Leaving the paper forgets its word and the help, but not the request of the stop.
private fun stillHeard(keys: List<String>, screen: CampaignScreen): List<String> =
    when (screen) {
        is CampaignScreen.Map -> emptyList()
        is CampaignScreen.Drawing -> keys
        is CampaignScreen.Passport,
        is CampaignScreen.Scene,
        is CampaignScreen.Preview -> keys.filter { it.startsWith(REQUEST_KEY) }
    }

@Composable
private fun spokenLine(state: CampaignUiState): SpokenLine? {
    val celebration = state.celebration
    if (celebration != null) {
        return SpokenLine(
            key = "stamp:${celebration.stop.id}:${celebration.stage?.name.orEmpty()}",
            text = celebrationTitle(celebration),
            kind = SpokenKind.Remark,
        )
    }
    return when (val screen = state.screen) {
        is CampaignScreen.Map -> firstStopLine(state)
        is CampaignScreen.Passport -> null
        is CampaignScreen.Scene -> requestLine(state, screen.stopId)
        is CampaignScreen.Drawing -> state.attempt?.let { attemptLine(it) }
        is CampaignScreen.Preview ->
            SpokenLine(
                key = "preview:${screen.placeId}",
                text = stringResource(R.string.campaign_preview_question),
                kind = SpokenKind.Remark,
            )
    }
}

// Only the first visit needs a word about where to go. Later the Continue button shows the way.
@Composable
private fun firstStopLine(state: CampaignUiState): SpokenLine? {
    if (state.progress.lastStopId != null) return null
    return SpokenLine(
        key = "first",
        text = stringResource(R.string.campaign_first_stop),
        kind = SpokenKind.Request,
    )
}

@Composable
private fun requestLine(state: CampaignUiState, stopId: String): SpokenLine? {
    // Without the robot nobody can draw, so it explains that instead of asking for something.
    if (state.engine == CampaignEngine.Unavailable) {
        return SpokenLine(
            key = "${REQUEST_KEY}engine",
            text = stringResource(R.string.campaign_engine_unavailable),
            kind = SpokenKind.Request,
        )
    }
    return CampaignRoute.stop(stopId)?.let { stop ->
        val stage = state.progress.currentStage(stop)
        val isNight = state.progress.isNight(stop)
        SpokenLine(
            key = if (isNight) "$REQUEST_KEY$stopId:night" else "$REQUEST_KEY$stopId:${stage?.name.orEmpty()}",
            text = stopRequest(stage, isNight),
            kind = SpokenKind.Request,
        )
    }
}

@Composable
private fun attemptLine(attempt: CampaignAttempt): SpokenLine {
    // Not the number of the round, which starts over in a new process. Each visit forgets the lines of the last one.
    val key = attempt.place.id
    val word = doodleName(attempt.place.promptId)
    return when {
        attempt.isSuccessShown ->
            SpokenLine(
                key = "guessed:$key",
                text = stringResource(R.string.campaign_guessed, word),
                kind = SpokenKind.Remark,
            )
        // The example shows what the word means.
        attempt.isExampleShown -> SpokenLine(key = "example:$key", text = word, kind = SpokenKind.Remark)
        attempt.isHelpShown ->
            SpokenLine(key = "help:$key:${attempt.isStuck}", text = helpTexts(attempt).speech(), kind = SpokenKind.Help)
        attempt.hasSunJustSet && !attempt.isGuessed ->
            SpokenLine(key = "sunset:$key", text = stringResource(R.string.campaign_sunset), kind = SpokenKind.Help)
        else -> SpokenLine(key = "word:$key", text = word, kind = SpokenKind.Word)
    }
}

/** What the robot says when it helps, in words that fit how far the drawing has come. */
internal data class HelpTexts(val isStuck: Boolean, val isGuessed: Boolean) {
    /** The robot never claims to know a drawing that it has not guessed. */
    val lastChoice = if (isGuessed) R.string.campaign_farm_see else R.string.campaign_help_use
}

private fun helpTexts(attempt: CampaignAttempt) =
    HelpTexts(isStuck = attempt.isStuck && !attempt.isGuessed, isGuessed = attempt.isGuessed)

@Composable
internal fun HelpTexts.line(): String =
    stringResource(if (isStuck) R.string.campaign_help_stuck else R.string.campaign_help_question)

/** The robot's line with its three choices, so a child who cannot read knows what the pictures mean. */
@Composable
internal fun HelpTexts.speech(): String {
    val choices =
        listOf(R.string.campaign_help_keep, R.string.campaign_help_example, lastChoice).map { stringResource(it) }
    return "${line()} ${choices.joinToString(separator = ". ", postfix = ".")}"
}

@Composable
internal fun celebrationTitle(celebration: CampaignCelebration): String =
    stringResource(
        when (celebration.stage) {
            CampaignStage.Discover -> R.string.campaign_stamp_earned
            CampaignStage.Explore -> R.string.campaign_stamp_grown
            CampaignStage.Master -> R.string.campaign_stop_finished
            null -> R.string.campaign_way_open
        },
    )
