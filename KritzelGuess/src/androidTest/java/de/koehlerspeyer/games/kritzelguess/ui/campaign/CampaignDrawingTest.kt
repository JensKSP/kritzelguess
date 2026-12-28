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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The paper says what to do and stays free, and nothing on the screen jumps while the player draws. */
class CampaignDrawingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val journey = FakeJourney()
    private var look by mutableStateOf(StageLook())
    private val easy = farm.places.first().atLevel(DrawingDifficulty.EASY)

    @Before
    fun show() {
        journey.state = drawingState()
        compose.setContent { JourneyStage(journey, look) }
    }

    @Test
    fun toolsFollowTheInk() {
        compose.runOnIdle { journey.state = drawingState(easy) }
        // Blank paper offers nothing to press but the example.
        listOf("undo", "eraser", "clear", "done").forEach { compose.onNodeWithTag("journey_$it").assertIsNotEnabled() }
        compose.onNodeWithTag("journey_start_hint").assertIsDisplayed()
        assertRobotSays(R.string.campaign_draw_hint)
        compose.onNodeWithTag("journey_example_tile").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_paper").performTouchInput {
            swipe(start = center - Offset(x = 80f, y = 0f), end = center + Offset(x = 80f, y = 40f))
        }
        compose.runOnIdle { assertEquals(1, journey.document.snapshot().strokes.size) }
        assertRobotSays(R.string.campaign_watching)
        compose.onNodeWithTag("journey_undo").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_clear").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_done").assertIsEnabled().performClick()
        compose.onNodeWithTag("journey_example_tile").performClick()
        val calls = listOf("showExample true", "undo", "clear", "finishDrawing", "showExample true")
        assertEquals(calls, journey.calls)
    }

    @Test
    fun fingerLeavesWithTheFirstLine() {
        newPaper(roundId = 10)
        compose.onNodeWithTag("journey_finger").assertIsDisplayed()
        compose.onNodeWithTag("journey_paper").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, journey.document.strokeCount) }
        compose.onNodeWithTag("journey_finger").assertDoesNotExist()
        // Whoever clears the paper knows how it works.
        compose.runOnIdle { journey.document.clear() }
        compose.onNodeWithTag("journey_finger").assertDoesNotExist()
    }

    @Test
    fun leavingFingerKeepsTheLine() {
        // The first line starts on the finger, which goes away under it.
        newPaper(roundId = 20)
        val paper = compose.onNodeWithTag("journey_paper")
        paper.performTouchInput { down(center) }
        repeat(LINE_STEPS) {
            paper.performTouchInput { moveBy(Offset(x = 2f, y = 1f), delayMillis = 50) }
            compose.waitForIdle()
        }
        paper.performTouchInput { up() }
        compose.runOnIdle {
            val stroke = journey.document.snapshot().strokes.single()
            assertEquals(LINE_STEPS + 1, stroke.points.size)
        }
    }

    private fun newPaper(roundId: Long) = compose.runOnIdle {
        journey.document.reset()
        journey.state = drawingState { it.copy(round = it.round.copy(roundId = roundId)) }
        look = StageLook(PHONE)
    }

    @Test
    fun robotTalksWithThePlayer() {
        compose.runOnIdle { journey.document.draw(house) }
        val guesses = listOf(GuessAttempt("hockey_puck", .07f, 3_000))
        change { it.copy(round = it.round.copy(guessHistory = guesses)) }
        assertRobotSays(look.text(R.string.campaign_guess_question, "Hockey puck"))
        assertRobotSays(R.string.campaign_guess_wrong)
        // While it looks again, there is nothing to press.
        change { it.copy(round = it.round.copy(guessHistory = guesses), isChecking = true) }
        assertRobotSays(R.string.campaign_checking)
        compose.onNodeWithTag("journey_done").assertIsNotEnabled()
        // Its guesses with their percentages are one tap away.
        compose.onNodeWithTag("robot_line").performClick()
        compose.onNodeWithText("7%", substring = true).assertIsDisplayed()
    }

    @Test
    fun helpOffersThreeWays() {
        compose.runOnIdle { journey.state = drawingState(easy) { it.copy(isHelpShown = true, isStuck = true) } }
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
        compose.onNodeWithTag("journey_keep_drawing").performClick()
        compose.onNodeWithTag("journey_place_it").performClick()
        change { it.copy(guessedStrokes = house.size) }
        compose.onNodeWithTag("journey_clear").assertDoesNotExist()
        compose.onNodeWithTag("journey_undo").assertIsNotEnabled()
        compose.onNodeWithTag("journey_done").assertDoesNotExist()
        compose.onNodeWithTag("journey_place_it").assertIsDisplayed().performClick()
        compose.runOnIdle { journey.document.draw(listOf(listOf(700f to 700f, 800f to 800f))) }
        compose.onNodeWithTag("journey_undo").assertIsEnabled()
        assertEquals(listOf("keepDrawing", "placeDrawing", "placeDrawing"), journey.calls)
    }

    @Test
    fun wrongGuessShowsOverThePaper() {
        show(StageLook(PHONE))
        compose.runOnIdle { journey.document.draw(house) }
        val panels = listOf("journey_header_panel", "journey_tools_panel")
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            val guesses = listOf(GuessAttempt("hockey_puck", .07f, 3_000))
            journey.state = drawingState { attempt ->
                attempt.copy(round = attempt.round.copy(guessHistory = guesses, guessAttempts = 1))
            }
        }
        compose.mainClock.advanceTimeBy(FLASH_IN_MS)
        compose.onNodeWithTag("wrong_guess_label").assertIsDisplayed().assertTextEquals("Hockey puck")
        val flash = compose.onNodeWithTag("wrong_guess_overlay").fetchSemanticsNode().boundsInRoot
        panels.forEach { tag ->
            val panel = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertFalse("The guess covers $tag", flash.overlaps(panel))
        }
        compose.mainClock.advanceTimeBy(FLASH_OUT_MS)
        compose.onNodeWithTag("wrong_guess_overlay").assertDoesNotExist()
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
            compose.runOnIdle { journey.state = sceneState() }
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
        // The robot needs more room to celebrate than for its questions.
        change { it.copy(guessedStrokes = 1, isSuccessShown = true) }
        val grown = toolsTop()
        assertTrue("The panel must reach the line, but went from $calm to $grown", grown < calm - 2 * EDGE)
        assertTrue(hasInkAbove(grown))
    }

    private fun toolsTop() = compose.onNodeWithTag("journey_tools_panel").fetchSemanticsNode().boundsInRoot.top

    // Looks between the middle of the paper and the panel that starts at [bottom].
    private fun hasInkAbove(bottom: Float): Boolean {
        val picture = compose.onNodeWithTag("journey_paper").captureToImage().toPixelMap()
        return (picture.height / 2 until bottom.toInt()).any { y ->
            (0 until picture.width).any { x -> picture[x, y].isInk() }
        }
    }

    @Test
    fun emptiedPaperIsLikeNew() {
        show(StageLook(PHONE_LANDSCAPE))
        val paper = compose.onNodeWithTag("journey_paper")
        paper.performTouchInput { click(center) }
        // This line reaches behind the panel, so the paper comes back smaller.
        compose.runOnIdle { journey.document.draw(listOf(listOf(-500f to 100f, 1500f to 900f))) }
        compose.runOnIdle { journey.state = sceneState() }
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

    private fun show(next: StageLook) {
        compose.runOnIdle {
            journey.document.reset()
            journey.state = drawingState()
            look = next
        }
        compose.waitForIdle()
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
        change { it.copy(guessedStrokes = house.size, isSuccessShown = false) }
        compose.runOnIdle { journey.document.draw(house) }
        assertRobotSays(look.text(R.string.campaign_guessed, "Pumpkin"))
    }

    private fun assertRobotSays(id: Int) = assertRobotSays(look.text(id))

    // The bubble shows only a sign or a word, and screen readers hear the whole sentence.
    private fun assertRobotSays(text: String) {
        val spoken = hasContentDescription(text, substring = true)
        compose.onNode(spoken and (hasTestTag("robot_words") or hasTestTag("robot_line"))).assertIsDisplayed()
    }

    @Test
    fun demoTakesNoDrawing() {
        compose.runOnIdle { journey.document.draw(house) }
        change { it.copy(isHelpShown = true) }
        compose.onNodeWithTag("journey_help_use").assertIsEnabled()
        compose.runOnIdle { journey.state = journey.state.copy(isDemo = true) }
        compose.onNodeWithTag("journey_help_use").assertIsNotEnabled()
    }

    // The bounds of all panels for each thing the robot can show. Its bubbles have to stay inside a panel.
    private fun panelsByState(): Map<String, List<Rect>> {
        val shown: Map<String, (CampaignAttempt) -> CampaignAttempt> =
            mapOf(
                "tools" to { it },
                "help" to { it.copy(isHelpShown = true, isStuck = true) },
                "checking" to { it.copy(isChecking = true) },
                "finishing" to { it.copy(guessedStrokes = 3) },
                "time up" to { it.copy(isTimeUp = true, isTimeUpShown = true) },
            )
        val bubbles = mapOf("help" to "journey_help_bubble")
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

// The golden light of a success tints the paper and, hardly visible, its lines.
private fun Color.isInk() =
    listOf(red to Ink.red, green to Ink.green, blue to Ink.blue).all { (found, ink) -> abs(found - ink) < .05f }

// Far enough from the edge for the whole brush.
private const val EDGE = 40f
private const val STEP = 20f

// Longer than the hint takes to go away.
private const val LINE_STEPS = 30

// The guess stays for about two seconds.
private const val FLASH_IN_MS = 400L
private const val FLASH_OUT_MS = 2_500L
