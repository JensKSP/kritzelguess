/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * Which of a dialog's buttons has a keyboard's focus. A dialog that changes its layout with the window's height may
 * compose its buttons anew, and then the button that had the focus takes it back.
 */
internal class DialogButtonFocus {
    var focused: Int? = null
}

internal val LocalDialogButtonFocus = staticCompositionLocalOf<DialogButtonFocus?> { null }

/** A dialog's [buttons], which take back a keyboard's focus when they are composed anew. */
internal fun DialogButtonFocus.keeping(buttons: (@Composable () -> Unit)?): (@Composable () -> Unit)? =
    buttons?.let { draw ->
        @Composable { CompositionLocalProvider(LocalDialogButtonFocus provides this, content = draw) }
    }

/** The focus of the dialog button at [index], one of its row or column, or null outside a dialog. */
@Composable
internal fun rememberButtonFocus(index: Int): ButtonFocus? {
    val keeper = LocalDialogButtonFocus.current ?: return null
    val focus = remember(keeper, index) { ButtonFocus(keeper, index) }
    // Read as the new button is composed, while the one it replaces still has the focus.
    val isRegaining = remember(focus) { keeper.focused == index }
    LaunchedEffect(focus) { if (isRegaining) focus.requester.requestFocus() }
    return focus
}

/** One of a dialog's buttons, which notes when it has a keyboard's focus. */
internal class ButtonFocus(private val keeper: DialogButtonFocus, private val index: Int) {
    val requester = FocusRequester()

    fun onChanged(state: FocusState) {
        when {
            state.isFocused -> keeper.focused = index
            keeper.focused == index -> keeper.focused = null
        }
    }
}

/** Lets a dialog's button take back a keyboard's focus as the dialog composes its buttons anew. */
internal fun Modifier.keptFocus(focus: ButtonFocus?): Modifier =
    if (focus == null) this else focusRequester(focus.requester).onFocusChanged(focus::onChanged)
