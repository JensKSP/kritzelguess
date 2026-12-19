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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.pressBack
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.DAY_MS
import de.koehlerspeyer.games.kritzelguess.game.campaign.GUESSES_FOR_ALL_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The paper stays free: help and praise take the tools' place and nothing on the screen jumps. */
class CampaignDrawingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var look by mutableStateOf(StageLook())

    @Before
    fun show() {
        journey.state = drawingState()
        compose.setContent { JourneyStage(journey, look) }
    }

    @Test
    fun toolsFollowTheInk() {
        compose.onNodeWithTag("journey_undo").assertIsNotEnabled()
        compose.onNodeWithTag("journey_clear").assertIsNotEnabled()
        compose.onNodeWithTag("journey_help").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_paper").performTouchInput {
            swipe(start = center - Offset(x = 80f, y = 0f), end = center + Offset(x = 80f, y = 40f))
        }
        compose.runOnIdle { assertEquals(1, journey.document.snapshot().strokes.size) }
        compose.onNodeWithTag("journey_undo").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_clear").assertIsEnabled().performClick()
        assertEquals(listOf("openHelp", "undo", "clear"), journey.calls)
    }

    @Test
    fun helpOffersThreeWays() {
        change { it.copy(isHelpShown = true, isStuck = true) }
        compose.onNodeWithTag("journey_help_use").assertIsNotEnabled()
        compose.runOnIdle { journey.document.draw(house) }
        compose.onNodeWithTag("journey_help_keep").performClick()
        compose.onNodeWithTag("journey_help_example").performClick()
        compose.onNodeWithTag("journey_help_use").assertIsEnabled().performClick()
        assertEquals(listOf("closeHelp", "showExample true", "useMyDrawing"), journey.calls)
    }

    @Test
    fun exampleClosesWithBackToo() {
        compose.runOnIdle { journey.document.draw(house) }
        val drawn = journey.document.snapshot().strokes
        change { it.copy(isHelpShown = true, isExampleShown = true) }
        compose.onNodeWithTag("journey_example").assertIsDisplayed()
        compose.onNodeWithTag("journey_example_close").performClick()
        assertEquals(listOf("showExample false"), journey.calls)
        pressBack()
        compose.runOnIdle { assertEquals(listOf("showExample false", "showExample false"), journey.calls) }
        change { it.copy(isExampleShown = false) }
        compose.onNodeWithTag("journey_example").assertDoesNotExist()
        assertEquals(drawn, journey.document.snapshot().strokes)
    }

    @Test
    fun guessedDrawingCanOnlyGrow() {
        compose.runOnIdle { journey.document.draw(house) }
        change { it.copy(guessedStrokes = house.size, isSuccessShown = true) }
        compose.onNodeWithTag("journey_success_bubble").assertIsDisplayed()
        compose.onNodeWithTag("journey_finish_drawing").performClick()
        compose.onNodeWithTag("journey_see_scene").performClick()
        change { it.copy(guessedStrokes = house.size) }
        compose.onNodeWithTag("journey_clear").assertDoesNotExist()
        compose.onNodeWithTag("journey_undo").assertIsNotEnabled()
        compose.onNodeWithTag("journey_see_scene").assertIsDisplayed().performClick()
        compose.runOnIdle { journey.document.draw(listOf(listOf(700f to 700f, 800f to 800f))) }
        compose.onNodeWithTag("journey_undo").assertIsEnabled()
        // A drawing the robot already knows goes to the picture the usual way.
        change { it.copy(guessedStrokes = house.size, isHelpShown = true) }
        compose.onNodeWithTag("journey_help_use").performClick()
        assertEquals(listOf("keepDrawing", "seeInScene", "seeInScene", "seeInScene"), journey.calls)
    }

    @Test
    fun paperShowsWhatIsStillPossible() {
        fun assertStars(count: Int) {
            val inReach = look.text(R.string.campaign_stars_in_reach, count, MAX_STARS)
            compose.onNodeWithTag("journey_stars").assertIsDisplayed().assert(hasContentDescription(inReach))
        }
        assertStars(3)
        compose.onNodeWithTag("journey_daylight").assertIsDisplayed()
        val guesses = List(GUESSES_FOR_ALL_STARS) { GuessAttempt("label $it", .1f, 3_000) }
        change { it.copy(round = it.round.copy(guessHistory = guesses)) }
        assertStars(2)
        change { it.copy(daylightUsedMs = DAY_MS, isLate = true) }
        assertStars(1)
        compose.onNodeWithTag("journey_daylight").assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..1f))
        // What was earned stays, even if the sun sets while the player finishes the drawing.
        change { it.copy(guessedStrokes = 1, stars = 3, isSuccessShown = true) }
        val earned = look.text(R.string.campaign_stars, 3, MAX_STARS)
        compose.onNodeWithTag("journey_earned_stars").assertIsDisplayed().assert(hasContentDescription(earned))
    }

    @Test
    fun nothingCoversOrMovesThePaper() {
        compose.runOnIdle { journey.document.draw(house) }
        val locales = listOf("en", "de", "ja")
        val looks = listOf(PHONE, PHONE_LANDSCAPE, TABLET).flatMap { size -> locales.map { StageLook(size, it) } }
        looks.forEach { next ->
            compose.runOnIdle { look = next }
            val panels = panelsByState()
            val calm = panels.values.first()
            assertTrue("$next has no panel", calm.isNotEmpty())
            panels.forEach { (name, found) -> assertEquals("$next $name moves the panels", calm, found) }
        }
    }

    @Test
    fun missingRobotExplainsItself() {
        compose.runOnIdle { journey.state = journey.state.copy(engine = CampaignEngine.Unavailable) }
        compose.onNodeWithTag("journey_engine_notice").assertIsDisplayed()
        compose.onNodeWithTag("journey_engine_retry").performClick()
        assertEquals(listOf("retryEngine"), journey.calls)
    }

    @Test
    fun wakingRobotExplainsTheWait() {
        compose.runOnIdle { journey.state = journey.state.copy(engine = CampaignEngine.Loading) }
        compose.onNodeWithTag("journey_engine_notice").assertIsDisplayed()
        compose.onNodeWithTag("journey_engine_retry").assertDoesNotExist()
        // A guessed drawing does not wait for anybody.
        change { it.copy(guessedStrokes = 0) }
        compose.onNodeWithTag("journey_engine_notice").assertDoesNotExist()
    }

    @Test
    fun drawingComesBackToItsPlace() {
        val looks = listOf(PHONE_LANDSCAPE, PHONE, TABLET).map { StageLook(it) }
        (looks + looks.map { it.copy(direction = LayoutDirection.Rtl) }).forEach { next ->
            show(next)
            // All the way across the free paper, from edge to panel.
            val (start, end) = freePaper()
            compose.onNodeWithTag("journey_paper").performTouchInput {
                swipe(start = Offset(x = start, y = centerY), end = Offset(x = end, y = centerY))
            }
            compose.runOnIdle { journey.state = previewState() }
            compose.runOnIdle { journey.state = drawingState() }
            compose.onNodeWithTag("journey_paper").performTouchInput { click(Offset(x = start, y = centerY)) }
            compose.runOnIdle {
                val (line, dot) = journey.document.snapshot().strokes
                assertEquals("$next", line.points.first().x, dot.points.first().x, 1f)
                assertEquals("$next", line.points.first().y, dot.points.first().y, 1f)
            }
        }
    }

    @Test
    fun growingPanelHidesNoInk() {
        show(StageLook(PHONE))
        val sheet = compose.onNodeWithTag("journey_paper").fetchSemanticsNode().boundsInRoot
        val calm = toolsTop()
        val low = calm - sheet.top - EDGE
        val paper = compose.onNodeWithTag("journey_paper")
        paper.performTouchInput { swipe(start = Offset(x = EDGE, y = low), end = Offset(x = centerX, y = low)) }
        assertTrue(hasInkAbove(calm))
        // The notice about the missing robot needs more room than the robot's guesses.
        compose.runOnIdle { journey.state = journey.state.copy(engine = CampaignEngine.Unavailable) }
        val grown = toolsTop()
        assertTrue("The panel must reach the line, but went from $calm to $grown", grown < calm - 2 * EDGE)
        assertTrue(hasInkAbove(grown))
    }

    private fun toolsTop() = compose.onNodeWithTag("journey_tools_panel").fetchSemanticsNode().boundsInRoot.top

    // Looks between the middle of the paper and the panel that starts at [bottom].
    private fun hasInkAbove(bottom: Float): Boolean {
        val picture = compose.onNodeWithTag("journey_paper").captureToImage().toPixelMap()
        return (picture.height / 2 until bottom.toInt()).any { y ->
            (0 until picture.width).any { x -> picture[x, y] == Ink }
        }
    }

    @Test
    fun emptiedPaperIsLikeNew() {
        show(StageLook(PHONE_LANDSCAPE))
        val paper = compose.onNodeWithTag("journey_paper")
        paper.performTouchInput { click(center) }
        // This line reaches behind the panel, so the paper comes back smaller.
        compose.runOnIdle { journey.document.draw(listOf(listOf(-500f to 100f, 1500f to 900f))) }
        compose.runOnIdle { journey.state = previewState() }
        compose.runOnIdle { journey.state = drawingState() }
        compose.onNodeWithTag("journey_paper").performTouchInput { click(Offset(x = EDGE, y = centerY)) }
        val fresh = firstDot()
        compose.runOnIdle { assertTrue(journey.document.clear()) }
        compose.onNodeWithTag("journey_paper").performTouchInput { click(center) }
        compose.runOnIdle {
            val dot = firstDot()
            assertEquals(fresh.x, dot.x, 1f)
            assertEquals(fresh.y, dot.y, 1f)
        }
    }

    private fun firstDot(): StrokePoint {
        val stroke = journey.document.snapshot().strokes.first()
        return stroke.points.single()
    }

    private fun show(next: StageLook) = compose.runOnIdle {
        journey.document.reset()
        journey.state = drawingState()
        look = next
    }

    // Where the paper starts and ends beside the panel, with room for the whole brush.
    private fun freePaper(): Pair<Float, Float> {
        val sheet = compose.onNodeWithTag("journey_paper").fetchSemanticsNode().boundsInRoot
        val panel = compose.onAllNodesWithTag("journey_side_panel").fetchSemanticsNodes().firstOrNull()?.boundsInRoot
        val isPanelLeft = look.direction == LayoutDirection.Rtl
        val start = panel?.takeIf { isPanelLeft }?.let { it.right - sheet.left } ?: 0f
        val end = panel?.takeUnless { isPanelLeft }?.let { it.left - sheet.left } ?: sheet.width
        // Beside a wide panel the paper ends before it.
        return maxOf(a = start, b = 0f) + EDGE to minOf(a = end, b = sheet.width) - EDGE
    }

    @Test
    fun updatesNeverEndAStroke() {
        val sizes = listOf(PHONE, PHONE_LANDSCAPE, TABLET, DpSize(width = 320.dp, height = 280.dp))
        sizes.forEach { size ->
            show(StageLook(size))
            val paper = compose.onNodeWithTag("journey_paper")
            paper.performTouchInput { down(center) }
            // Along the edge, where the drawing would not stay if it were opened again.
            listOf(false, true, false).forEachIndexed { index, isPenDown ->
                paper.performTouchInput { moveTo(Offset(x = 1f, y = centerY + index * STEP)) }
                change { it.copy(isPenDown = isPenDown) }
            }
            compose.runOnIdle { assertTrue("$size ends the stroke", journey.document.hasActiveStroke) }
            paper.performTouchInput { up() }
            compose.runOnIdle {
                val stroke = journey.document.snapshot().strokes.single()
                val along = stroke.points.takeLast(3)
                along.forEach { assertEquals("$size moves the paper", along.first().x, it.x, .01f) }
                val scale = (along[1].y - along[0].y) / (along[2].y - along[1].y)
                assertEquals("$size scales the paper", 1f, scale, .01f)
            }
        }
    }

    @Test
    fun earlierGuessIsRemembered() {
        // After the app was closed, the robot still knows this drawing but no longer its other guesses.
        change { it.copy(guessedStrokes = house.size) }
        compose.onNodeWithTag("fullscreen_guess").assertTextEquals("Rabbit")
    }

    @Test
    fun demoTakesNoDrawing() {
        compose.runOnIdle { journey.document.draw(house) }
        change { it.copy(isHelpShown = true) }
        compose.onNodeWithTag("journey_help_use").assertIsEnabled()
        compose.runOnIdle { journey.state = journey.state.copy(isDemo = true) }
        compose.onNodeWithTag("journey_help_use").assertIsNotEnabled()
        change { it.copy(isHelpShown = true, guessedStrokes = house.size) }
        compose.runOnIdle { journey.state = journey.state.copy(isDemo = true) }
        compose.onNodeWithTag("journey_help_use").assertIsEnabled()
    }

    // The bounds of all panels for each thing the robot can show. Its bubbles have to stay inside a panel.
    private fun panelsByState(): Map<String, List<Rect>> {
        val shown: Map<String, (CampaignAttempt) -> CampaignAttempt> =
            mapOf(
                "tools" to { it },
                "help" to { it.copy(isHelpShown = true, isStuck = true) },
                "success" to { it.copy(guessedStrokes = 3, isSuccessShown = true) },
                "finishing" to { it.copy(guessedStrokes = 3) },
            )
        val bubbles = mapOf("help" to "journey_help_bubble", "success" to "journey_success_bubble")
        return shown.mapValues { (name, update) ->
            change(update)
            val tags = listOf("journey_header_panel", "journey_tools_panel", "journey_side_panel")
            val panels = tags.flatMap { tag ->
                compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().map { it.boundsInRoot }
            }
            bubbles[name]?.let { tag ->
                val bubble = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                assertFalse("$look $name is empty", bubble.isEmpty)
                assertTrue("$look $name leaves its panel", panels.any { it.holds(bubble) })
            }
            panels
        }
    }

    private fun Rect.holds(other: Rect) =
        left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom

    private fun change(update: (CampaignAttempt) -> CampaignAttempt) = compose.runOnIdle {
        journey.state = drawingState(change = update)
    }
}

// Far enough from the edge for the whole brush.
private const val EDGE = 40f
private const val STEP = 20f
