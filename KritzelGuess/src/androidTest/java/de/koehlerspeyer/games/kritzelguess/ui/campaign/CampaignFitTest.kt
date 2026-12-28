/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import de.koehlerspeyer.games.kritzelguess.game.GuessAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.game.campaign.withUnfinished
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.isCut
import de.koehlerspeyer.games.kritzelguess.ui.textLayouts
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Every screen of the journey fits a Galaxy S25, and large text keeps every button within reach. */
class CampaignFitTest {
    @get:Rule val compose = createComposeRule()

    private val journey = FakeJourney()
    private var case by mutableStateOf(FitCase(JourneyFit.MAP_FIRST, StageLook()))

    @Test
    fun phoneShowsEverythingAtOnce() =
        check(StageLook(PHONE), StageLook(PHONE_LANDSCAPE)) { problemsWithoutScrolling() }

    @Test
    fun tabletShowsEverythingAtOnce() =
        check(StageLook(TABLET), StageLook(DpSize(width = 600.dp, height = 720.dp))) { problemsWithoutScrolling() }

    @Test
    fun largeTextKeepsEveryButton() =
        check(
            StageLook(PHONE, fontScale = 1.5f),
            StageLook(PHONE, fontScale = 2f),
            StageLook(PHONE_LANDSCAPE, fontScale = 2f),
            StageLook(DpSize(width = 320.dp, height = 520.dp), fontScale = 1.3f),
            // Half of a split screen.
            StageLook(DpSize(width = 360.dp, height = 440.dp)),
            // Wider than tall, but without room for a panel at the side.
            StageLook(DpSize(width = 320.dp, height = 280.dp)),
            StageLook(DpSize(width = 520.dp, height = 320.dp)),
        ) {
            problemsWithScrolling()
        }

    private fun check(vararg looks: StageLook, problems: () -> List<String>) {
        compose.setContent { key(case) { JourneyStage(journey, case.look) } }
        val cases = looks.flatMap { look ->
            listOf("en", "de", "ja").flatMap { locale ->
                JourneyFit.entries.map { FitCase(it, look.copy(locale = locale)) }
            }
        }
        val found = cases.flatMap { next ->
            compose.runOnIdle {
                journey.document.reset()
                if (next.screen !in blankPapers) journey.document.draw(house)
                journey.state = next.screen.state
                case = next
            }
            compose.waitForIdle()
            problems().map { "$next: $it" }
        }
        assertTrue(found.joinToString(separator = "\n", prefix = "\n"), found.isEmpty())
    }

    // Upright nothing scrolls. On its side a phone may scroll to what the picture shows as well, but not to a button.
    private fun problemsWithoutScrolling(): List<String> {
        val axis = SemanticsProperties.VerticalScrollAxisRange
        val ranges = compose.onAllNodes(SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNodes()
        val scrolls = ranges.map { it.config[axis].maxValue() }.filter { it > 0f && case.look.size != PHONE_LANDSCAPE }
        val hidden = case.screen.buttons.filterNot { isThere(it) && isDisplayed(it) }
        return scrolls.map { "scrolls by $it px" } + hidden.map { "$it is hidden" } + cutTexts() + smallTargets()
    }

    private fun problemsWithScrolling(): List<String> {
        val unreachable = case.screen.buttons.filterNot { isThere(it) && isReached(it) }
        return unreachable.map { "$it cannot be reached" } + squeezedTexts() + smallTargets()
    }

    private fun isThere(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun isReached(tag: String): Boolean {
        val scrolled = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
        // Only the nearest container scrolls. A row of cards that scrolls sideways has to come into view first.
        val row = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)
        listOf(row and hasAnyDescendant(hasTestTag(tag)), hasTestTag(tag)).forEach { part ->
            val isInScroll = compose.onAllNodes(part and scrolled).fetchSemanticsNodes().isNotEmpty()
            if (isInScroll) compose.onNode(part and scrolled).performScrollTo()
        }
        return isDisplayed(tag)
    }

    private fun isDisplayed(tag: String) = compose.onNodeWithTag(tag).isDisplayed()

    // A column of single letters, where a text got next to no width.
    private fun squeezedTexts(): List<String> {
        val texts = compose.textLayouts().filter { it.lineCount > 2 }
        val squeezed = texts.filter { it.layoutInput.text.length < SHORTEST_LINE * it.lineCount }
        return squeezed.map { "${it.layoutInput.text} is squeezed into ${it.lineCount} lines" }
    }

    private fun cutTexts() = compose.textLayouts().filter { it.isCut() }.map { "${it.layoutInput.text} is cut off" }

    // A finger needs 48 dp. What scrolled to the side keeps its size, so the size counts and not the visible part.
    private fun smallTargets(): List<String> =
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
            val (width, height) = with(node.layoutInfo.density) { node.size.toSize().toDpSize() }
            "${node.name} is only $width x $height".takeIf { minOf(a = width, b = height) < SMALLEST_TARGET }
        }
}

