/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

internal const val PHOTO_FINISH_MS = 3_000L
internal const val SPEED_SWEEP_MS = 10_000L
internal const val MIN_RANKED_ROUNDS = 3
internal const val FULL_HOUSE_PLAYERS = 4
internal const val NEMESIS_MISSES = 3
internal const val RECORDED_KEY_LIMIT = 32

/** Who played: one player alone, players taking turns on this device, or a nearby match. */
internal enum class PlayMode {
    SOLO,
    PASS_AND_PLAY,
    NEARBY;

    val isMultiplayer: Boolean
        get() = this != SOLO
}

/** A round's ending as Player 1's statistics count it. */
internal enum class StatsOutcome {
    RECOGNIZED,
    TIMED_OUT,
    SKIPPED,
    WRITING_DETECTED,
    LEFT_EARLY,
}

/** One finished round of Player 1. */
internal data class PlayedRound(
    val targetId: String,
    val difficulty: DrawingDifficulty,
    val outcome: StatsOutcome,
    val elapsedMs: Long,
    val timeLimitMs: Long,
)

/** Player 1's part of one game. [key] identifies the game, so a restored result counts once. */
internal data class PlayedGame(
    val key: String,
    val mode: PlayMode,
    val format: GameFormat,
    val gameMode: GameMode,
    val rounds: List<PlayedRound>,
    val isFinished: Boolean,
    val score: Int,
    val playerCount: Int = 1,
    /** Rounds the game lasted for each player; short nearby matches do not rank. */
    val matchRounds: Int = rounds.size,
    /** Final place among all players, ties sharing a place; null alone or after forfeiting. */
    val rank: Int? = null,
    val isLastAfterFirstRound: Boolean = false,
)

/** Which rounds count together. A picture of the journey belongs to no game and so has no [format]. */
internal data class RoundKey(val mode: PlayMode, val format: GameFormat?, val difficulty: DrawingDifficulty)

internal data class RoundTally(
    val rounds: Int = 0,
    val recognized: Int = 0,
    val timedOut: Int = 0,
    val skipped: Int = 0,
    val writingDetected: Int = 0,
    val leftEarly: Int = 0,
    val recognitionTotalMs: Long = 0,
    val fastestMs: Long? = null,
    val slowestMs: Long? = null,
)

internal data class GameKey(val mode: PlayMode, val format: GameFormat, val gameMode: GameMode)

/** Scores count Points challenge games; streaks count All you can draw games. Both only when finished. */
internal data class GameTally(
    val finished: Int = 0,
    val endedEarly: Int = 0,
    val wins: Int = 0,
    val perfect: Int = 0,
    val recognized: Int = 0,
    val scoreTotal: Long = 0,
    val bestScore: Int? = null,
    val worstScore: Int? = null,
    val bestStreak: Int = 0,
    val streakTotal: Int = 0,
)

internal data class DrawingTally(
    val difficulty: DrawingDifficulty,
    val drawn: Int = 0,
    val recognized: Int = 0,
    val fastestMs: Long? = null,
)

/** Moments that badges count but the tallies cannot reconstruct later. */
internal enum class StatsEvent {
    LIGHTNING,
    PHOTO_FINISH,
    SPEED_SWEEP,
    FULL_HOUSE,
    COMEBACK,
    NEMESIS_DEFEATED,
}

/**
 * A level of [badge]. [previous] is the level the hat showed before it, none (0) for a new pin; a badge can pass
 * several levels at once, as when a streak goes from bronze straight to gold.
 */
internal data class BadgeLevel(val badge: Badge, val level: Int, val previous: Int = level - 1)

/** The best of all of Player 1's picture journeys, so starting over costs nothing. Stops are given by their IDs. */
internal data class JourneyTally(
    /** The most stars at one place. */
    val mostStars: Int = 0,
    val finishedStops: Set<String> = emptySet(),
    /** Finished stops with every star. */
    val goldenStops: Set<String> = emptySet(),
)

