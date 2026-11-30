/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.turbodoodle.game.ui.TurboDoodleApp
import com.turbodoodle.game.ui.theme.TurboDoodleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        setContent {
            TurboDoodleTheme {
                TurboDoodleApp(androidx.lifecycle.viewmodel.compose.viewModel(factory = container.viewModelFactory))
            }
        }
    }
}