private val SemanticsNode.name
    get() = config.getOrNull(SemanticsProperties.TestTag) ?: "A button without a tag"

// 48 dp, less what rounding to whole pixels can take away.
private val SMALLEST_TARGET = 47.5.dp

// In letters, on average.
private const val SHORTEST_LINE = 2

private data class FitCase(val screen: JourneyFit, val look: StageLook) {
    override fun toString() = "$screen ${look.size} ${look.locale} x${look.fontScale}"
}

private val choice = listOf("journey_level_1", "journey_level_2", "journey_level_3", "journey_start")
private val prompts = farm.places.map { "journey_place_${it.id}" }

private enum class JourneyFit(val state: CampaignUiState, val buttons: List<String>) {
    MAP_FIRST(
        mapState(),
        listOf("journey_back", "journey_stop_farm", "journey_continue"),
    ),
    MAP_LATER(mapState(farmProgress(finished = 4)), listOf("journey_continue", "journey_stop_farm")),
    MAP_FINISHED(mapState(farmProgress(farm.places.size)), listOf("journey_continue", "journey_stop_farm")),
    SCENE_FIRST(sceneState(), prompts),
    SCENE_LATER(leftEarly(), prompts),
    SCENE_FINISHED(sceneState(farmProgress(farm.places.size)), prompts),
    SCENE_HAPPY(sceneState(farmWithEveryStar()), prompts),
    SCENE_VILLAGE(half("village"), places("village")),
    SCENE_CLOTHES(half("clothes"), places("clothes")),
    SCENE_FOREST(half("forest"), places("forest")),
    SCENE_LAKE(half("lake"), places("lake")),
    SCENE_CASTLE(half("castle"), places("castle")),
    SCENE_FOUND(found("village"), places("village")),
    SCENE_LOADING(sceneState(engine = CampaignEngine.Loading), listOf("journey_back", "journey_engine_notice")),
    SCENE_UNAVAILABLE(
        sceneState(farmProgress(finished = 2), CampaignEngine.Unavailable),
        listOf("journey_back", "journey_engine_retry"),
    ),
    SCENE_LANDED(landedState(finished = 5), prompts),
    PAPER_CHOOSING(choosing(DrawingDifficulty.MEDIUM), choice),
    PAPER_CHOOSING_LONG(choosing("village_blue_stall"), choice),
    PAPER_CHOOSING_WORDS(choosing("castle_gate"), choice),
    PAPER_EXTRA(extra(), listOf("journey_back", "journey_example_tile", "journey_undo")),
    PAPER_BLANK(drawingState(snail), listOf("journey_back", "journey_undo")),
    PAPER_BLANK_EASY(
        drawingState(snail.atLevel(DrawingDifficulty.EASY)),
        listOf("journey_back", "journey_example_tile", "journey_undo"),
    ),
    PAPER(drawingState(), listOf("journey_back", "journey_undo", "journey_clear", "journey_done")),
    PAPER_TIME_UP(
        paper { it.copy(isTimeUp = true, isTimeUpShown = true) },
        listOf("journey_time_keep", "journey_time_again", "journey_example_tile"),
    ),
    PAPER_LONG_WORD(drawingState(farm.places.last()), listOf("journey_done")),
    PAPER_GUESS(paper { it.copy(round = it.round.copy(guessHistory = longGuess)) }, listOf("journey_done")),
    PAPER_CHECKING(
        paper { it.copy(round = it.round.copy(guessHistory = longGuess), isChecking = true) },
        listOf("journey_undo"),
    ),
    PAPER_HELP(
        paper { it.copy(isHelpShown = true, isStuck = true) },
        listOf("journey_help_keep", "journey_help_use"),
    ),
    PAPER_HELP_EASY(
        drawingState(farm.places.last().atLevel(DrawingDifficulty.EASY)) {
            it.copy(isHelpShown = true, isStuck = true)
        },
        listOf("journey_help_keep", "journey_help_example", "journey_help_use"),
    ),
    PAPER_SUCCESS(
        paper { it.copy(guessedStrokes = 3, isSuccessShown = true) },
        listOf("journey_keep_drawing", "journey_place_it"),
    ),
    PAPER_FINISHING(paper { it.copy(guessedStrokes = 3) }, listOf("journey_undo", "journey_place_it")),
    PAPER_FAILED(
        drawingState().copy(save = CampaignSave.Failed),
        listOf("journey_save_retry", "journey_save_cancel"),
    ),
    CELEBRATION(celebrationState(), listOf("journey_keep_here", "journey_to_map")),
}