/** Everything this device remembers about Player 1's games. Earned badge levels never decrease. */
internal data class PlayerStats(
    val rounds: Map<RoundKey, RoundTally> = emptyMap(),
    val games: Map<GameKey, GameTally> = emptyMap(),
    val drawings: Map<String, DrawingTally> = emptyMap(),
    val events: Map<StatsEvent, Int> = emptyMap(),
    val journey: JourneyTally = JourneyTally(),
    val badges: Map<Badge, Int> = emptyMap(),
    /** Newly earned levels, oldest first, until the ceremony shows them. */
    val unseen: List<BadgeLevel> = emptyList(),
    val recordedKeys: List<String> = emptyList(),
)

internal val PlayedRound.isRecognized: Boolean
    get() = outcome == StatsOutcome.RECOGNIZED

/** Recognized before the second scheduled check could happen. */
internal val PlayedRound.isLightning: Boolean
    get() = isRecognized && difficulty.isLightning(elapsedMs)

internal fun DrawingDifficulty.isLightning(elapsedMs: Long) =
    elapsedMs < defaultFirstGuessDelayMs + defaultGuessIntervalMs

internal val PlayedRound.isPhotoFinish: Boolean
    get() = isRecognized && timeLimitMs - elapsedMs <= PHOTO_FINISH_MS

internal val PlayedGame.isWin: Boolean
    get() {
        val isRanked = mode.isMultiplayer && isFinished && matchRounds >= MIN_RANKED_ROUNDS
        return isRanked && playerCount > 1 && rank == 1
    }

internal val PlayedGame.isPerfect: Boolean
    get() {
        val isSoloChallenge = mode == PlayMode.SOLO && format == GameFormat.POINTS_CHALLENGE
        return isSoloChallenge && isFinished && rounds.isNotEmpty() && rounds.all { it.isRecognized }
    }

internal val PlayedGame.isSpeedSweep: Boolean
    get() {
        val isComplete = format == GameFormat.POINTS_CHALLENGE && isFinished && rounds.size >= MIN_RANKED_ROUNDS
        return isComplete && rounds.all { it.isRecognized && it.elapsedMs <= SPEED_SWEEP_MS }
    }

internal val PlayedGame.isComeback: Boolean
    get() = isWin && format == GameFormat.POINTS_CHALLENGE && isLastAfterFirstRound

internal val PlayedGame.streak: Int
    get() = rounds.count { it.isRecognized }

/** Adds a game once; a game without any finished round of Player 1 changes nothing. */
internal fun PlayerStats.record(game: PlayedGame): PlayerStats {
    if (game.key in recordedKeys || game.rounds.isEmpty()) return this
    return game.rounds
        .fold(this) { stats, round -> stats.withRound(game, round) }
        .withGame(game)
        .excluding(game.key)
        .withEarnedBadges()
}

/** Marks a game as handled without counting it, so a demo game never counts later. */
internal fun PlayerStats.excluding(key: String): PlayerStats =
    if (key in recordedKeys) this else copy(recordedKeys = (recordedKeys + key).takeLast(RECORDED_KEY_LIMIT))

private fun PlayerStats.withRound(game: PlayedGame, round: PlayedRound): PlayerStats {
    val key = RoundKey(mode = game.mode, format = game.format, difficulty = round.difficulty)
    val drawing = drawings[round.targetId] ?: DrawingTally(round.difficulty)
    return copy(
        rounds = rounds + (key to (rounds[key] ?: RoundTally()).counted(round)),
        drawings = drawings + (round.targetId to drawing.counted(round)),
        events =
            events
                .counted(StatsEvent.LIGHTNING, round.isLightning)
                .counted(StatsEvent.PHOTO_FINISH, round.isPhotoFinish)
                .counted(StatsEvent.NEMESIS_DEFEATED, round.isRecognized && drawing.isNemesis),
    )
}

// The robot has not recognized it several times.
internal val DrawingTally.isNemesis
    get() = drawn - recognized >= NEMESIS_MISSES

