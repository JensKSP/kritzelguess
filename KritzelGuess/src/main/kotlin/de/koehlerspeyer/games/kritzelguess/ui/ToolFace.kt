/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.graphics.vector.ImageVector

/** What a tool shows. Without its [label] on it, screen readers still say it. */
internal data class ToolFace(val icon: ImageVector, val label: String, val isLabelShown: Boolean = true)
