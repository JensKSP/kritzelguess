/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames

@Composable
internal fun rememberDoodleNames(): DoodleNames {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { DoodleNames(context) }
}

@Composable internal fun doodleName(label: String): String = rememberDoodleNames().displayName(label)
