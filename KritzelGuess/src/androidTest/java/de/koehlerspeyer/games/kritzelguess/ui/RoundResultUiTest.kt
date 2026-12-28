/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.PlayTogetherAccessRule
import de.koehlerspeyer.games.kritzelguess.data.AgeCheckDecision
import de.koehlerspeyer.games.kritzelguess.data.AgeChecker
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingShareCard
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.ShareCardText
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class RoundResultUiTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(PlayTogetherAccessRule()).around(compose)

    private val recognized =
        GameState(
            phase = GamePhase.Recognized,
            isPaused = false,
            currentRound = 1,
            totalRounds = 3,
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

    @Test
    fun streakStillAnnouncesTheOutcome() {
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized.copy(format = GameFormat.ALL_YOU_CAN_DRAW),
                    autoAdvanceSeconds = 0,
                    actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                    look = RoundResultLook(isCompact = true),
                )
            }
        }
        compose.onNodeWithTag("streak_score").assertIsDisplayed()
        compose.onNodeWithTag("result_title").assertContentDescriptionEquals("Recognized!")
    }

    @Test
    fun timeoutExampleAndContinue() {
        var advances = 0
        val timedOut =
            recognized.copy(
                phase = GamePhase.TurnFailed,
                target = "dog",
                selectedModel = DrawingDifficulty.EASY,
                roundResults =
                    listOf(
                        RoundResult(
                            target = "alarm_clock",
                            elapsedMilliseconds = 30_000,
                            points = 0,
                            outcome = RoundOutcome.TIMED_OUT,
                        ),
                    ),
            )
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = timedOut,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("expected_doodle")).fetchSemanticsNodes().isNotEmpty()
        }
        compose
            .onNodeWithTag("expected_doodle")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Example drawing of Alarm clock")
        compose.onNodeWithTag("auto_advance_countdown").assertDoesNotExist()
        val screenshot = compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir("test-screenshots"), "timeout-example.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithTag("next_round_button").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, advances) }
    }

    @Test
    fun lostRoundShowsBothPictures() {
        val lost =
            RoundResult(
                target = "alarm_clock",
                elapsedMilliseconds = 30_000,
                points = 0,
                outcome = RoundOutcome.TIMED_OUT,
            )
        var look by mutableStateOf("en" to PHONE)
        compose.activity.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(look.second) then
                    DeviceConfigurationOverride.Locales(LocaleList(look.first)),
            ) {
                KritzelGuessTheme {
                    RoundResultContent(
                        state = recognized.copy(phase = GamePhase.TurnFailed, roundResults = listOf(lost)),
                        autoAdvanceSeconds = 0,
                        actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
                        drawing = { INKED_DRAWING },
                    )
                }
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("expected_doodle")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("round_own_picture").assertDoesNotExist()
        compose.onNodeWithTag("round_mine").performClick()
        compose.onNodeWithTag("round_own_picture").assertIsDisplayed()
        compose.onNodeWithTag("expected_doodle").assertDoesNotExist()
        compose.onNodeWithTag("round_example").performClick()
        compose.onNodeWithTag("expected_doodle").assertIsDisplayed()
        // Everything fits a small phone at once.
        val scroll = SemanticsProperties.VerticalScrollAxisRange
        listOf("en", "de", "fil", "fr", "ja").forEach { locale ->
            compose.runOnIdle { look = locale to PHONE }
            compose.waitForIdle()
            val ranges = compose.onAllNodes(SemanticsMatcher.keyIsDefined(scroll)).fetchSemanticsNodes()
            ranges.forEach { assertEquals("$locale scrolls", 0f, it.config[scroll].maxValue(), 0f) }
        }
    }

    @Test
    fun lookingAtTheExampleTakesTime() {
        var advances = 0
        var isExampleShown by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            KritzelGuessTheme {
                Box(Modifier.fillMaxSize()) {
                    RoundExampleOverlay(
                        RoundExample("cat", isExampleShown) { isExampleShown = it },
                        Modifier.fillMaxSize(),
                    )
                }
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                    drawing = { INKED_DRAWING },
                    look = RoundResultLook(isCompact = true, isExampleShown = isExampleShown),
                )
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.runOnIdle { isExampleShown = true }
        compose.mainClock.advanceTimeBy(10_000)
        compose.waitForIdle()
        compose.onNodeWithTag("auto_advance_countdown").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, advances) }
    }

    @Test
    fun successHasNoExample() {
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 0,
                    actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                )
            }
        }
        compose.onNodeWithTag("expected_doodle").assertDoesNotExist()
        // There is nothing to share without ink.
        compose.onNodeWithTag("share_drawing").assertDoesNotExist()
    }

    @Test
    fun shareStopsAutoAdvance() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            CompositionLocalProvider(LocalAgeChecker provides AgeChecker { _, _ -> AgeCheckDecision.PARENT_APPROVAL }) {
                KritzelGuessTheme {
                    RoundResultContent(
                        // A simulated demo result is never shared, so this round is a real one.
                        state = recognized.copy(isDemo = false),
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
        compose.mainClock.advanceTimeBy(5000)
        compose.waitForIdle()
        // A Google approval block keeps the round waiting behind the share flow.
        compose.onNodeWithTag("age_status_parent_approval").assertExists()
        compose.runOnIdle { assertEquals(0, advances) }
    }

    @Test
    fun shareCardRenders() {
        val text = ShareCardText("Alarm clock", listOf("Recognized in 4.2 s", "950 pts"), "KritzelGuess")
        val card = DrawingShareCard.render(INKED_DRAWING, text, shareCardStyle(compose.activity))
        assertEquals(DrawingShareCard.SIZE, card.width)
        assertEquals(DrawingShareCard.SIZE, card.height)
        File(compose.activity.getExternalFilesDir("test-screenshots"), "share-card.png").outputStream().use {
            card.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        // Other apps read the picture through the file provider, never through a file path.
        val uri = checkNotNull(writeSharePicture(compose.activity, card))
        val resolver = compose.activity.contentResolver
        assertEquals("image/png", resolver.getType(uri))
        val shared = resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
        assertEquals(DrawingShareCard.SIZE, shared.width)
    }

    @Test
    fun skipShowsExample() {
        val skipped =
            recognized.copy(
                phase = GamePhase.Skipped,
                roundResults =
                    listOf(
                        RoundResult(
                            target = "alarm_clock",
                            elapsedMilliseconds = 6_000,
                            points = 0,
                            outcome = RoundOutcome.SKIPPED,
                        ),
                    ),
            )
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = skipped,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("expected_doodle")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("expected_doodle").assertContentDescriptionEquals("Example drawing of Alarm clock")
        compose.onNodeWithTag("auto_advance_countdown").assertDoesNotExist()
    }

    @Test
    fun configuredAutoAdvance() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("auto_advance_countdown").assertTextEquals("Next round in 3 s")
        compose.mainClock.advanceTimeBy(3200)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, advances) }
    }

    @Test
    fun pausedResultWaitsToAdvance() {
        var advances = 0
        var isPaused by mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized.copy(isPaused = isPaused),
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                )
            }
        }
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(0, advances)
            isPaused = false
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_200)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, advances) }
    }

    @Test
    fun cancelAutoAdvance() {
        var advances = 0
        compose.mainClock.autoAdvance = false
        compose.activity.setContent {
            KritzelGuessTheme {
                RoundResultContent(
                    state = recognized,
                    autoAdvanceSeconds = 3,
                    actions = RoundResultActions(onNext = { advances++ }, onExit = {}, onHistory = {}),
                    drawing = { EMPTY_DRAWING },
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithTag("cancel_auto_advance").performClick()
        compose.mainClock.advanceTimeBy(5000)
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(0, advances) }
    }
}

private val EMPTY_DRAWING = DrawingSnapshot(strokes = emptyList(), revision = 0, editEpoch = 0)

// A small house in the middle of the logical canvas.
internal val INKED_DRAWING =
    DrawingSnapshot(
        strokes =
            listOf(
                stroke(300f, 480f, 300f, 760f, 720f, 760f, 720f, 480f, 300f, 480f),
                stroke(260f, 500f, 510f, 260f, 760f, 500f),
                stroke(460f, 760f, 460f, 620f, 560f, 620f, 560f, 760f),
            ),
        revision = 1,
        editEpoch = 0,
    )

private fun stroke(vararg xy: Float) =
    Stroke(
        points =
            xy.toList().chunked(2).mapIndexed { index, (x, y) -> StrokePoint(x = x, y = y, timestampMs = index * 10L) },
        width = 14f,
    )

// The free area of a Galaxy S25 between its system bars.
private val PHONE = DpSize(width = 360.dp, height = 697.dp)
