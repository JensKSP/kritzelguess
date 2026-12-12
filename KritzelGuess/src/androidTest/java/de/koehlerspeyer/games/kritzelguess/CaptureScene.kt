/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYERS
import de.koehlerspeyer.games.kritzelguess.game.MAX_PLAYER_NAME_LENGTH
import de.koehlerspeyer.games.kritzelguess.game.MAX_ROUND_DURATION_MS
import de.koehlerspeyer.games.kritzelguess.game.MIN_ROUND_DURATION_MS
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import org.json.JSONArray
import org.json.JSONObject

/** A scene is independent of the approved finger trace. Only the media test reads this input. */
internal class CaptureScene(source: JSONObject) {
    private val slots = source.getJSONArray("players").also { require(it.length() == MAX_PLAYERS) }
    val names = List(MAX_PLAYERS) { slots.getJSONObject(it).get("name") as String }
    private val symbols = List(MAX_PLAYERS) { PlayerSymbol.valueOf(slots.getJSONObject(it).getString("symbol")) }
    val artist: String = source.getString("artist")
    val playerCount = source.get("playerCount") as Int
    val roundSeconds = source.get("roundSeconds") as Int
    val drawAtMs = source.get("drawAtMs") as Int

    init {
        require(names.all { it.length in 1..MAX_PLAYER_NAME_LENGTH && it.trim() == it && it.none(Char::isISOControl) })
        require(names.distinctBy { it.lowercase() }.size == MAX_PLAYERS && symbols.distinct().size == MAX_PLAYERS)
        require(artist in names && playerCount in 1..MAX_PLAYERS)
        require(roundSeconds * 1000L in MIN_ROUND_DURATION_MS..MAX_ROUND_DURATION_MS && roundSeconds % 15 == 0)
        require(drawAtMs in 0 until roundSeconds * 1000)
    }

    val symbol = symbols[names.indexOf(artist)]
    // The artist is Player 1, whose profile draws first; the other three wait as guests.
    val guests = names - artist
    val activeNames = (listOf(artist) + guests).take(playerCount)

    fun startTimeoutMs(elapsedMs: Long): Long = (drawAtMs - elapsedMs).coerceAtLeast(0L) + 10_000L

    fun report(): JSONObject =
        JSONObject()
            .put(
                "players",
                JSONArray(
                    names.mapIndexed { i, name ->
                        JSONObject().put("name", name).put("symbol", symbols[i].name)
                    },
                ),
            )
            .put("artist", artist)
            .put("playerCount", playerCount)
            .put("roundSeconds", roundSeconds)
            .put("drawAtMs", drawAtMs)
}
