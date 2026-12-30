/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.JourneyPicture
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder

/** The journey after it was read or saved. */
internal data class JourneyNews(
    val progress: CampaignProgress,
    /** Whose picture has just been saved. */
    val place: CampaignPlace? = null,
    /** This picture, if the robot has just recognized it for the first time. */
    val recognized: JourneyPicture? = null,
)

/**
 * The journey is part of the game, so its pictures count wherever a round counts: in the statistics, for the badges and
 * in the collection of drawings, which [collect] fills.
 */
internal class JourneyRecords(
    private val stats: PlayerStatsRecorder,
    private val collect: suspend (String, DrawingSnapshot) -> Unit,
) {
    suspend fun update(news: JourneyNews) {
        val recognized = news.progress.recognizedPlaces()
        val missed =
            stats.record(
                journey = news.progress.tally(),
                all = recognized.map { JourneyPicture(promptId = it.promptId, difficulty = it.pool) },
                latest = news.recognized,
            )
        val missedIds = missed.map { it.promptId }
        recognized
            .filter { it.showsSameAs(news.place) || it.promptId in missedIds }
            .forEach { place ->
                val strokes = news.progress.placed.getValue(place.id).strokes
                collect(place.promptId, DrawingSnapshot(strokes, revision = 0, editEpoch = 0))
            }
    }
}

// Compares no levels, because a drawing from an older version can have another one than its place asks for today.
private fun CampaignPlace.showsSameAs(other: CampaignPlace?) = id == other?.id && promptId == other.promptId

// The player may also put a drawing into the picture that the robot does not know.
private fun CampaignProgress.recognizedPlaces(): List<CampaignPlace> =
    CampaignRoute.stops
        .asSequence()
        .flatMap { it.everyPlace }
        .map { place -> chosen(place, placed[place.id]?.promptId) }
        .filter { place ->
            val drawing = placed[place.id]
            drawing?.outcome == PlacementOutcome.Guessed && drawing.promptId == place.promptId
        }
        .toList()
