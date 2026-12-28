/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.content.pm.PackageManager
import android.view.View
import android.view.WindowInsetsController
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.doOnAttach
import kotlinx.coroutines.delay

// The whole game stays in full screen, so nothing jumps on the way from one screen to the next.

/** A Chromebook or PC. The game runs in a window there, which keeps its title bar. */
internal val Context.isDesktop
    get() = packageManager.hasSystemFeature(PackageManager.FEATURE_PC)

/** Hides the system bars of the window that this view is in. A swipe from the edge shows them for a moment. */
internal fun View.hideSystemBars() {
    if (context.isDesktop) return
    doOnAttach { view ->
        view.windowInsetsController?.run {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(android.view.WindowInsets.Type.systemBars())
        }
    }
}

/**
 * What the game keeps clear: the camera and the keyboard. While Android opens the game, the system bars still show for
 * a moment. They take no room then, or everything would jump as they go. They only do where they stay, as in a split
 * screen.
 */
@Composable
internal fun gameInsets(): WindowInsets {
    val free = WindowInsets.displayCutout.union(WindowInsets.ime)
    return if (areBarsStaying()) free.union(WindowInsets.systemBars) else free
}

@Composable
private fun areBarsStaying(): Boolean {
    val activity = LocalActivity.current
    // A new configuration comes with every change to a window of its own.
    val isWindowed = key(LocalConfiguration.current) { activity?.run { isInMultiWindowMode || isDesktop } == true }
    val bars = WindowInsets.systemBars.asPaddingValues()
    val isShown = bars.calculateTopPadding() > 0.dp || bars.calculateBottomPadding() > 0.dp
    val isInFront = LocalWindowInfo.current.isWindowFocused
    var isStaying by remember { mutableStateOf(false) }
    LaunchedEffect(key1 = isShown, key2 = isInFront) {
        if (isShown && isInFront) delay(BARS_LEAVE_MS)
        if (isInFront) isStaying = isShown
    }
    return isWindowed || isStaying
}

/** Belongs into every window above the game. Android follows the window in front, so each one has to ask again. */
@Composable
internal fun KeepFullScreen() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.hideSystemBars()
        onDispose {}
    }
}

/** A dialog that leaves the game in full screen. */
@Composable
internal fun FullScreenDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        KeepFullScreen()
        content()
    }
}

// Much longer than Android takes to hide them.
private const val BARS_LEAVE_MS = 2_000L
