/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.ModeFilter
import de.koehlerspeyer.games.kritzelguess.game.StatsFilter
import de.koehlerspeyer.games.kritzelguess.ui.ProfileLayoutTest.Companion.LONG_HISTORY
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class StatisticsRowsTest {
    @get:Rule val compose = createComposeRule()

    // Solo All you can draw games show the best streak beside the average per game. Both with five digits, they do not
    // fit a Galaxy S25 beside their labels in every language; there each label goes under its number, and the two
    // statistics keep their row within the page, with no word broken.
    @Test
    fun wideNumbersKeepTheirRow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags).toList()
        var locale by mutableStateOf(locales.first())
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(GALAXY_S25) then
                    DeviceConfigurationOverride.Locales(LocaleList(locale)),
            ) {
                KritzelGuessTheme {
                    Box(Modifier.padding(horizontal = PAGE_PADDING)) {
                        StatisticsPanel(
                            stats = LONG_HISTORY,
                            summaries = remember { FilterSummaries(LONG_HISTORY) },
                            filter = SOLO_STREAKS,
                            onFilter = {},
                            modifier = Modifier.testTag("panel"),
                        )
                    }
                }
            }
        }
        val problems = locales.flatMap { tag ->
            compose.runOnIdle { locale = tag }
            val panel = node("panel")
            val streak = node("stat_best_streak")
            val average = node("stat_per_game")
            listOfNotNull(
                "[$tag] the best streak and the average do not share a row"
                    .takeIf {
                        streak.positionInRoot.y != average.positionInRoot.y
                    },
                "[$tag] the average leaves the page"
                    .takeIf {
                        average.positionInRoot.x + average.size.width > panel.positionInRoot.x + panel.size.width + 1
                    },
            ) + compose.brokenWords(Locale.forLanguageTag(tag)).map { "[$tag] $it breaks a word" }
        }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private fun node(tag: String): SemanticsNode = compose.onNodeWithTag(tag).fetchSemanticsNode()

    private companion object {
        val GALAXY_S25 = DpSize(width = 360.dp, height = 697.dp)
        val PAGE_PADDING = 20.dp
        val SOLO_STREAKS = StatsFilter(mode = ModeFilter.SOLO, format = GameFormat.ALL_YOU_CAN_DRAW)
    }
}
