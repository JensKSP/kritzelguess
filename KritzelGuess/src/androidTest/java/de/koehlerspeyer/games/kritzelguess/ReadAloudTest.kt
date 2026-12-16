/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.Context
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ui.FakePromptSpeaker
import de.koehlerspeyer.games.kritzelguess.ui.VoiceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

private const val UI_TIMEOUT_MS = 10_000L
private const val CARD_FADE_IN_MS = 300L

/** The prompt is read aloud as each round starts, through the silent fake speaker that the test runner installs. */
@RunWith(AndroidJUnit4::class)
class ReadAloudTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    // Reading aloud is on as the app starts, and the player's own setting comes back afterwards.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(ReadAloudPreference()).around(compose)

    private val vm
        get() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    @Test
    fun roundStartReadsTwiceOnce() {
        startRound()
        val speaker = FakePromptSpeaker.latest
        compose.waitUntil(UI_TIMEOUT_MS) { speaker.readings.isNotEmpty() }
        compose.waitForIdle()
        assertEquals(listOf(word() to 2), speaker.readings.toList())
        assertEquals(compose.activity.getString(R.string.speech_language), speaker.language)
        // A recreated screen keeps the round's card and voice from coming back.
        compose.activityRule.scenario.recreate()
        compose.waitUntil(UI_TIMEOUT_MS) { FakePromptSpeaker.latest !== speaker }
        compose.waitForIdle()
        assertTrue(speaker.isClosed)
        assertEquals(emptyList<Pair<String, Int>>(), FakePromptSpeaker.latest.readings.toList())
        compose.onNodeWithTag("speak_prompt").assertExists()
    }

    @Test
    fun theSpeakerReadsTheWordAgain() {
        startRound()
        val speaker = FakePromptSpeaker.latest
        compose.waitUntil(UI_TIMEOUT_MS) { speaker.readings.isNotEmpty() }
        compose.onNodeWithTag("speak_prompt").performClick()
        compose.waitForIdle()
        assertEquals(listOf(word() to 2, word() to 1), speaker.readings.toList())
        // Skipping ends the drawing, and with it any word still being read.
        val stops = speaker.stops
        compose.onNodeWithText(compose.activity.getString(R.string.skip)).performClick()
        compose.waitForIdle()
        assertTrue(speaker.stops > stops)
    }

    @Test
    fun turnedOffStaysSilent() {
        compose.waitUntil(UI_TIMEOUT_MS) { !vm.state.value.isLoading }
        val speaker = FakePromptSpeaker.latest
        compose.onNodeWithTag("options_button").performClick()
        compose.onNodeWithTag("read_aloud_toggle").performScrollTo().assertIsOn().performClick()
        compose.onNodeWithTag("read_aloud_toggle").assertIsOff()
        closeOptions()
        compose.waitForIdle()
        assertTrue(speaker.isClosed)
        val speakers = FakePromptSpeaker.created.size
        openRound()
        // The card leaves by the test clock; holding the clock keeps it up however slowly the device answers.
        compose.mainClock.autoAdvance = false
        pressStart()
        compose.mainClock.advanceTimeBy(CARD_FADE_IN_MS)
        compose.waitForIdle()
        compose.onNodeWithTag("prompt_flash").assertExists()
        compose.onNodeWithTag("speak_prompt").assertDoesNotExist()
        assertEquals(speakers, FakePromptSpeaker.created.size)
        assertEquals(emptyList<Pair<String, Int>>(), speaker.readings.toList())
    }

    @Test
    fun noVoiceHidesTheSpeaker() {
        startRound()
        val speaker = FakePromptSpeaker.latest
        compose.onNodeWithTag("speak_prompt").assertExists()
        compose.runOnIdle { speaker.status = VoiceStatus.MISSING }
        compose.onNodeWithTag("speak_prompt").assertDoesNotExist()
    }

    private fun startRound() {
        openRound()
        pressStart()
    }

    private fun openRound() {
        compose.waitUntil(UI_TIMEOUT_MS) { !vm.state.value.isLoading }
        compose.onNodeWithText(compose.activity.getString(R.string.play)).performScrollTo().performClick()
        compose.onNodeWithTag("player_count_1").performClick()
        compose.onNodeWithTag("confirm_players").performClick()
        compose.waitUntil(UI_TIMEOUT_MS) { vm.state.value.isRoundStartEnabled }
        // Before Start the word is hidden, and so is its speaker.
        compose.onNodeWithTag("speak_prompt").assertDoesNotExist()
    }

    private fun pressStart() {
        compose.onNodeWithTag("start_round").performClick()
        compose.waitUntil(UI_TIMEOUT_MS) { vm.state.value.isDrawingEnabled }
    }

    private fun closeOptions() {
        // Phones show the options as a dialog, wide screens as a panel that the same button closes.
        val isDialog = compose.onAllNodesWithTag("close_options").fetchSemanticsNodes().isNotEmpty()
        compose.onNodeWithTag(if (isDialog) "close_options" else "options_button").performClick()
    }

    private fun word(): String = DoodleNames(compose.activity).displayName(vm.state.value.target)
}

/** Turns reading aloud on before the app starts and restores the stored setting, or its absence, afterwards. */
private class ReadAloudPreference : ExternalResource() {
    private val preferences =
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("audio", Context.MODE_PRIVATE)
    private var isOnBefore: Boolean? = null

    override fun before() {
        isOnBefore = if (preferences.contains(KEY)) preferences.getBoolean(KEY, true) else null
        preferences.edit(commit = true) { putBoolean(KEY, true) }
    }

    override fun after() {
        preferences.edit(commit = true) {
            val isOn = isOnBefore
            if (isOn == null) remove(KEY) else putBoolean(KEY, isOn)
        }
    }

    private companion object {
        const val KEY = "read_aloud"
    }
}
