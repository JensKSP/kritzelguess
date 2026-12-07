/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import de.koehlerspeyer.games.kritzelguess.R

/** Localized presentation only: classifier IDs and their output order are never translated. */
internal class DoodleNames(context: Context) {
    private val names =
        context.resources
            .getStringArray(R.array.doodle_ids)
            .zip(context.resources.getStringArray(R.array.doodle_names))
            .associate { (id, name) -> labelKey(id) to name }

    fun displayName(label: String): String =
        names[labelKey(label)] ?: label.replace(oldChar = '_', newChar = ' ').replaceFirstChar { it.titlecase() }
}

internal fun labelKey(label: String): String = label.lowercase().replace(oldChar = '_', newChar = ' ')
