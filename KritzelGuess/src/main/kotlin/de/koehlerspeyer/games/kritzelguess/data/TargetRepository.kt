/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import kotlin.random.Random

internal class TargetRepository(private val labels: List<String>, private val random: Random = Random.Default) {
    private val bag = mutableListOf<String>()
    private var last: String? = null

    init {
        require(labels.isNotEmpty()) { "At least one classifier label is required" }
        require(labels.all { it.isNotBlank() } && labels.distinct().size == labels.size)
    }

    fun nextTarget(previous: String? = last): String {
        if (bag.isEmpty()) bag.addAll(labels.shuffled(random))
        if (labels.size > 1 && bag.first() == previous) {
            val other = bag.indexOfFirst { it != previous }
            if (other >= 0) {
                val first = bag[0]
                bag[0] = bag[other]
                bag[other] = first
            }
        }
        return bag.removeAt(0).also { last = it }
    }
}
