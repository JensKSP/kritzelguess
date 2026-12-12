/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import de.koehlerspeyer.games.kritzelguess.data.LocalGameSessionRepository
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory

internal class AppContainer(context: Context, val config: GameConfig = GameConfig(sampleIntervalMs = 500)) {
    private val engine = ClassifierFactory(context.assets)
    val viewModelFactory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GameViewModel(
                    config = config,
                    clock = MonotonicClock { SystemClock.elapsedRealtime() },
                    createEngine = engine::create,
                    sessionStore = LocalGameSessionRepository(context.applicationContext),
                )
                    as T
        }
}
