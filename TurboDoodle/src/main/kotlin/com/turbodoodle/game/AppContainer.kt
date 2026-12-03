/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.turbodoodle.game.game.GameConfig
import com.turbodoodle.game.game.GameViewModel
import com.turbodoodle.game.game.MonotonicClock
import com.turbodoodle.game.ml.ClassifierFactory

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
