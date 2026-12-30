/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

// For a drawing that is not easy.
private const val LEVEL_TIME_MS = 60_000L

/**
 * One of the drawings that a player can choose at a place. The [level] says how hard it is to draw there. The word
 * itself belongs to a [pool] of the quick game, which goes by how well known it is.
 */
internal data class CampaignChoice(val level: DrawingDifficulty, val pool: DrawingDifficulty, val promptId: String)

/** What a drawing of this level earns: one star for an easy one, three for a difficult one. */
internal val DrawingDifficulty.stars
    get() = ordinal + 1

/** How long a drawing of this level may take, or null for an easy one, where nobody has to hurry. */
internal val DrawingDifficulty.timeLimitMs: Long?
    get() = if (this == DrawingDifficulty.EASY) null else LEVEL_TIME_MS

/** The same place with its drawing for [level]. A hidden extra stays as it is. */
internal fun CampaignPlace.atLevel(level: DrawingDifficulty) = if (isExtra) this else copy(level = level, kept = null)

/**
 * The same place with the drawing [promptId], or null if nobody could ever choose that here. The [level] tells apart
 * words that were harder or easier in a released version.
 */
internal fun CampaignPlace.showing(promptId: String?, level: DrawingDifficulty? = null): CampaignPlace? {
    val known = (choices + former).filter { it.promptId == promptId }
    val choice = known.find { it.level == level } ?: known.firstOrNull()
    return when (choice) {
        null -> null
        in choices -> atLevel(choice.level)
        else -> copy(level = choice.level, kept = choice)
    }
}

/** How hard [promptId] was here at [routeRevision], or null if that is still the same. */
internal fun CampaignPlace.formerLevel(promptId: String, routeRevision: Int): DrawingDifficulty? =
    former.takeIf { routeRevision <= formerUntil }?.find { it.promptId == promptId }?.level

/**
 * The [place] with the drawing [promptId] of [drawnLevel] that is there, or else with the one of the level that was
 * chosen last.
 */
internal fun CampaignProgress.chosen(
    place: CampaignPlace,
    promptId: String?,
    drawnLevel: DrawingDifficulty? = null,
): CampaignPlace = place.showing(promptId, drawnLevel) ?: place.atLevel(level)