// These show the choice or the finger, so nothing is drawn on them. The set comes after the screens, whose states are
// created together with this file.
private val blankPapers by lazy {
    setOf(
        JourneyFit.PAPER_BLANK,
        JourneyFit.PAPER_BLANK_EASY,
        JourneyFit.PAPER_CHOOSING,
        JourneyFit.PAPER_CHOOSING_LONG,
        JourneyFit.PAPER_CHOOSING_WORDS,
        JourneyFit.PAPER_EXTRA,
    )
}

private val longGuess = listOf(GuessAttempt("the_great_wall_of_china", .07f, 3_000))

private fun paper(change: (CampaignAttempt) -> CampaignAttempt) = drawingState(farm.places.last(), change = change)

// The chosen drawing has the longest name of the farm.
private fun choosing(level: DrawingDifficulty) =
    drawingState(farm.places.last().atLevel(level)) { it.copy(isChoosing = true) }

// The names there have several words, or one that is longer than any on the farm.
private fun choosing(placeId: String) =
    drawingState(checkNotNull(CampaignRoute.place(placeId)).atLevel(DrawingDifficulty.HARD)) {
        it.copy(isChoosing = true)
    }

private fun stop(id: String) = checkNotNull(CampaignRoute.stop(id))

// With the spot that hides the extra.
private fun places(stopId: String) = stop(stopId).everyPlace.map { "journey_place_${it.id}" }

// Stars and pencils at once.
private fun half(stopId: String) = stop(stopId).let { sceneState(progressAt(it, it.places.take(3)), stop = it) }

// With the hidden extra in the picture.
private fun found(stopId: String) = stop(stopId).let { sceneState(progressAt(it, it.everyPlace), stop = it) }

private fun extra() = drawingState(checkNotNull(farm.hidden)) { it.copy(isChoosing = true) }

// The robot's longest line: the player left the paper before it had guessed the drawing.
private fun leftEarly(): CampaignUiState {
    val place = farm.places[4]
    val sketch = UnfinishedDrawing(place.promptId, placedDrawing(place).strokes)
    return sceneState(farmProgress(finished = 4).withUnfinished(place, sketch))
}
