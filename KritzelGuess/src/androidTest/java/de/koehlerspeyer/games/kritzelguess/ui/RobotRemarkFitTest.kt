/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.AppContainer
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The robot's remark on a recognized drawing is complete and takes no more room than the drawing tools did. */
@OptIn(ExperimentalTestApi::class)
class RobotRemarkFitTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private var size by mutableStateOf(PORTRAIT)
    private var locale by mutableStateOf("en")
    private var fontScale by mutableFloatStateOf(1f)
    private var state by mutableStateOf(DRAWING)

    @Test
    fun remarksFitTheTools() {
        showGame()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val problems =
            context.resources.getStringArray(R.array.supported_language_tags).flatMap { tag ->
                listOf(PORTRAIT to "game_tools_panel", LANDSCAPE to "game_side_panel").flatMap { (shown, panel) ->
                    compose.runOnIdle {
                        locale = tag
                        size = shown
                        state = DRAWING
                    }
                    val room = height(panel)
                    val streak = recognized(GAMES.first()).copy(format = GameFormat.ALL_YOU_CAN_DRAW)
                    problems(streak, panel, room) +
                        GAMES.flatMap { rounds ->
                            rounds.indices.flatMap { problems(recognized(rounds.take(it + 1)), panel, room) }
                        }
                }
            }
        assertTrue(problems.distinct().joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    // Text heights round differently at every screen density, so a remark that just fits at one may not at another.
    @Test
    fun remarkFitsAtOtherDensities() {
        compose.activity.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(locale))) {
                DENSITIES.forEach { dpi ->
                    // The test device may lack the pixels, so the screen keeps its size in dp and may reach past the
                    // window.
                    CompositionLocalProvider(LocalDensity provides Density(density = dpi / 160f, fontScale = 1f)) {
                        Box(Modifier.requiredSize(PORTRAIT)) { Game() }
                    }
                }
            }
        }
        val rooms = panelHeightsByDpi()
        compose.runOnIdle { state = recognized(MANY_MISSES.take(2)) }
        val lines = compose.onAllNodesWithTag("robot_remark").fetchSemanticsNodes().map { layout(it).lineCount }
        assertEquals("A longer remark is needed to fill both lines", DENSITIES.map { 2 }, lines)
        val taller = panelHeightsByDpi().filter { (dpi, height) -> height > rooms.getValue(dpi) }
        assertEquals("The panel grows at these densities from $rooms", emptyMap<Int, Int>(), taller)
    }

    private fun panelHeightsByDpi(): Map<Int, Int> =
        compose.onAllNodesWithTag("game_tools_panel").fetchSemanticsNodes().associate {
            (it.layoutInfo.density.density * 160).roundToInt() to it.size.height
        }

    @Test
    fun largeTextKeepsTheRemark() {
        showGame()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cutOff =
            context.resources.getStringArray(R.array.supported_language_tags).flatMap { tag ->
                listOf(PORTRAIT, LANDSCAPE).flatMap { shown ->
                    listOf(1.3f, 2f).flatMap { scale -> checkLargeText(tag, shown, scale) }
                }
            }
        assertEquals(emptyList<String>(), cutOff)
    }

    private fun checkLargeText(tag: String, shown: DpSize, scale: Float): List<String> {
        compose.runOnIdle {
            locale = tag
            size = shown
            fontScale = scale
            state = recognized(LONG_NAMES)
        }
        val countdown = layout("auto_advance_countdown")
        assertFalse("$tag $shown $scale: ${countdown.layoutInput.text}", countdown.hasVisualOverflow)
        compose.onNodeWithTag("next_round_button").performScrollTo().assertIsDisplayed()
        return clippedRemarks(MANY_MISSES) + clippedRemarks(LONG_NAMES)
    }

    private fun clippedRemarks(rounds: List<RoundResult>): List<String> =
        rounds.indices.mapNotNull { index ->
            compose.runOnIdle { state = recognized(rounds.take(index + 1)) }
            val remark = layout("robot_remark")
            "$locale $size $fontScale: ${remark.layoutInput.text}".takeIf { remark.hasVisualOverflow }
        }

    private fun problems(shown: GameState, panel: String, room: Int): List<String> {
        compose.runOnIdle { state = shown }
        val remark = layout("robot_remark")
        val countdown = layout("auto_advance_countdown")
        val growth = height(panel) - room
        return listOfNotNull(
                "cut off".takeIf { remark.isLineEllipsized(remark.lineCount - 1) },
                "countdown cut off".takeIf { countdown.hasVisualOverflow },
                "panel grows by $growth px".takeIf { growth > 0 },
            )
            .map { "$locale $panel: $it: ${remark.layoutInput.text}" }
    }

    private fun layout(tag: String): TextLayoutResult = layout(compose.onNodeWithTag(tag).fetchSemanticsNode())

    private fun layout(node: SemanticsNode): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun height(tag: String): Int = compose.onNodeWithTag(tag).fetchSemanticsNode().size.height

    private fun showGame() {
        compose.activity.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(size) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)) then
                    DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                Game()
            }
        }
    }

    @Composable
    private fun Game() {
        val factory = AppContainer(compose.activity).viewModelFactory
        val game = ViewModelProvider(compose.activity, factory)[GameViewModel::class.java]
        val result =
            @Composable {
                // Include the time-dependent white sausage line even when this test runs before noon.
                CompositionLocalProvider(LocalRobotHour provides { 12 }) { Result(state) }
            }
        KritzelGuessTheme {
            GamePlayContent(
                presentation =
                    GamePresentation(
                        state = state,
                        viewModel = game,
                        revision = 0,
                        isShowPrompt = false,
                        isShowWrongGuess = false,
                    ),
                onExit = {},
                onHistory = {},
                extras = GamePlayExtras(result = result.takeIf { state.isTerminal }),
            )
        }
    }
}

