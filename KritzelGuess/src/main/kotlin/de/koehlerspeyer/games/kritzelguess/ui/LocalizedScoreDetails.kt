/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R

private val SCORE_DETAILS = Regex("^(.*?) · ([0-9. /]+) s · ([0-9]+) game pts$")

/** Saved records stay language-neutral; render their known structured fields in the current locale. */
@Composable
internal fun localizedScoreDetails(details: String): String {
    val match = SCORE_DETAILS.matchEntire(details) ?: return details
    val (savedModels, times, points) = match.destructured
    val names =
        mapOf(
            "Easy" to stringResource(R.string.mode_easy),
            "Medium" to stringResource(R.string.mode_medium),
            "Difficult" to stringResource(R.string.mode_difficult),
        )
    val models = savedModels.split(" / ").joinToString(" / ") { names[it] ?: it }
    val format = secondsFormat()
    val localizedTimes = times.split(" / ").joinToString(" / ") { it.toDoubleOrNull()?.let(format::format) ?: it }
    return stringResource(R.string.score_details, models, localizedTimes, points.toInt())
}
