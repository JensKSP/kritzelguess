/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/** One of a stop's three rounds of drawings. Each takes its prompts from one difficulty pool. */
internal enum class CampaignStage(val pool: DrawingDifficulty) {
    Discover(DrawingDifficulty.EASY),
    Explore(DrawingDifficulty.MEDIUM),
    Master(DrawingDifficulty.HARD),
}

/**
 * A gap in a stop's picture. The [id] names the spot in the picture and is saved, so it stays the same when the order,
 * the language or even the object to draw changes.
 */
internal data class CampaignPlace(val id: String, val stage: CampaignStage, val promptId: String)

/** A stop without places is only a picture on the map until its scene is made. */
internal data class CampaignStop(val id: String, val places: List<CampaignPlace> = emptyList()) {
    val isPlayable
        get() = places.isNotEmpty()
}

internal fun CampaignStop.placesIn(stage: CampaignStage) = places.filter { it.stage == stage }

/** The path of the picture journey, in the order the stops open. */
internal object CampaignRoute {
    /** Increases whenever a stop or place changes, so older saved journeys can be recognized. */
    const val REVISION = 1

    val farm =
        CampaignStop(
            id = "farm",
            places =
                listOf(
                    CampaignPlace(id = "farm_front_left", stage = CampaignStage.Discover, promptId = "rabbit"),
                    CampaignPlace(id = "farm_front_right", stage = CampaignStage.Discover, promptId = "pig"),
                    CampaignPlace(id = "farm_front_center", stage = CampaignStage.Discover, promptId = "cat"),
                    CampaignPlace(id = "farm_left_pasture", stage = CampaignStage.Explore, promptId = "cow"),
                    CampaignPlace(id = "farm_feed_patch", stage = CampaignStage.Explore, promptId = "chicken"),
                    CampaignPlace(id = "farm_track", stage = CampaignStage.Explore, promptId = "tractor"),
                    CampaignPlace(id = "farm_back_left", stage = CampaignStage.Master, promptId = "barn"),
                    CampaignPlace(id = "farm_back_center", stage = CampaignStage.Master, promptId = "chicken_coop"),
                    CampaignPlace(id = "farm_back_right", stage = CampaignStage.Master, promptId = "silo"),
                ),
        )

    val stops =
        listOf(
            farm,
            CampaignStop("village"),
            CampaignStop("clothes"),
            CampaignStop("forest"),
            CampaignStop("lake"),
            CampaignStop("castle"),
        )

    fun stop(id: String) = stops.find { it.id == id }

    fun place(id: String) = stops.firstNotNullOfOrNull { stop -> stop.places.find { it.id == id } }

    fun stopOf(place: CampaignPlace) = stops.first { place in it.places }
}
