/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.PlayTogetherAccessRule
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.AgeCheckDecision
import de.koehlerspeyer.games.kritzelguess.data.AgeChecker
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class PlayTogetherGateTest {
    private val compose = createComposeRule()
    @get:Rule
    val rules: RuleChain =
        RuleChain.outerRule(
                PlayTogetherAccessRule(isAllowed = true, areRulesAccepted = false),
            )
            .around(compose)
    private val restoration = StateRestorationTester(compose)
    private var opened = 0
    private lateinit var gate: FeatureGate
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val optionalChecker = AgeChecker { _, _ -> AgeCheckDecision.NO_SIGNAL }

    @Test
    fun familyAcceptsRulesOnce() {
        show(GatedFeature.PLAY_TOGETHER)
        request()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.onNodeWithTag("play_together_rules_accept").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        restoration.emulateSavedInstanceStateRestore()
        request()
        compose.onNodeWithTag("play_together_rules").assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, opened) }
    }

    @Test
    fun parentPermissionComesFirst() {
        clearParents()
        var calls = 0
        show(
            GatedFeature.PLAY_TOGETHER,
            AgeChecker { _, _ ->
                calls++
                AgeCheckDecision.ALLOWED
            },
        )
        request()
        compose.onNodeWithTag("parent_permission_required").assertIsDisplayed()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(0, calls)
            assertEquals(0, opened)
        }
    }

    @Test
    fun legacyAgeDoesNotGrantConsent() {
        clearParents()
        context
            .getSharedPreferences(PlayTogetherAccessRepository.PREFERENCES, 0)
            .edit()
            .putString("age_check", "allowed")
            .commit()
        show(GatedFeature.SHARING)
        request()
        compose.onNodeWithTag("parent_permission_required").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, opened)
            assertFalse(context.getSharedPreferences(PlayTogetherAccessRepository.PREFERENCES, 0).contains("age_check"))
        }
    }

    @Test
    fun shareSurvivesRecreation() {
        clearParents()
        var advances = 0
        compose.mainClock.autoAdvance = false
        restoration.setContent {
            CompositionLocalProvider(LocalAgeChecker provides optionalChecker) {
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
        compose.onNodeWithTag("share_drawing").performScrollTo().performClick()
        compose.mainClock.autoAdvance = true
        restoration.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeBy(5000)
        compose.onNodeWithTag("parent_permission_required").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, advances) }
    }

    @Test
    fun sharingSkipsRules() {
        show(GatedFeature.SHARING)
        request()
        compose.onNodeWithTag("play_together_rules").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, opened) }
    }

    @Test
    fun googleChildCanPlayWithParent() {
        show(GatedFeature.PLAY_TOGETHER, AgeChecker { _, _ -> AgeCheckDecision.ALLOWED })
        request()
        compose.onNodeWithTag("play_together_rules").assertIsDisplayed()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
    }

    @Test
    fun localPinCannotOverrideGoogle() {
        var decision = AgeCheckDecision.PARENT_APPROVAL
        show(GatedFeature.SHARING, AgeChecker { _, _ -> decision })
        request()
        compose.onNodeWithTag("age_status_parent_approval").assertIsDisplayed()
        decision = AgeCheckDecision.NO_SIGNAL
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.onNodeWithTag("age_status_verify_play").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, opened) }
        decision = AgeCheckDecision.ALLOWED
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertFalse(PlayTogetherAccessRepository(context).isGoogleBlocked())
        }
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
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("age_status_retry").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, calls) }
        compose.onNodeWithTag("age_check_retry").performClick()
        compose.runOnIdle { assertEquals(2, calls) }
    }

    @Test
    fun revocationBlocksOpenRules() {
        show(GatedFeature.PLAY_TOGETHER)
        request()
        compose.onNodeWithTag("play_together_rules").assertIsDisplayed()
        runBlocking {
            ParentControlsRepository(context).save(pin = "732946", isNearbyEnabled = false, isSharingEnabled = true)
        }
        compose.onNodeWithTag("play_together_rules_accept").performClick()
        compose.onNodeWithTag("parent_permission_required").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, opened) }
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

    private fun show(feature: GatedFeature, checker: AgeChecker = optionalChecker) {
        restoration.setContent {
            CompositionLocalProvider(LocalAgeChecker provides checker) {
                KritzelGuessTheme { gate = rememberFeatureGate(feature) { opened++ } }
            }
        }
    }

    private fun request() {
        compose.runOnIdle { gate.request() }
    }

    private fun clearParents() {
        context.getSharedPreferences(ParentControlsRepository.PREFERENCES, 0).edit().clear().commit()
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
