/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

/**
 * How far Player 1 has come with one badge: the level earned so far, which never decreases, and the value its next goal
 * compares against. [isNew] marks a level the ceremony has not shown yet; looking at it does not change that.
 */
internal data class BadgeStanding(val badge: Badge, val level: Int, val progress: Int, val isNew: Boolean) {
    val isEarned: Boolean
        get() = level > 0

    val isComplete: Boolean
        get() = level >= badge.goals.size

    /** A secret badge keeps its name and rule to itself until it is earned. */
    val isHidden: Boolean
        get() = badge.isSecret && !isEarned

    /** The goal of the next level, or null when every level is earned or a one-time badge has a single step to it. */
    val nextGoal: Int?
        get() = badge.goals.getOrNull(level)?.takeIf { badge.isLevelled || it > 1 }
}

/** Every badge in its agreed order. */
internal fun PlayerStats.badgeStandings(): List<BadgeStanding> {
    val newBadges = unseen.map { it.badge }.toSet()
    return Badge.entries.map { badge ->
        BadgeStanding(
            badge = badge,
            level = badges[badge] ?: 0,
            progress = badge.progress(this),
            isNew = badge in newBadges,
        )
    }
}
