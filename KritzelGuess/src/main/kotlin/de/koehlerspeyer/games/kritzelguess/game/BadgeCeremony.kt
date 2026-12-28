/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

/** Pins that a ceremony presents one by one; any further ones join the hat together as "and N more". */
internal const val CEREMONY_SHOWN_PINS = 3

/** A tap anywhere skips only after this, so the tap that opened the results cannot skip the ceremony as well. */
internal const val CEREMONY_TAP_SKIP_AFTER_MS = 1_000L

/**
 * Where a ceremony may run: on Home, which replays missed ones, on the final results of a game that just ended, or
 * between two drawings of the picture journey.
 */
internal enum class CeremonyStage {
    HOME,
    RESULTS,
    JOURNEY,
    NONE,
}

/**
 * The cue under a pin and when the pin's moments happen, in milliseconds from the pin's start.
 *
 * [FULL] follows `badge_ceremony.mp3` at 120 BPM: the pencil sketches during the drum roll, the first band hit at 4.03
 * s colours the pin, the descending melody from 5.035 s brings its name, and the answering phrase lifts it at 10.035 s
 * and lands it on the hat with the final note at 11.045 s.
 *
 * [HIT] is `badge_hit.mp3`, that answering phrase alone, with notes at 0.035, 1.035 and 2.045 s. The pin is sketched
 * and named first; the notes then colour, lift and land it.
 */
internal enum class CeremonyCue(
    val cueMs: Long,
    val nameMs: Long,
    val colorMs: Long,
    val liftMs: Long,
    val landMs: Long,
    val endMs: Long,
) {
    FULL(cueMs = 0, nameMs = 5_035, colorMs = 4_030, liftMs = 10_035, landMs = 11_045, endMs = 11_500),
    HIT(cueMs = 1_500, nameMs = 0, colorMs = 1_535, liftMs = 2_535, landMs = 3_545, endMs = 4_000),
}

/** One pin of a ceremony. It upgrades a pin the hat already wears, or brings a new one. */
internal data class CeremonyPin(val level: BadgeLevel, val cue: CeremonyCue) {
    val isUpgrade: Boolean
        get() = level.previous > 0
}

/**
 * One ceremony for every unseen level: the first new pin gets the whole cue, every further pin and every upgrade the
 * short hit. After [CEREMONY_SHOWN_PINS] pins the rest, [more], join the hat together.
 */
internal data class BadgeCeremony(val pins: List<CeremonyPin>, val more: List<BadgeLevel> = emptyList()) {
    init {
        require(pins.isNotEmpty()) { "A ceremony shows at least one pin" }
    }

    /** Every level the ceremony shows, so all of them are seen once it ends. */
    val levels: List<BadgeLevel>
        get() = pins.map { it.level } + more

    val durationMs: Long
        get() = pins.sumOf { it.cue.endMs }
}

/** What a ceremony shows at one moment: the pin on stage, how far it is, and how many pins have landed on the hat. */
internal data class CeremonyFrame(val pin: Int, val pinMs: Long, val landed: Int, val isFinished: Boolean)

/** New pins come before upgrades, each in the order they were earned, so the whole cue goes to a new pin. */
internal fun badgeCeremony(unseen: List<BadgeLevel>): BadgeCeremony? {
    if (unseen.isEmpty()) return null
    val (upgrades, newPins) = unseen.partition { it.previous > 0 }
    val ordered = newPins + upgrades
    val pins =
        ordered.take(CEREMONY_SHOWN_PINS).mapIndexed { index, level ->
            val isFirstNewPin = index == 0 && level.previous == 0
            CeremonyPin(level = level, cue = if (isFirstNewPin) CeremonyCue.FULL else CeremonyCue.HIT)
        }
    return BadgeCeremony(pins = pins, more = ordered.drop(CEREMONY_SHOWN_PINS))
}

/** The ceremony [elapsedMs] after it started; from its end on, every pin, the further ones included, is on the hat. */
internal fun BadgeCeremony.frameAt(elapsedMs: Long): CeremonyFrame {
    var start = 0L
    pins.forEachIndexed { index, pin ->
        val pinMs = elapsedMs - start
        if (pinMs < pin.cue.endMs) {
            val landed = index + if (pinMs >= pin.cue.landMs) 1 else 0
            return CeremonyFrame(pin = index, pinMs = pinMs.coerceAtLeast(0), landed = landed, isFinished = false)
        }
        start += pin.cue.endMs
    }
    return CeremonyFrame(pin = pins.lastIndex, pinMs = pins.last().cue.endMs, landed = pins.size, isFinished = true)
}

/**
 * A ceremony starts only where [stage] allows one: in the foreground, once the game's sounds are free and nothing else
 * covers the screen. [isAudioBusy] holds while a result cue plays or another app has paused the game's sounds. It plays
 * on this device only, so another player's screen never shows it.
 */
internal fun mayStartCeremony(
    stage: CeremonyStage,
    isResumed: Boolean,
    isAudioBusy: Boolean,
    isCovered: Boolean,
): Boolean = stage != CeremonyStage.NONE && isResumed && !isAudioBusy && !isCovered

/**
 * A running ceremony ends unseen when its stage or the foreground goes, when a call or a cue starts, so it never
 * finishes without its sound, and when an overlay such as the high scores opens, even as the ceremony is about to show.
 */
internal fun mustEndCeremony(
    stage: CeremonyStage,
    isResumed: Boolean,
    isAudioBusy: Boolean,
    isCovered: Boolean,
): Boolean = stage == CeremonyStage.NONE || !isResumed || isAudioBusy || isCovered

/**
 * A local game shows its ceremony on its final results, never during a round. Demo games count nothing, so their
 * results show none either. Home replays ceremonies that a game ended early, Back or a closed app left unseen. The
 * picture journey holds its ceremonies back itself until a new drawing has landed. None shows while a game is loading,
 * as after Play Again, or while its loading error shows.
 */
internal val GameState.ceremonyStage: CeremonyStage
    get() =
        when {
            isNetworkGame || isLoading || error != null -> CeremonyStage.NONE
            route == AppRoute.Home -> CeremonyStage.HOME
            route == AppRoute.Journey -> CeremonyStage.JOURNEY
            route == AppRoute.Game && phase == GamePhase.GameComplete && !isDemo -> CeremonyStage.RESULTS
            else -> CeremonyStage.NONE
        }

/**
 * Marks the levels a ceremony showed as seen. A badge that rose again since keeps its newer level unseen, which now
 * follows the level the ceremony showed.
 */
internal fun PlayerStats.seen(levels: Collection<BadgeLevel>): PlayerStats {
    val shown = levels.toSet()
    val shownLevels = levels.groupBy { it.badge }.mapValues { (_, badgeLevels) -> badgeLevels.maxOf { it.level } }
    val remaining =
        unseen
            .filterNot { it in shown }
            .map { level ->
                shownLevels[level.badge]?.let { level.copy(previous = maxOf(a = level.previous, b = it)) } ?: level
            }
    return if (remaining == unseen) this else copy(unseen = remaining)
}
