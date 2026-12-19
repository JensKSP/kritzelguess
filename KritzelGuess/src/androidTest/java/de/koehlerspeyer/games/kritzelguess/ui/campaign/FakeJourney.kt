/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPreview
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.DAY_MS
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.placesIn
import de.koehlerspeyer.games.kritzelguess.game.campaign.withDaylight

internal val farm = CampaignRoute.farm

/** A journey whose state each test sets itself. It only writes down what the screens ask for. */
internal class FakeJourney : CampaignActions {
    var state by mutableStateOf(CampaignUiState(isLoaded = true, engine = CampaignEngine.Ready))
    val document = DrawingDocument()
    val calls = mutableListOf<String>()

    override fun openMap() = note("openMap")

    override fun openPassport() = note("openPassport")

    override fun openStop(stopId: String) = note("openStop $stopId")

    override fun draw(placeId: String) = note("draw $placeId")

    override fun begin(x: Float, y: Float) {
        document.begin(x, y, 0)
    }

    override fun point(x: Float, y: Float) {
        document.append(x, y, 0)
    }

    override fun finish() = document.finish()

    override fun undo() = note("undo")

    override fun clear() = note("clear")

    override fun openHelp() = note("openHelp")

    override fun closeHelp() = note("closeHelp")

    override fun showExample(isShown: Boolean) = note("showExample $isShown")

    override fun useMyDrawing() = note("useMyDrawing")

    override fun keepDrawing() = note("keepDrawing")

    override fun seeInScene() = note("seeInScene")

    override fun placeDrawing() = note("placeDrawing")

    override fun drawAgain() = note("drawAgain")

    override fun startNewDay() = note("startNewDay")

    override fun back(): Boolean {
        note("back")
        // Only the map has nothing before it.
        return state.screen != CampaignScreen.Map
    }

    override fun retrySave() = note("retrySave")

    override fun cancelSave() = note("cancelSave")

    override fun retryEngine() = note("retryEngine")

    override fun closeCelebration() = note("closeCelebration")

    override fun clearJourney() = note("clearJourney")

    private fun note(call: String) {
        calls += call
    }
}

/** A journey on which the first [finished] places of the farm are filled, each with two stars. */
internal fun farmProgress(finished: Int): CampaignProgress {
    val isStampEarned = finished >= farm.placesIn(CampaignStage.Discover).size
    return CampaignProgress(
        placed = farm.places.take(finished).associate { it.id to placedDrawing(it) },
        openedStops = setOfNotNull("farm", "village".takeIf { isStampEarned }),
        lastStopId = "farm".takeIf { finished > 0 },
    )
}

internal fun placedDrawing(place: CampaignPlace) =
    PlacedDrawing(
        promptId = place.promptId,
        strokes = inkOf(house),
        outcome = PlacementOutcome.Guessed,
        stars = 2,
    )

internal fun mapState(progress: CampaignProgress = CampaignProgress()) =
    CampaignUiState(isLoaded = true, progress = progress, engine = CampaignEngine.Ready)

internal fun sceneState(
    progress: CampaignProgress = CampaignProgress(),
    engine: CampaignEngine = CampaignEngine.Ready,
) = CampaignUiState(isLoaded = true, progress = progress, screen = CampaignScreen.Scene("farm"), engine = engine)

/** The paper for [place]. [change] sets what the robot shows. */
internal fun drawingState(
    place: CampaignPlace = farm.places.first(),
    progress: CampaignProgress = CampaignProgress(),
    change: (CampaignAttempt) -> CampaignAttempt = { it },
) =
    CampaignUiState(
        isLoaded = true,
        progress = progress,
        screen = CampaignScreen.Drawing(place.id),
        attempt = change(CampaignAttempt(place, practiceRound(place.promptId))),
        engine = CampaignEngine.Ready,
    )

internal fun previewState(finished: Int = 2): CampaignUiState {
    val place = farm.places[finished]
    return CampaignUiState(
        isLoaded = true,
        progress = farmProgress(finished),
        screen = CampaignScreen.Preview(place.id),
        preview = CampaignPreview(place, placedDrawing(place)),
        engine = CampaignEngine.Ready,
    )
}

internal fun celebrationState(stage: CampaignStage): CampaignUiState {
    val finished = farm.places.count { it.stage <= stage }
    val village = CampaignRoute.stops[1].takeIf { stage == CampaignStage.Discover }
    return sceneState(farmProgress(finished)).copy(celebration = CampaignCelebration(farm, stage, village))
}

/** Two drawings with all their stars open the next stop before the stage is finished. */
internal fun openedWayState(): CampaignUiState {
    val placed = farm.places.take(2).associate { it.id to placedDrawing(it).copy(stars = MAX_STARS) }
    val progress = farmProgress(finished = 2).copy(placed = placed, openedStops = setOf("farm", "village"))
    return sceneState(progress).copy(celebration = CampaignCelebration(farm, stage = null, CampaignRoute.stops[1]))
}

/** The farm once the sun has set. */
internal fun nightState(finished: Int = 1) = sceneState(farmProgress(finished).withDaylight(farm, DAY_MS))

internal fun practiceRound(target: String) =
    GameState(
        target = target,
        phase = GamePhase.Drawing,
        isPaused = false,
        isDemo = false,
        isPractice = true,
        roundId = 1,
    )

/** Draws [lines] on the paper, as a finger would. */
internal fun DrawingDocument.draw(lines: List<List<Pair<Float, Float>>>) = lines.forEach { line ->
    line.forEachIndexed { index, (x, y) -> if (index == 0) begin(x, y, 0) else append(x, y, 0) }
    finish()
}

private fun inkOf(lines: List<List<Pair<Float, Float>>>) = lines.map { line ->
    Stroke(line.map { (x, y) -> StrokePoint(x = x, y = y, timestampMs = 0) }, width = 24f)
}

/** A house with a roof and a door, recognizable in screenshots. */
internal val house =
    listOf(
        listOf(150f to 450f, 150f to 800f, 600f to 800f, 600f to 450f, 150f to 450f),
        listOf(100f to 460f, 375f to 220f, 650f to 460f),
        listOf(330f to 800f, 330f to 620f, 430f to 620f, 430f to 800f),
    )
