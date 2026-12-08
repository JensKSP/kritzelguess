/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

/**
 * The code refers to players and lobbies by ID only. Names are for people, so a name that is already taken gets the
 * lowest free number: "Mia", "Mia (2)", "Mia (3)".
 */
internal object LobbyNames {
    private const val FIRST_NUMBER = 2

    /** The host's roster name for a joining or renamed player; it still fits the roster's name limits. */
    fun forRoster(name: String, taken: Collection<String>): String =
        if (name !in taken) {
            name
        } else {
            numbers().map { number -> rosterCandidate(name, number) }.first { it !in taken }
        }

    /** Labels for a list shown together, e.g. nearby lobbies; the first of each name stays unnumbered. */
    fun numbered(names: List<String>): List<String> {
        val used = mutableSetOf<String>()
        return names.map { name ->
            val label = if (name !in used) name else numbers().map { "$name ($it)" }.first { it !in used }
            label.also { used += it }
        }
    }

    private fun numbers() = generateSequence(FIRST_NUMBER) { it + 1 }

    private fun rosterCandidate(name: String, number: Int): String {
        val suffix = " ($number)"
        // Shorten the name, never the number, so the result passes the roster check on every device.
        val base =
            LobbyWire.safeName(
                    value = name,
                    maxBytes = NearbyLimits.NAME_BYTES - suffix.length,
                    maxCharacters = NearbyLimits.NICKNAME_CHARACTERS - suffix.length,
                )
                .trimEnd()
        return base + suffix
    }
}
