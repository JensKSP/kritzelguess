/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.koehlerspeyer.games.kritzelguess.data.CampaignRepository
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute as Route
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignSave
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.JourneyRecords
import de.koehlerspeyer.games.kritzelguess.game.campaign.lastOpenStop
import de.koehlerspeyer.games.kritzelguess.ui.HomeJourney
import de.koehlerspeyer.games.kritzelguess.ui.gameInsets

/** The picture journey with its own rules, paper and saved pictures, on the game's one recognition engine. */
@Composable
internal fun CampaignHost(gameViewModel: GameViewModel) {
    val journey = rememberCampaignViewModel(gameViewModel)
    val state by journey.state.collectAsStateWithLifecycle()
    // After Android recreates the process, the journey opens where the player left it.
    var restored by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(journey) { journey.open(restored?.let(::campaignScreen)) }
    LaunchedEffect(state.isLoaded, state.screen) { if (state.isLoaded) restored = state.screen.savedName }
    CampaignLifecycleEffect(journey)
    JourneyMusicEffect(state)
    JourneyCountdownEffect(state.attempt)
    CampaignRoute(
        state = state,
        document = journey.document,
        actions = journey,
        onHome = gameViewModel::home,
        insets = gameInsets(),
    )
}

/** Home [content] with the saved journey, which is read without starting the engine. */
@Composable
internal fun WithHomeJourney(
    gameViewModel: GameViewModel,
    onOpen: () -> Unit,
    content: @Composable (HomeJourney) -> Unit,
) {
    val journey = rememberCampaignViewModel(gameViewModel)
    val state by journey.state.collectAsStateWithLifecycle()
    LaunchedEffect(journey) { journey.load() }
    content(
        HomeJourney(onOpen = onOpen, progress = state.progress),
    )
    if (state.save == CampaignSave.Failed) SaveFailedDialog(journey)
}

/** The last open stop with the player's drawings in it, as a picture on Home's door to the journey. */
@Composable
internal fun JourneyDoorPicture(progress: CampaignProgress, modifier: Modifier = Modifier) {
    val stop = progress.lastOpenStop() ?: Route.stops.first()
    // Only what is drawn. The shapes of the missing pictures would be too small to make out here.
    val drawn =
        remember(stop, progress) { CampaignPicture(stop, progress).visiblePlaces().filter { it.strokes != null } }
    SceneWithPlaces(stop = stop, contents = drawn, modifier = modifier.clearAndSetSemantics {})
}

// Lives as long as the activity's game, whose engine it uses. The navigation host's own owner would end it with the
// page, before an unfinished drawing is saved.
@Composable
private fun rememberCampaignViewModel(gameViewModel: GameViewModel): CampaignViewModel {
    val activity = checkNotNull(LocalActivity.current as? ComponentActivity)
    val factory =
        remember(activity, gameViewModel) {
            val context = activity.applicationContext
            val records =
                JourneyRecords(
                    stats = PlayerStatsRecorder(PlayerStatsRepository(context)),
                    collect = DrawingCollectionRepository(context)::record,
                )
            viewModelFactory {
                initializer {
                    CampaignViewModel(
                        recognizer = gameViewModel.recognizer,
                        requireEngine = gameViewModel::requireEngine,
                        store = CampaignRepository(context),
                        clock = MonotonicClock { SystemClock.elapsedRealtime() },
                        config = gameViewModel.config,
                        onNews = records::update,
                    )
                }
            }
        }
    return viewModel(viewModelStoreOwner = activity, factory = factory)
}

// Saves an unfinished drawing when the app or the journey leaves the screen. A rotation keeps everything open.
@Composable
private fun CampaignLifecycleEffect(journey: CampaignViewModel) {
    val activity = LocalActivity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(journey, lifecycle) {
        fun update() = journey.setResumed(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, _ -> update() }
        lifecycle.addObserver(observer)
        update()
        onDispose {
            lifecycle.removeObserver(observer)
            journey.setResumed(false)
            if (activity?.isChangingConfigurations != true) journey.leave()
        }
    }
}

private const val MAP = "map"
private const val SCENE = "scene:"
private const val DRAWING = "drawing:"

private val CampaignScreen.savedName: String
    get() =
        when (this) {
            CampaignScreen.Map -> MAP
            is CampaignScreen.Scene -> SCENE + stopId
            is CampaignScreen.Drawing -> DRAWING + placeId
        }

private fun campaignScreen(name: String): CampaignScreen? =
    when {
        name == MAP -> CampaignScreen.Map
        name.startsWith(SCENE) -> CampaignScreen.Scene(name.removePrefix(SCENE))
        name.startsWith(DRAWING) -> CampaignScreen.Drawing(name.removePrefix(DRAWING))
        else -> null
    }
