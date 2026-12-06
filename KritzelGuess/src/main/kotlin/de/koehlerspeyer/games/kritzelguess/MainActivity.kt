/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import de.koehlerspeyer.games.kritzelguess.ui.KritzelGuessApp
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme

/** Android entry point that hosts the game and its Compose theme. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        setContent {
            KritzelGuessTheme {
                KritzelGuessApp(viewModel(factory = container.viewModelFactory))
            }
        }
    }
}
