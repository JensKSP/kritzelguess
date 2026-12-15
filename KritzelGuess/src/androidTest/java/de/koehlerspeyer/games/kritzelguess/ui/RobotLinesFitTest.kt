/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The robot's remarks around a guess have one line each; a joke cut off before its end is none. */
class RobotLinesFitTest {
    @get:Rule val compose = createComposeRule()

    private var locale by mutableStateOf("en")
    private var state by mutableStateOf(drawing(round = 0))

    @Test
    fun guessRemarksFitTheS25() {
        // The panels keep 12 dp to the screen edge, and the tools' panel another 8 dp inside.
        showRemarks(panelWidth = S25_WIDTH - 40.dp)
        val cut = inEveryLanguage {
            // Every waiting remark, then every remark for a guess the robot is unsure, sure or desperate about.
            waitingRemarksCut() +
                (1..REMARK_TURNS).flatMap { count ->
                    listOf(.2f, .9f).flatMap { confidence ->
                        cutText(drawing(round = 0, guesses = count, confidence = confidence), "wrong_guess_remark")
                    }
                }
        }
        assertTrue(cut.joinToString(separator = "\n", prefix = "\n"), cut.isEmpty())
    }

    // A phone on its side has a 310 dp panel with 12 dp of padding.
    @Test
    fun waitingRemarksFitSidePanel() {
        showRemarks(panelWidth = 286.dp)
        val cut = inEveryLanguage { waitingRemarksCut() }
        assertTrue(cut.joinToString(separator = "\n", prefix = "\n"), cut.isEmpty())
    }

    private fun showRemarks(panelWidth: Dp) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(locale))) {
                CompositionLocalProvider(LocalDensity provides Density(density = S25_DENSITY, fontScale = 1f)) {
                    KritzelGuessTheme { GuessRemarks(state, panelWidth) }
                }
            }
        }
    }

    private fun inEveryLanguage(check: () -> List<String>): Set<String> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return context.resources
            .getStringArray(R.array.supported_language_tags)
            .flatMap { tag ->
                locale = tag
                check()
            }
            .toSet()
    }

    private fun waitingRemarksCut(): List<String> =
        (0L until WAITING_REMARKS).flatMap { round -> cutText(drawing(round), "fullscreen_guess") }

    private fun cutText(shown: GameState, tag: String): List<String> {
        state = shown
        compose.waitForIdle()
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.filter { it.isLineEllipsized(0) }.map { "$locale: ${it.layoutInput.text}" }
    }
}

@Composable
private fun GuessRemarks(state: GameState, panelWidth: Dp) {
    Column(Modifier.width(S25_WIDTH)) {
        WrongGuessFlash(
            isVisible = true,
            remark = wrongGuessLine(state),
            label = "",
            modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth(),
        )
        Column(Modifier.width(panelWidth)) { GuessPanel(state, onHistory = {}) }
    }
}

private fun drawing(round: Long, guesses: Int = 0, confidence: Float = 0f) =
    GameState(
        phase = GamePhase.Drawing,
        isDemo = false,
        roundId = round,
        guessHistory = List(guesses) { GuessAttempt("cat", confidence, elapsedMilliseconds = it * 3_000L) },
    )

private val S25_WIDTH = 360.dp
private const val S25_DENSITY = 2f
private const val WAITING_REMARKS = 5L
// Turns 1 to 4 cover the three unsure remarks, turns 5 to 8 the three desperate ones.
private const val REMARK_TURNS = 8
