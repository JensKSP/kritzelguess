/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Checks what screen readers find on the lobby's rules card. */
class RulesSummaryTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cardSpeaksEveryRule() {
        var edits = 0
        var rules = emptyList<String>()
        val settings =
            MultiplayerSettings(
                format = GameFormat.POINTS_CHALLENGE,
                mode = GameMode.INCREASING,
                rounds = 12,
                timePercent = 75,
            )
        compose.setContent {
            // The expected words come from the same resources, so the test holds in every device language.
            rules =
                listOf(
                    stringResource(formatName(settings.format)),
                    stringResource(formatRule(settings.format)),
                    stringResource(modeLabel(settings.mode)),
                    stringResource(R.string.mp_round_count, settings.rounds),
                    stringResource(R.string.drawing_percent, settings.timePercent),
                )
            KritzelGuessTheme { RulesSummary(settings) { edits++ } }
        }
        val card = compose.onNodeWithTag("multiplayer_rules")
        card.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.runOnIdle { assertEquals(5, rules.distinct().size) }
        rules.forEach { card.assert(hasContentDescription(it, substring = true)) }
        // Everything on the card except the button answers with the card's summary.
        card.onChildren().assertCountEquals(1)
        compose.onNodeWithTag("multiplayer_settings_edit").assert(hasClickAction()).performClick()
        compose.runOnIdle { assertEquals(1, edits) }
    }
}
