/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.data.LocalGameSessionRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.LocalGameStatsObserver
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory
import kotlinx.coroutines.launch

internal class AppContainer(context: Context, val config: GameConfig = GameConfig(sampleIntervalMs = 500)) {
    private val engine = ClassifierFactory(context.assets)
    private val playerStats = PlayerStatsRecorder(PlayerStatsRepository(context.applicationContext))
    val viewModelFactory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GameViewModel(
                        config = config,
                        clock = MonotonicClock { SystemClock.elapsedRealtime() },
                        createEngine = engine::create,
                        sessionStore = LocalGameSessionRepository(context.applicationContext),
                        collectDrawing = DrawingCollectionRepository(context.applicationContext)::record,
                    )
                    .apply { restorePlayDefaults(PlayPreferences(context).load()) }
                    .also(::recordPlayerStats) as T
        }

    // Nearby matches record through MultiplayerViewModel; local games are observed here.
    private fun recordPlayerStats(game: GameViewModel) {
        val observer = LocalGameStatsObserver(record = { playerStats.record(it) }, exclude = playerStats::exclude)
        game.viewModelScope.launch { game.state.collect(observer::observe) }
    }
}
