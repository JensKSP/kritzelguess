/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

/**
 * Every nearby player wears a Bavarian symbol with their initial, and no two players in a lobby share one. The order is
 * the order of hand-out: the first player gets the hat, the next free symbol goes to whoever would clash. The wire
 * carries the position in this list, so replacements keep their positions and new symbols go at the end. Older apps
 * drop every message with a position they do not know, so they neither see nor join whoever wears a newer symbol.
 */
internal enum class PlayerSymbol {
    HAT,
    TREE,
    PRETZEL,
    SQUIRREL,
    HEART,
    EDELWEISS,
    STAG,
    CASTLE,
    CAROUSEL_HORSE,
    LION,
    COW,
    DRAGON,
    DIRNDL,
    LEDERHOSEN,
    HEDGEHOG,
    SWAN,
    DACHSHUND,
    FAWN;

    companion object {
        /** The player's own choice when nobody else has it, otherwise the first free symbol. */
        fun forRoster(preferred: PlayerSymbol, taken: Collection<PlayerSymbol>): PlayerSymbol =
            if (preferred !in taken) preferred else entries.first { it !in taken }

        fun fromWire(index: Int): PlayerSymbol = entries[index]

        /** Retired choices migrate to their replacement; unknown choices fall back to the hat. */
        fun fromSaved(name: String?): PlayerSymbol =
            when (name) {
                "TAP" -> TREE
                "MUG",
                "CHOCOLATE" -> SQUIRREL
                "MAYPOLE" -> CASTLE
                else -> entries.firstOrNull { it.name == name } ?: HAT
            }
    }
}
