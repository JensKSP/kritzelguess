/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Keyboard shortcuts for keys that nothing focused on screen used, such as Ctrl+Z while drawing. The activity offers
 * every unused key here; the newest screen's handler is asked first. Nothing needs focus, so shortcuts work right after
 * a mouse click on the canvas and screen readers see no extra focusable area.
 */
internal class KeyShortcuts {
    private val handlers = mutableListOf<(KeyEvent) -> Boolean>()

    fun handle(event: KeyEvent): Boolean = handlers.asReversed().any { it(event) }

    fun add(handler: (KeyEvent) -> Boolean) {
        handlers += handler
    }

    fun remove(handler: (KeyEvent) -> Boolean) {
        handlers -= handler
    }
}

internal val LocalKeyShortcuts = staticCompositionLocalOf { KeyShortcuts() }

/** Registers [handler] while this composable is on screen. */
@Composable
internal fun KeyShortcutEffect(handler: (KeyEvent) -> Boolean) {
    val shortcuts = LocalKeyShortcuts.current
    val current by rememberUpdatedState(handler)
    DisposableEffect(shortcuts) {
        val entry: (KeyEvent) -> Boolean = { current(it) }
        shortcuts.add(entry)
        onDispose { shortcuts.remove(entry) }
    }
}

/**
 * Ctrl+Z (Cmd+Z) undoes and Delete clears the drawing, only without other modifiers: Ctrl+Shift+Z means Redo elsewhere,
 * and the drawing has no redo, so it must not remove another stroke. Enter and Space never get here: the view uses them
 * for clicks, so the Ready card focuses Start for keyboard players instead.
 */
internal fun drawingShortcut(event: KeyEvent, presentation: GamePresentation): Boolean {
    if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return false
    val viewModel = presentation.viewModel
    val action: (() -> Unit)? =
        when {
            event.keyCode == KeyEvent.KEYCODE_Z && event.hasModifiers(KeyEvent.META_CTRL_ON) -> viewModel::undo
            event.keyCode == KeyEvent.KEYCODE_Z && event.hasModifiers(KeyEvent.META_META_ON) -> viewModel::undo
            event.keyCode == KeyEvent.KEYCODE_FORWARD_DEL && event.hasNoModifiers() -> viewModel::clear
            else -> null
        }
    action?.invoke()
    return action != null
}
