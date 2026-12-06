/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.kritzelguess.game.drawing

internal data class DrawingCallbacks(
    val onBegin: (Float, Float) -> Unit,
    val onPoint: (Float, Float) -> Unit,
    val onFinish: () -> Unit,
)
