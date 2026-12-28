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
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.atLevel
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.game.campaign.withClock
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal val farm = CampaignRoute.farm

/** Another stop, with the same rules as the farm. */
internal val forest = checkNotNull(CampaignRoute.stop("forest"))
internal val snail = forest.places[1]

/** A journey whose state each test sets itself. It only writes down what the screens ask for. */
internal class FakeJourney : CampaignActions {
    var state by mutableStateOf(CampaignUiState(isLoaded = true, engine = CampaignEngine.Ready))
    val document = DrawingDocument()
    val calls = mutableListOf<String>()

    override fun openMap() = note("openMap")

    override fun openStop(stopId: String) = note("openStop $stopId")

    override fun draw(placeId: String) = note("draw $placeId")

    override fun chooseLevel(level: DrawingDifficulty) = note("chooseLevel $level")

    override fun startDrawing() = note("startDrawing")

    override fun begin(x: Float, y: Float) {
        document.begin(x, y, 0)
    }

    override fun point(x: Float, y: Float) {
        document.append(x, y, 0)
    }

    override fun finish() = document.finish()

    override fun undo() = note("undo")

    override fun clear() = note("clear")

    override fun toggleEraser() = note("toggleEraser")

    override fun finishDrawing() = note("finishDrawing")

    override fun closeHelp() = note("closeHelp")

    override fun showExample(isShown: Boolean) = note("showExample $isShown")

    override fun useMyDrawing() = note("useMyDrawing")

    override fun keepDrawing() = note("keepDrawing")

    override fun placeDrawing() = note("placeDrawing")

    override fun back(): Boolean {
        note("back")
        // Only the map has nothing before it.
        return state.screen != CampaignScreen.Map
    }

    override fun retrySave() = note("retrySave")

    override fun cancelSave() = note("cancelSave")

    override fun retryEngine() = note("retryEngine")

    override fun closeCelebration() = note("closeCelebration")

    private fun note(call: String) {
        calls += call
    }
}

/** A journey on which the first [finished] places of the farm are filled, each with two stars. */
internal fun farmProgress(finished: Int): CampaignProgress = farmProgress(farm.places.take(finished))

/** A journey with the drawings for [places] of the farm, all recognized. */
internal fun farmProgress(places: List<CampaignPlace>): CampaignProgress =
    CampaignProgress(
        placed = places.associate { it.id to placedDrawing(it) },
        openedStops = setOfNotNull("farm", "village".takeIf { places.containsAll(farm.places) }),
        lastStopId = "farm".takeIf { places.isNotEmpty() },
    )

/** The difficult drawing at every place of the farm: all the stars there are. */
internal fun farmWithEveryStar(): CampaignProgress =
    farmProgress(farm.places.map { it.atLevel(DrawingDifficulty.HARD) })

/** A journey that has reached [stop], with the drawings for [places] there, all recognized. */
internal fun progressAt(stop: CampaignStop, places: List<CampaignPlace> = emptyList()): CampaignProgress =
    CampaignProgress(
        placed = places.associate { it.id to placedDrawing(it) },
        openedStops = setOf(farm.id, stop.id),
        lastStopId = stop.id,
    )

internal fun placedDrawing(place: CampaignPlace) =
    PlacedDrawing(
        promptId = place.promptId,
        strokes = inkOf(house),
        outcome = PlacementOutcome.Guessed,
        stars = place.level.stars,
    )

internal fun mapState(progress: CampaignProgress = CampaignProgress()) =
    CampaignUiState(isLoaded = true, progress = progress, engine = CampaignEngine.Ready)

internal fun sceneState(
    progress: CampaignProgress = CampaignProgress(),
    engine: CampaignEngine = CampaignEngine.Ready,
    stop: CampaignStop = farm,
) = CampaignUiState(isLoaded = true, progress = progress, screen = CampaignScreen.Scene(stop.id), engine = engine)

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
        attempt = change(CampaignAttempt(place, practiceRound(place.promptId)).withClock(usedMs = 0)),
        engine = CampaignEngine.Ready,
    )

/** The farm right after the last of [finished] drawings has been put into it. */
internal fun landedState(finished: Int = 3) =
    sceneState(farmProgress(finished)).copy(landedPlaceId = farm.places[finished - 1].id)

/** The farm with its last picture in place, which opens the next stop. */
internal fun celebrationState() =
    sceneState(farmProgress(farm.places.size))
        .copy(celebration = CampaignCelebration(farm, opened = CampaignRoute.stops[1]))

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
