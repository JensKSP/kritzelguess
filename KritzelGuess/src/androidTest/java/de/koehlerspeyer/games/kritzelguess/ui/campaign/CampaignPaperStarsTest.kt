/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The robot's praise shows the stars of the place: those of this drawing or of a harder one before it. */
class CampaignPaperStarsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private val look = StageLook()

    @Before
    fun show() {
        journey.state = drawingState(snail)
        compose.setContent { JourneyStage(journey, look) }
    }

    @Test
    fun praiseShowsTheStars() {
        DrawingDifficulty.entries.forEach { level ->
            praise(snail.atLevel(level))
            assertStars(level.stars)
        }
        praise(snail.atLevel(DrawingDifficulty.HARD), isTimeUp = true)
        assertStars(1)
    }

    @Test
    fun harderDrawingKeepsItsStars() {
        val best = progressAt(forest, listOf(snail.atLevel(DrawingDifficulty.HARD)))
        praise(snail.atLevel(DrawingDifficulty.EASY), best)
        assertStars(MAX_STARS)
    }

    private fun praise(
        place: CampaignPlace,
        progress: CampaignProgress = progressAt(forest),
        isTimeUp: Boolean = false,
    ) {
        compose.runOnIdle {
            journey.state =
                drawingState(place, progress) {
                    it.copy(guessedStrokes = 1, isSuccessShown = true, isTimeUp = isTimeUp)
                }
        }
    }

    private fun assertStars(count: Int) {
        val stars = look.text(R.string.campaign_stars, count, MAX_STARS)
        compose.onNodeWithTag("journey_earned_stars").assertIsDisplayed().assert(hasContentDescription(stars))
    }
}
