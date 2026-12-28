/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The robot in the picture answers whoever touches it. */
class RobotGreetingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var isInScene by mutableStateOf(false)
    private val answers =
        SemanticsMatcher.expectValue(
            SemanticsProperties.StateDescription,
            StageLook().text(R.string.campaign_robot_answer),
        )
    private val robot
        get() = compose.onNodeWithTag("journey_request")

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false
        journey.state = sceneState()
        compose.setContent {
            if (isInScene) JourneyStage(journey, StageLook(PHONE)) else GreetingRobot(height = 120.dp, words = "Draw")
        }
        compose.mainClock.advanceTimeBy(SETTLE_MS)
    }

    @Test
    fun everyTouchBringsAnother() {
        val waiting = picture()
        val greetings = List(RobotGreeting.entries.size + 1) { greet() }
        greetings.forEach { assertFalse("The robot does not move", it.sameAs(waiting)) }
        val different = greetings.dropLast(1)
        different.forEachIndexed { index, one ->
            assertTrue("$index comes twice", different.drop(index + 1).none { it.sameAs(one) })
        }
        assertTrue("After the last one comes the first", greetings.last().sameAs(greetings.first()))
        assertTrue("The robot waits as before", picture().sameAs(waiting))
    }

    @Test
    fun touchInTheSceneOpensNothing() {
        isInScene = true
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        robot.assert(!answers).performClick()
        compose.mainClock.advanceTimeBy(MOMENT_MS)
        robot.assert(answers)
        assertEquals(emptyList<String>(), journey.calls)
    }

    @Test
    fun anotherTouchDoesNotDisturb() {
        robot.performClick()
        compose.mainClock.advanceTimeBy(MOMENT_MS)
        robot.assert(answers).performClick()
        compose.mainClock.advanceTimeBy(LONGEST_MS)
        // The second touch neither waits nor starts it again.
        robot.assert(!answers).assertHasClickAction()
    }

    // The picture in the middle of a greeting, which is over afterwards.
    private fun greet() = run {
        robot.assert(!answers).performClick()
        compose.mainClock.advanceTimeBy(MOMENT_MS)
        robot.assert(answers)
        val shown = picture()
        compose.mainClock.advanceTimeBy(LONGEST_MS)
        robot.assert(!answers)
        shown
    }

    private fun picture() = robot.captureToImage().asAndroidBitmap()
}

private const val SETTLE_MS = 2_000L
private const val MOMENT_MS = 700L
private const val LONGEST_MS = 4_000L