@Composable
private fun Result(state: GameState) {
    RoundResultContent(
        state = state,
        autoAdvanceSeconds = 3,
        actions = RoundResultActions(onNext = {}, onExit = {}, onHistory = {}),
        drawing = { DrawingSnapshot(strokes = emptyList(), revision = 0, editEpoch = 0) },
        look = RoundResultLook(isCompact = true),
    )
}

private val PORTRAIT = DpSize(width = 360.dp, height = 780.dp)
private val LANDSCAPE = DpSize(width = 780.dp, height = 360.dp)

// Common phone densities in dpi, and some between them at which rounding leaves the remark the least room.
private val DENSITIES = listOf(142, 192, 222, 242, 262, 295, 320, 412, 420, 480, 560)

// Enough rounds that every result counts down to the next one.
private val DRAWING = GameState(target = "cat", phase = GamePhase.Drawing, isDemo = false, totalRounds = 20)

// A line only returns after all others, so each of these games tells every line that fits its rounds.
private val MANY_MISSES = List(11) { round("potato_masher", "watering_can", "bobblehead_dachshund") }
// Long translated names can push a remark past four lines at 200% text size.
private val LONG_NAMES =
    List(11) { round("bobblehead_dachshund", "lederhosen", "white_sausages_in_tureen", target = "jack_in_the_box") }
private val GAMES =
    listOf(List(5) { round(elapsedMs = 59_000) }, MANY_MISSES) + WORD_LINES.keys.map { listOf(round(target = it)) }

private fun round(vararg wrong: String, target: String = "cat", elapsedMs: Long = 12_000) =
    RoundResult(
        target = target,
        elapsedMilliseconds = elapsedMs,
        points = 1_250,
        outcome = RoundOutcome.RECOGNIZED,
        guessHistory = (wrong.toList() + target).map { GuessAttempt(it, confidence = .94f, elapsedMilliseconds = 0) },
    )

// Paused, so the countdown stands still.
private fun recognized(rounds: List<RoundResult>) =
    DRAWING.copy(
        phase = GamePhase.Recognized,
        isPaused = true,
        roundResults = rounds,
    )
