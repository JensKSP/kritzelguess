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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.koehlerspeyer.games.kritzelguess.data.CampaignRepository
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignScreen
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel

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
    JourneyMusicEffect(state.screen)
    CampaignRoute(state = state, document = journey.document, actions = journey, onHome = gameViewModel::home)
}

// Lives as long as the activity's game, whose engine it uses. The navigation host's own owner would end it with the
// page, before an unfinished drawing is saved.
@Composable
private fun rememberCampaignViewModel(gameViewModel: GameViewModel): CampaignViewModel {
    val activity = checkNotNull(LocalActivity.current as? ComponentActivity)
    val factory =
        remember(activity, gameViewModel) {
            val context = activity.applicationContext
            viewModelFactory {
                initializer {
                    CampaignViewModel(
                        recognizer = gameViewModel.recognizer,
                        requireEngine = gameViewModel::requireEngine,
                        store = CampaignRepository(context),
                        clock = MonotonicClock { SystemClock.elapsedRealtime() },
                        config = gameViewModel.config,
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
private const val PASSPORT = "passport"
private const val SCENE = "scene:"
private const val DRAWING = "drawing:"
private const val PREVIEW = "preview:"

private val CampaignScreen.savedName: String
    get() =
        when (this) {
            CampaignScreen.Map -> MAP
            CampaignScreen.Passport -> PASSPORT
            is CampaignScreen.Scene -> SCENE + stopId
            is CampaignScreen.Drawing -> DRAWING + placeId
            is CampaignScreen.Preview -> PREVIEW + placeId
        }

private fun campaignScreen(name: String): CampaignScreen? =
    when {
        name == MAP -> CampaignScreen.Map
        name == PASSPORT -> CampaignScreen.Passport
        name.startsWith(SCENE) -> CampaignScreen.Scene(name.removePrefix(SCENE))
        name.startsWith(DRAWING) -> CampaignScreen.Drawing(name.removePrefix(DRAWING))
        name.startsWith(PREVIEW) -> CampaignScreen.Preview(name.removePrefix(PREVIEW))
        else -> null
    }
