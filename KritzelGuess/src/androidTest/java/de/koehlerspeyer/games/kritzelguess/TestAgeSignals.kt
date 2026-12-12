/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.AgeCheckDecision
import de.koehlerspeyer.games.kritzelguess.data.AgeChecker
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ui.KritzelGuessApp
import de.koehlerspeyer.games.kritzelguess.ui.LocalAgeChecker
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme

/** Keep the real game and inference while making opt-in UI scenarios independent of Google accounts. */
internal fun MainActivity.useTestAgeChecker(captureGame: GameViewModel? = null) {
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        val game =
            captureGame
                ?: ViewModelProvider(this, AppContainer(applicationContext).viewModelFactory)[GameViewModel::class.java]
        setContent {
            CompositionLocalProvider(LocalAgeChecker provides AgeChecker { _, _ -> AgeCheckDecision.ALLOWED }) {
                KritzelGuessTheme { KritzelGuessApp(game) }
            }
        }
    }
}
