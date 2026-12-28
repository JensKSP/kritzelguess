/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SideBySideWidth = 500.dp

/** Things stand side by side only where each of them keeps a useful size. */
internal fun isSideBySide(width: Dp, height: Dp) = width > height && width >= SideBySideWidth