private fun RoundTally.counted(round: PlayedRound): RoundTally {
    val tally = copy(rounds = rounds + 1)
    return when (round.outcome) {
        StatsOutcome.RECOGNIZED ->
            tally.copy(
                recognized = recognized + 1,
                recognitionTotalMs = recognitionTotalMs + round.elapsedMs,
                fastestMs = minOf(a = fastestMs ?: round.elapsedMs, b = round.elapsedMs),
                slowestMs = maxOf(a = slowestMs ?: round.elapsedMs, b = round.elapsedMs),
            )
        StatsOutcome.TIMED_OUT -> tally.copy(timedOut = timedOut + 1)
        StatsOutcome.SKIPPED -> tally.copy(skipped = skipped + 1)
        StatsOutcome.WRITING_DETECTED -> tally.copy(writingDetected = writingDetected + 1)
        StatsOutcome.LEFT_EARLY -> tally.copy(leftEarly = leftEarly + 1)
    }
}

private fun DrawingTally.counted(round: PlayedRound): DrawingTally =
    if (round.isRecognized) {
        copy(
            drawn = drawn + 1,
            recognized = recognized + 1,
            fastestMs = minOf(a = fastestMs ?: round.elapsedMs, b = round.elapsedMs),
        )
    } else {
        copy(drawn = drawn + 1)
    }

private fun PlayerStats.withGame(game: PlayedGame): PlayerStats {
    val key = GameKey(mode = game.mode, format = game.format, gameMode = game.gameMode)
    val tally = games[key] ?: GameTally()
    val updated = if (game.isFinished) tally.finished(game) else tally.copy(endedEarly = tally.endedEarly + 1)
    return copy(
        games = games + (key to updated),
        events =
            events
                .counted(StatsEvent.SPEED_SWEEP, game.isSpeedSweep)
                .counted(StatsEvent.FULL_HOUSE, game.isWin && game.playerCount == FULL_HOUSE_PLAYERS)
                .counted(StatsEvent.COMEBACK, game.isComeback),
    )
}

private fun GameTally.finished(game: PlayedGame): GameTally {
    val tally =
        copy(
            finished = finished + 1,
            wins = wins + if (game.isWin) 1 else 0,
            perfect = perfect + if (game.isPerfect) 1 else 0,
            recognized = recognized + game.streak,
        )
    return when (game.format) {
        GameFormat.POINTS_CHALLENGE ->
            tally.copy(
                scoreTotal = scoreTotal + game.score,
                bestScore = maxOf(a = bestScore ?: game.score, b = game.score),
                worstScore = minOf(a = worstScore ?: game.score, b = game.score),
            )
        GameFormat.ALL_YOU_CAN_DRAW ->
            tally.copy(bestStreak = maxOf(a = bestStreak, b = game.streak), streakTotal = streakTotal + game.streak)
    }
}

internal fun Map<StatsEvent, Int>.counted(event: StatsEvent, isHappened: Boolean): Map<StatsEvent, Int> =
    if (isHappened) this + (event to (this[event] ?: 0) + 1) else this

// Raises every badge to the level the statistics now reach and queues each raise for the ceremony. A raise over a
// level still unseen replaces it; the hat then last showed what came before that one.
internal fun PlayerStats.withEarnedBadges(): PlayerStats {
    val raised =
        Badge.entries.mapNotNull { badge ->
            val earned = badges.getOrDefault(badge, 0)
            badge
                .levelFor(this)
                .takeIf { it > earned }
                ?.let { level ->
                    val previous = unseen.firstOrNull { it.badge == badge }?.previous ?: earned
                    BadgeLevel(badge = badge, level = level, previous = previous)
                }
        }
    if (raised.isEmpty()) return this
    val raisedBadges = raised.map { it.badge }.toSet()
    return copy(
        badges = badges + raised.associate { it.badge to it.level },
        unseen = unseen.filterNot { it.badge in raisedBadges } + raised,
    )
}
