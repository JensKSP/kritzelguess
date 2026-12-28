/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.FakePromptSpeaker
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The voice reads the word to draw and nothing else. */
class CampaignVoiceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private val speaker = FakePromptSpeaker()
    private val restoration = StateRestorationTester(compose)
    private val owl = farm.places[2]
    private val paper = drawingState(owl, farmProgress(finished = 2))

    @Before
    fun show() {
        journey.state = mapState(farmProgress(finished = 1))
        restoration.setContent { JourneyStage(journey, speaker = speaker) }
    }

    @Test
    fun everythingElseStaysSilent() {
        val finished = farmProgress(finished = 2)
        listOf(
                mapState(),
                sceneState(),
                sceneState(finished),
                sceneState(farmProgress(farm.places.take(3))).copy(landedPlaceId = owl.id),
                celebrationState(),
                mapState(finished),
            )
            .forEach(::visit)
        assertRead()
    }

    @Test
    fun paperReadsItsWordOnce() {
        visit(paper)
        assertRead("Owl" to 2)
        val guess = GuessAttempt("dog", .1f, 3_000)
        listOf(
                paper.attempt?.let { it.copy(round = it.round.copy(guessHistory = listOf(guess))) },
                paper.attempt?.copy(isChecking = true),
                paper.attempt?.copy(isHelpShown = true, isStuck = true),
                paper.attempt?.copy(isExampleShown = true),
                paper.attempt?.copy(guessedStrokes = 1, isSuccessShown = true),
                paper.attempt?.copy(guessedStrokes = 1),
            )
            .forEach { visit(paper.copy(attempt = it)) }
        assertRead("Owl" to 2)
        // The next visit begins anew.
        visit(sceneState(farmProgress(finished = 2)))
        visit(paper)
        assertRead("Owl" to 2, "Owl" to 2)
    }

    @Test
    fun everyChoiceIsRead() {
        visit(paper)
        visit(drawingState(owl.atLevel(DrawingDifficulty.EASY)) { it.copy(isChoosing = true) })
        visit(drawingState(owl.atLevel(DrawingDifficulty.HARD)) { it.copy(isChoosing = true) })
        visit(drawingState(owl.atLevel(DrawingDifficulty.HARD)))
        assertRead("Owl" to 2, "Cat" to 2, "Eagle" to 2)
    }

    @Test
    fun loudspeakerRepeatsTheWord() {
        visit(paper)
        compose.runOnIdle { speaker.readings.clear() }
        compose.onNodeWithTag("speak_prompt").performClick()
        assertRead("Owl" to 1)
    }

    @Test
    fun recreatedPaperStaysSilent() {
        visit(paper)
        compose.runOnIdle {
            speaker.readings.clear()
            // A new process reads the journey first and then goes back to the paper.
            journey.state = CampaignUiState()
        }
        restoration.emulateSavedInstanceStateRestore()
        visit(paper)
        assertRead()
        visit(mapState(farmProgress(finished = 1)))
        visit(paper)
        assertRead("Owl" to 2)
    }

    private fun visit(state: CampaignUiState) {
        compose.runOnIdle { journey.state = state }
        compose.waitForIdle()
    }

    private fun assertRead(vararg readings: Pair<String, Int>) = compose.runOnIdle {
        assertEquals(readings.toList(), speaker.readings.toList())
    }
}
