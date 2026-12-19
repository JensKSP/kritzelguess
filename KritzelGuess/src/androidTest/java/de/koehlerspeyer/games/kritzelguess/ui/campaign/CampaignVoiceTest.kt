/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.ui.FakePromptSpeaker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Reads each line when a child needs it, and not again whenever a bubble closes. */
class CampaignVoiceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private val speaker = FakePromptSpeaker()
    private val restoration = StateRestorationTester(compose)

    @Before
    fun show() {
        journey.state = mapState(farmProgress(finished = 1))
        restoration.setContent { JourneyStage(journey, speaker = speaker) }
    }

    @Test
    fun recreatedScreenStaysSilent() {
        val scene = sceneState(farmProgress(finished = 2))
        val paper = drawingState(farm.places[2], scene.progress)
        val laterPaper =
            drawingState(farm.places[2], scene.progress) { it.copy(round = it.round.copy(roundId = LATER_ROUND)) }
        listOf(listOf(scene) to scene, listOf(scene, laterPaper) to paper).forEach { (visited, restored) ->
            compose.runOnIdle { journey.state = mapState(farmProgress(finished = 1)) }
            visited.forEach { next -> compose.runOnIdle { journey.state = next } }
            compose.runOnIdle {
                assertEquals(visited.size, speaker.readings.size)
                speaker.readings.clear()
                // A new process reads the journey first and then goes back to the screen. It counts rounds from 1
                // again.
                journey.state = CampaignUiState()
            }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { journey.state = restored }
            compose.runOnIdle { assertTrue(speaker.readings.isEmpty()) }
            // A visit to the map starts over.
            compose.runOnIdle { journey.state = mapState(farmProgress(finished = 1)) }
            compose.runOnIdle { journey.state = scene }
            compose.runOnIdle { assertEquals(text(R.string.campaign_farm_discover) to 1, speaker.readings.single()) }
            compose.runOnIdle { speaker.readings.clear() }
        }
    }

    @Test
    fun sceneAndPaperReadLinesOnce() {
        compose.runOnIdle { assertTrue(speaker.readings.isEmpty()) }
        val request = text(R.string.campaign_farm_discover) to 1
        val word = "Cat" to 2
        val scene = sceneState(farmProgress(finished = 2))
        val paper = drawingState(farm.places[2], scene.progress)
        compose.runOnIdle { journey.state = scene }
        compose.runOnIdle { assertEquals(listOf(request), speaker.readings.toList()) }
        compose.runOnIdle { journey.state = paper }
        compose.runOnIdle { assertEquals(listOf(request, word), speaker.readings.toList()) }
        val help = paper.copy(attempt = paper.attempt?.copy(isHelpShown = true, isStuck = true))
        compose.runOnIdle { journey.state = help }
        compose.runOnIdle {
            assertEquals(3, speaker.readings.size)
            assertTrue(speaker.readings.last().first.startsWith(text(R.string.campaign_help_stuck)))
        }
        // The same help again, the word behind it and the request back on the scene are known by now.
        listOf(paper, help, paper, scene).forEach { next ->
            compose.runOnIdle { journey.state = next }
            compose.waitForIdle()
        }
        compose.runOnIdle { assertEquals(3, speaker.readings.size) }
        compose.runOnIdle { journey.state = paper }
        compose.runOnIdle { assertEquals(word, speaker.readings.last()) }
    }

    @Test
    fun robotSaysItsGuessAndTheStamp() {
        val guessed = drawingState { it.copy(guessedStrokes = 1, isSuccessShown = true) }
        compose.runOnIdle { journey.state = guessed }
        compose.runOnIdle {
            assertEquals(StageLook().text(R.string.campaign_guessed, "Rabbit") to 1, speaker.readings.last())
        }
        compose.runOnIdle { journey.state = celebrationState(CampaignStage.Discover) }
        compose.runOnIdle { assertEquals(text(R.string.campaign_stamp_earned) to 1, speaker.readings.last()) }
        compose.runOnIdle { journey.state = sceneState() }
        // The loudspeaker beside a line repeats it.
        compose.runOnIdle { speaker.readings.clear() }
        compose.onNodeWithContentDescription(text(R.string.campaign_hear_again)).performClick()
        compose.runOnIdle { assertEquals(text(R.string.campaign_farm_discover) to 1, speaker.readings.single()) }
    }

    @Test
    fun sunsetIsSaidOnce() {
        val paper = drawingState(farm.places[2])
        val night = paper.copy(attempt = paper.attempt?.copy(isLate = true, hasSunJustSet = true))
        val help = night.copy(attempt = night.attempt?.copy(isHelpShown = true))
        listOf(paper, night, help, night).forEach { next ->
            compose.runOnIdle { journey.state = next }
            compose.waitForIdle()
        }
        val sunset = text(R.string.campaign_sunset) to 1
        compose.runOnIdle { assertEquals(1, speaker.readings.count { it == sunset }) }
        // Back in the picture, the robot explains the night. On the paper for the next drawing it says only the word.
        compose.runOnIdle { journey.state = nightState() }
        compose.runOnIdle { assertEquals(text(R.string.campaign_night) to 1, speaker.readings.last()) }
        compose.runOnIdle { journey.state = drawingState(farm.places[1]) { it.copy(isLate = true) } }
        compose.runOnIdle { assertEquals("Pig" to 2, speaker.readings.last()) }
    }

    private fun text(id: Int) = StageLook().text(id)
}

private const val LATER_ROUND = 3L
