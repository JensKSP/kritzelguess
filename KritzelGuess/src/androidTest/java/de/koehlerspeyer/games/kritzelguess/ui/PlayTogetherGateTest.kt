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
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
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
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Locale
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
    private var opened = 0
    private lateinit var gate: FeatureGate
    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun adultAcceptsRulesOnce() {
        show(GatedFeature.PLAY_TOGETHER)
        request()
        enterBirthDate(LocalDate.of(2000, 1, 1))
        compose.onNodeWithTag("play_together_rules").assertIsDisplayed()
        compose.onNodeWithTag("play_together_rules_accept").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        request()
        compose.onNodeWithTag("age_check").assertDoesNotExist()
        compose.onNodeWithTag("play_together_rules").assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, opened) }
    }

    @Test
    fun youngerPlayerStaysLocked() {
        show(GatedFeature.PLAY_TOGETHER)
        request()
        enterBirthDate(LocalDate.now().minusYears(10).withDayOfYear(1))
        compose.onNodeWithTag("feature_unavailable").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, opened)
            assertFalse(gate.isOffered)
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
            KritzelGuessTheme {
                RoundResultContent(
                    state = SHAREABLE_ROUND,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                    drawing = { INKED_DRAWING },
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("share_drawing").performScrollTo().performClick()
        compose.waitForIdle()
        // The restore needs frames to tear the content down and rebuild it.
        compose.mainClock.autoAdvance = true
        restoration.emulateSavedInstanceStateRestore()
        // The pending age check comes back and the cancelled countdown does not restart behind it.
        compose.mainClock.advanceTimeBy(5000)
        compose.waitForIdle()
        compose.onNodeWithTag("age_check").assertExists()
        compose.runOnIdle { assertEquals(0, advances) }
    }

    @Test
    fun sharingSkipsRules() {
        show(GatedFeature.SHARING)
        request()
        enterBirthDate(LocalDate.of(1990, 1, 1))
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

    private fun show(feature: GatedFeature) {
        compose.setContent { KritzelGuessTheme { gate = rememberFeatureGate(feature) { opened++ } } }
    }

    private fun request() {
        compose.runOnIdle { gate.request() }
    }

    // Types the date the way the picker's input field expects it in the device locale.
    private fun enterBirthDate(date: LocalDate) {
        compose.onNodeWithTag("age_check").assertIsDisplayed()
        val pattern =
            (DateFormat.getDateInstance(DateFormat.SHORT, Locale.getDefault()) as SimpleDateFormat).toPattern()
        val day = "%02d".format(Locale.ROOT, date.dayOfMonth)
        val month = "%02d".format(Locale.ROOT, date.monthValue)
        val fields =
            pattern
                .filter { it in "dMy" }
                .toList()
                .distinct()
                .joinToString("") { field ->
                    when (field) {
                        'd' -> day
                        'M' -> month
                        else -> "%04d".format(Locale.ROOT, date.year)
                    }
                }
        compose.onNode(hasSetTextAction()).performTextInput(fields)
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
