/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Keep drawing immersive; an edge swipe temporarily reveals navigation without leaving the game. */
@Composable
internal fun ImmersiveGame() {
    val window = LocalActivity.current?.window ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(window, lifecycle) {
        val view = window.decorView
        val controller = WindowCompat.getInsetsController(window, view)
        val originalBehavior = controller.systemBarsBehavior
        val insets = ViewCompat.getRootWindowInsets(view)
        val status = WindowInsetsCompat.Type.statusBars()
        val navigation = WindowInsetsCompat.Type.navigationBars()
        val isStatusInitiallyVisible = insets?.isVisible(status) != false
        val isNavigationInitiallyVisible = insets?.isVisible(navigation) != false
        val hideBars = {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) hideBars() }
        lifecycle.addObserver(observer)
        hideBars()
        onDispose {
            lifecycle.removeObserver(observer)
            controller.systemBarsBehavior = originalBehavior
            if (isStatusInitiallyVisible) controller.show(status) else controller.hide(status)
            if (isNavigationInitiallyVisible) controller.show(navigation) else controller.hide(navigation)
        }
    }
}
