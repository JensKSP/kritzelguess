/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import de.koehlerspeyer.games.kritzelguess.data.AppLanguage
import de.koehlerspeyer.games.kritzelguess.ui.KeyShortcuts
import de.koehlerspeyer.games.kritzelguess.ui.KritzelGuessApp
import de.koehlerspeyer.games.kritzelguess.ui.LocalKeyShortcuts
import de.koehlerspeyer.games.kritzelguess.ui.hideSystemBars
import de.koehlerspeyer.games.kritzelguess.ui.isDesktop
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme

private const val TABLET_MIN_WIDTH_DP = 600

/** Android entry point that hosts the game and its Compose theme. */
class MainActivity : ComponentActivity() {
    private var isPhone: Boolean? = null
    private val shortcuts = KeyShortcuts()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateOrientation(resources.configuration)
        // Compose keeps the camera and the keyboard clear, see gameInsets. The theme handles transparent bars before
        // Android 15.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val container = AppContainer(applicationContext)
        setContent {
            CompositionLocalProvider(LocalKeyShortcuts provides shortcuts) {
                KritzelGuessTheme { KritzelGuessApp(viewModel(factory = container.viewModelFactory)) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.hideSystemBars()
    }

    // Keys reach these only when nothing on screen used them.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        shortcuts.handle(event) || isEscapeBack(keyCode) || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!isEscapeBack(keyCode)) return super.onKeyUp(keyCode, event)
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    // Chromebook and PC keyboards use Esc where phones use Back. Home has nothing to go back to, so Esc never closes
    // the game by accident.
    private fun isEscapeBack(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_ESCAPE && onBackPressedDispatcher.hasEnabledCallbacks()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOrientation(newConfig)
    }

    private fun updateOrientation(configuration: Configuration) {
        // Phones stay upright; Chromebook and desktop windows can be resized narrow and must never be rotated.
        val isPortraitOnly = !isDesktop && configuration.smallestScreenWidthDp in 1 until TABLET_MIN_WIDTH_DP
        if (isPhone != isPortraitOnly) {
            isPhone = isPortraitOnly
            requestedOrientation =
                if (isPortraitOnly) {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
        }
    }
}
