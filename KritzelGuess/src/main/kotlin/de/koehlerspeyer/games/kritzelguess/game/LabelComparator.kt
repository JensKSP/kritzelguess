/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import java.text.Collator
import java.util.Locale

/** Locale-aware comparison backed by Android's ICU implementation at runtime. */
internal object LabelComparator {
    fun equivalent(first: String, second: String): Boolean {
        val left = comparableText(first)
        val right = comparableText(second)
        if (left.isEmpty() || right.isEmpty()) return false
        val collator =
            Collator.getInstance(Locale.ENGLISH).apply {
                strength = Collator.PRIMARY
                decomposition = Collator.CANONICAL_DECOMPOSITION
            }
        return collator.compare(left, right) == 0
    }

    private fun comparableText(value: String): String = value.filter(Char::isLetterOrDigit)
}
