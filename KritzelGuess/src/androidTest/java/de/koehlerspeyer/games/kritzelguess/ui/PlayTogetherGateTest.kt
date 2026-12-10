/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.PlayTogetherAccessRule
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.AgeCheckDecision
import de.koehlerspeyer.games.kritzelguess.data.AgeChecker
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayTogetherGateTest {
    private val compose = createComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(PlayTogetherAccessRule(isAllowed = null)).around(compose)
    private val gateRestoration = StateRestorationTester(compose)
    private var opened = 0
    private lateinit var gate: FeatureGate
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val manualAgeChecker = AgeChecker { _, _ -> AgeCheckDecision.MANUAL_AGE }

    @Test
    fun adultAcceptsRulesOnce() {
        show(GatedFeature.PLAY_TOGETHER)
        request()
        enterAge(30)
        compose.onNodeWithTag("play_together_rules").assertIsDisplayed()
        captureAgeScreen("rules")
        compose.onNodeWithTag("play_together_rules_accept").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        gateRestoration.emulateSavedInstanceStateRestore()
        request()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.onNodeWithTag("play_together_rules").assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, opened) }
    }

    @Test
    fun youngerPlayerStaysLocked() {
        show(GatedFeature.PLAY_TOGETHER)
        request()
        enterAge(10)
        compose.onNodeWithTag("feature_unavailable").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, opened)
            assertTrue(gate.isOffered)
        }
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        request()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.onNodeWithTag("feature_unavailable").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, opened) }
    }

    @Test
    fun shareSurvivesRecreation() {
        var advances = 0
        val restoration = StateRestorationTester(compose)
        compose.mainClock.autoAdvance = false
        restoration.setContent {
            CompositionLocalProvider(LocalAgeChecker provides manualAgeChecker) {
                KritzelGuessTheme {
                    RoundResultContent(
                        state = SHAREABLE_ROUND,
                        autoAdvanceSeconds = 3,
                        actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                        drawing = { INKED_DRAWING },
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("share_drawing").performScrollTo().performClick()
        compose.waitForIdle()
        // The restore needs frames to tear the content down and rebuild it.
        compose.mainClock.autoAdvance = true
        restoration.emulateSavedInstanceStateRestore()
        // Restoring requires a fresh check; the cancelled countdown does not restart behind it.
        compose.mainClock.advanceTimeBy(5000)
        compose.waitForIdle()
        compose.onNodeWithTag("age_status_retry").assertExists()
        compose.runOnIdle { assertEquals(0, advances) }
    }

    @Test
    fun sharingSkipsRules() {
        show(GatedFeature.SHARING)
        request()
        enterAge(35)
        compose.onNodeWithTag("play_together_rules").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertTrue(gate.isOffered)
        }
    }

    @Test
    fun hideAnotherPlayer() {
        compose.setContent {
            KritzelGuessTheme {
                CompositionLocalProvider(LocalHiddenReplays provides rememberHiddenReplays(selfId = "me")) {
                    Column {
                        if (LocalHiddenReplays.current?.isHidden("bo") == true) {
                            HiddenReplayPlaceholder(playerId = "bo", name = "Bo", aspectRatio = 1f)
                        } else {
                            Text("drawing", Modifier.testTag("replay_bo"))
                        }
                        HideReplayButton(playerId = "bo", name = "Bo", onHidden = {})
                        HideReplayButton(playerId = "me", name = "Me", onHidden = {})
                    }
                }
            }
        }
        // A player can hide others but never their own drawings.
        compose.onAllNodesWithTag("multiplayer_replay_hide").assertCountEquals(1)
        compose.onNodeWithTag("multiplayer_replay_hide").performClick()
        compose.onNodeWithTag("multiplayer_replay_hidden_bo").assertIsDisplayed()
        compose.onNodeWithTag("replay_bo").assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.multiplayer_replay_show, "Bo")).performClick()
        compose.onNodeWithTag("replay_bo").assertIsDisplayed()
    }

    @Test
    fun googleApprovalSkipsAgeEntry() {
        show(GatedFeature.PLAY_TOGETHER, AgeChecker { _, _ -> AgeCheckDecision.ALLOWED })
        request()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.onNodeWithTag("play_together_rules").assertIsDisplayed()
        compose.onNodeWithTag("play_together_rules_accept").performClick()
        gateRestoration.emulateSavedInstanceStateRestore()
        request()
        compose.onNodeWithTag("play_together_rules").assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, opened) }
    }

    @Test
    fun parentBlockPreventsManualRetry() {
        var decision = AgeCheckDecision.PARENT_APPROVAL
        val requests = mutableListOf<Boolean>()
        val repository = PlayTogetherAccessRepository(context)
        repository.saveAgeCheck(isAllowed = true)
        show(
            GatedFeature.PLAY_TOGETHER,
            AgeChecker { _, sharing ->
                requests.add(sharing)
                decision
            },
        )
        request()
        compose.onNodeWithTag("age_status_parent_approval").assertIsDisplayed()
        decision = AgeCheckDecision.MANUAL_AGE
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.onNodeWithTag("age_status_verify_play").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, opened)
            assertEquals(listOf(false, true), requests)
        }
        decision = AgeCheckDecision.ALLOWED
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.onNodeWithTag("play_together_rules").assertIsDisplayed()
        compose.runOnIdle { assertFalse(repository.isGoogleBlocked()) }
    }

    @Test
    fun interruptedCheckNeedsNewTap() {
        var calls = 0
        show(
            GatedFeature.SHARING,
            AgeChecker { _, _ ->
                calls++
                awaitCancellation()
            },
        )
        request()
        compose.onNodeWithTag("age_status_checking").assertIsDisplayed()
        gateRestoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("age_status_retry").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, calls) }
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.onNodeWithTag("age_status_checking").assertIsDisplayed()
        compose.runOnIdle { assertEquals(2, calls) }
    }

    @Test
    fun enteredAgeIsNotSaved() {
        show(GatedFeature.SHARING)
        request()
        compose.onNodeWithTag("age_check_age").performTextInput("17")
        compose.onNodeWithTag("age_check_confirm").assertIsEnabled()
        gateRestoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("age_status_retry").assertIsDisplayed()
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.onNodeWithTag("age_check").assertIsDisplayed()
        compose.onNodeWithTag("age_check_confirm").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(0, opened) }
    }

    @Test
    fun googleCanUpdateCachedDenial() {
        val repository = PlayTogetherAccessRepository(context)
        repository.saveAgeCheck(isAllowed = false)
        show(GatedFeature.SHARING, AgeChecker { _, _ -> AgeCheckDecision.ALLOWED })
        request()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun manualAnswerChecksNewBlock() {
        show(GatedFeature.SHARING)
        request()
        compose.onNodeWithTag("age_check_age").performTextInput("30")
        PlayTogetherAccessRepository(context).saveGoogleBlock(isBlocked = true)
        compose.onNodeWithTag("age_check_confirm").performClick()
        compose.onNodeWithTag("age_status_verify_play").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, opened) }
    }

    private fun show(feature: GatedFeature, checker: AgeChecker = manualAgeChecker) {
        gateRestoration.setContent {
            CompositionLocalProvider(LocalAgeChecker provides checker) {
                KritzelGuessTheme { gate = rememberFeatureGate(feature) { opened++ } }
            }
        }
    }

    private fun request() {
        compose.runOnIdle { gate.request() }
    }

    private fun captureAgeScreen(name: String) {
        if (InstrumentationRegistry.getArguments().getString("captureAgeScreens") != "1") return
        compose.waitForIdle()
        SystemClock.sleep(350)
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val directory = File(context.filesDir, "age-screenshots").also { check(it.exists() || it.mkdirs()) }
            File(directory, "$name.png").outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun enterAge(age: Int) {
        compose.onNodeWithTag("age_check").assertIsDisplayed()
        captureAgeScreen("age-input")
        compose.onNodeWithTag("age_check_age").performTextInput(age.toString())
        compose.onNodeWithTag("age_check_confirm").assertIsEnabled().performClick()
    }
}

// A real (not demo) recognized round with auto-advance, so its Share button and countdown are both active.
private val SHAREABLE_ROUND =
    GameState(
        phase = GamePhase.Recognized,
        currentRound = 1,
        totalRounds = 3,
        isDemo = false,
        roundResults =
            listOf(
                RoundResult(
                    target = "cat",
                    elapsedMilliseconds = 4200,
                    points = 950,
                    outcome = RoundOutcome.RECOGNIZED,
                ),
            ),
    )
