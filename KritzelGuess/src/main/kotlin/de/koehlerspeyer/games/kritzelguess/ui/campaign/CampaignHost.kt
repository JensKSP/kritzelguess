/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPreview
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute as Route
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacementOutcome
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing

/** Connects the picture journey to the app. */
@Composable
internal fun CampaignHost(gameViewModel: GameViewModel) {
    // Placeholder until the journey's view model is connected: nothing is saved and the robot never guesses.
    val journey = remember { InMemoryJourney() }
    CampaignRoute(
        state = journey.state,
        document = journey.document,
        actions = journey,
        onHome = gameViewModel::home,
    )
}

/** Enough of the rules to walk through every screen without a robot. */
@Suppress("TooManyFunctions") // It implements every button of the journey.
private class InMemoryJourney : CampaignActions {
    var state by mutableStateOf(CampaignUiState(isLoaded = true, engine = CampaignEngine.Ready))
        private set

    val document = DrawingDocument()
    private var rounds = 0L

    override fun openMap() = show(CampaignScreen.Map)

    override fun openPassport() = show(CampaignScreen.Passport)

    override fun openStop(stopId: String) {
        state = state.copy(progress = state.progress.copy(lastStopId = stopId))
        show(CampaignScreen.Scene(stopId))
    }

    override fun draw(placeId: String) {
        val place = Route.place(placeId) ?: return
        document.reset()
        state.progress.unfinished[placeId]?.strokes.orEmpty().forEach { stroke ->
            stroke.points.forEachIndexed { index, point ->
                if (index == 0) begin(x = point.x, y = point.y) else point(x = point.x, y = point.y)
            }
            document.finish()
        }
        rounds++
        val round =
            GameState(
                target = place.promptId,
                phase = GamePhase.Drawing,
                isPaused = false,
                isDemo = false,
                isPractice = true,
                roundId = rounds,
            )
        state = state.copy(attempt = CampaignAttempt(place, round), preview = null)
        show(CampaignScreen.Drawing(placeId))
    }

    override fun begin(x: Float, y: Float) {
        closeHelp()
        document.begin(x, y, 0)
    }

    override fun point(x: Float, y: Float) {
        document.append(x, y, 0)
    }

    override fun finish() = document.finish()

    override fun undo() {
        document.undo()
    }

    override fun clear() {
        document.clear()
    }

    override fun openHelp() = attempt { it.copy(isHelpShown = true) }

    override fun closeHelp() = attempt { it.copy(isHelpShown = false) }

    override fun showExample(isShown: Boolean) = attempt { it.copy(isExampleShown = isShown) }

    override fun useMyDrawing() {
        val place = state.attempt?.place ?: return
        val drawing = PlacedDrawing(place.promptId, document.snapshot().strokes, PlacementOutcome.Chosen)
        state = state.copy(preview = CampaignPreview(place, drawing))
        show(CampaignScreen.Preview(place.id))
    }

    override fun keepDrawing() = attempt { it.copy(isSuccessShown = false) }

    override fun seeInScene() = useMyDrawing()

    override fun placeDrawing() {
        val (place, drawing) = state.preview ?: return
        val stop = Route.stopOf(place)
        val before = state.progress
        val after =
            before.copy(placed = before.placed + (place.id to drawing), unfinished = before.unfinished - place.id)
        val isFinished = !before.isComplete(stop, place.stage) && after.isComplete(stop, place.stage)
        val next = Route.stops.getOrNull(Route.stops.indexOf(stop) + 1)?.takeIf { isFinished && !after.isOpen(it) }
        state =
            state.copy(
                progress = after.copy(openedStops = after.openedStops + setOfNotNull(next?.id)),
                attempt = null,
                preview = null,
                celebration = CampaignCelebration(stop, place.stage, next).takeIf { isFinished },
            )
        show(CampaignScreen.Scene(stop.id))
    }

    override fun drawAgain() {
        val place = state.preview?.place ?: return
        state = state.copy(progress = state.progress.run { copy(unfinished = unfinished - place.id) })
        draw(place.id)
    }

    override fun back(): Boolean {
        when (val screen = state.screen) {
            is CampaignScreen.Map -> return false
            is CampaignScreen.Passport,
            is CampaignScreen.Scene -> openMap()
            is CampaignScreen.Drawing -> leave(screen.placeId)
            is CampaignScreen.Preview -> leave(screen.placeId)
        }
        return true
    }

    override fun retrySave() = Unit

    override fun cancelSave() = Unit

    override fun retryEngine() = Unit

    override fun closeCelebration() {
        state = state.copy(celebration = null)
    }

    override fun clearJourney() {
        state = state.copy(progress = CampaignProgress())
    }

    private fun leave(placeId: String) {
        val place = Route.place(placeId) ?: return
        val strokes = document.snapshot().strokes
        if (strokes.isNotEmpty()) {
            val unfinished = state.progress.unfinished + (placeId to UnfinishedDrawing(place.promptId, strokes))
            state = state.copy(progress = state.progress.copy(unfinished = unfinished))
        }
        state = state.copy(attempt = null, preview = null)
        show(CampaignScreen.Scene(Route.stopOf(place).id))
    }

    private fun attempt(change: (CampaignAttempt) -> CampaignAttempt) {
        state = state.copy(attempt = state.attempt?.let(change))
    }

    private fun show(screen: CampaignScreen) {
        state = state.copy(screen = screen)
    }
}
