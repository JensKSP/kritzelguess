/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.kritzelguess.game

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.kritzelguess.game.game.GameConfig
import com.kritzelguess.game.game.GameViewModel
import com.kritzelguess.game.game.MonotonicClock
import com.kritzelguess.game.ml.ClassifierFactory

internal class AppContainer(context: Context) {
    val config = GameConfig()
    private val classifierFactory = ClassifierFactory(context.applicationContext.assets)
    val viewModelFactory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GameViewModel(config, MonotonicClock { SystemClock.elapsedRealtime() }, classifierFactory::create) as T
        }
}
