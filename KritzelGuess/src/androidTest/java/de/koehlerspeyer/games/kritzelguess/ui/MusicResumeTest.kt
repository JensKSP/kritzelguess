/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisEngine
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Music after the app pauses and resumes faster than Compose draws a frame. */
class MusicResumeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun resumeWithoutFrameKeepsMusic() {
        var music: GameMusicController? = null
        // The music effect closes the controller when the composition ends.
        @Suppress("MissingUseCall")
        val createMusic = { context: Context -> GameMusicController(context).also { music = it } }
        val owner = TestOwner()
        val store = ViewModelStore()
        // InferenceCoordinator closes this engine when the ViewModelStore is cleared.
        @Suppress("MissingUseCall")
        val engine =
            object : AnalysisEngine {
                override val info = ClassifierInfo(LabelCatalog.parse("cat"), false)

                override suspend fun analyze(request: AnalysisRequest) =
                    AnalysisResult(emptyList(), WritingDetection.Unavailable)

                override fun close() = Unit
            }
        lateinit var game: GameViewModel
        compose.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            game = GameViewModel(GameConfig(), MonotonicClock(SystemClock::elapsedRealtime), { _, _ -> engine })
            store.put("game", game)
        }
        try {
            // The app's order: the music effect observes the lifecycle before the game does.
            compose.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    val state by game.state.collectAsStateWithLifecycle()
                    rememberGameMusicEffect(
                        gameViewModel = game,
                        state = state,
                        isMusicEnabled = true,
                        createMusic = createMusic,
                    )
                    GameLifecycleEffect(game)
                }
            }
            // The controller and its player belong to the main thread.
            compose.waitUntil(LOAD_TIMEOUT_MS) { compose.runOnIdle { music?.isLoopPlaying == true } }
            // Both events arrive before Compose draws the paused game.
            compose.runOnIdle {
                owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
            compose.runOnIdle {
                assertEquals(R.raw.menu_music, music?.currentLoopResource)
                assertTrue(music?.isLoopPlaying == true)
            }
        } finally {
            compose.runOnIdle { store.clear() }
        }
    }

    private class TestOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 10_000L
    }
}
