/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game

import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPlayer
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchState
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.ceremonyStage
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeCeremonyTest {
    private val store = MemoryPlayerStatsStore()
    private val recorder = PlayerStatsRecorder(store)
    private val observer = LocalGameStatsObserver(record = { recorder.record(it) }, exclude = recorder::exclude)

    @Test
    fun localGameWaitsForResults() {
        val drawing = soloGame(results = 2).copy(phase = GamePhase.Drawing)
        val lastResult = soloGame(results = 3).copy(phase = GamePhase.Recognized)
        val summary = lastResult.copy(phase = GamePhase.GameComplete)

        listOf(drawing, lastResult, summary).forEach(observer::observe)

        assertEquals(CeremonyStage.NONE, drawing.ceremonyStage)
        // The badges are recorded with the last result, but the ceremony waits for the final results.
        assertTrue(store.stats.unseen.isNotEmpty())
        assertEquals(CeremonyStage.NONE, lastResult.ceremonyStage)
        assertEquals(CeremonyStage.RESULTS, summary.ceremonyStage)
        assertEquals(CeremonyStage.NONE, summary.copy(route = AppRoute.Profile).ceremonyStage)
        // Badges wait until the player leaves the picture journey.
        assertEquals(CeremonyStage.JOURNEY, drawing.copy(route = AppRoute.Journey).ceremonyStage)
        assertEquals(CeremonyStage.NONE, summary.copy(isNetworkGame = true).ceremonyStage)
        // Play Again keeps the results while the next game loads, and a failed load shows its error over them.
        assertEquals(CeremonyStage.NONE, summary.copy(isLoading = true).ceremonyStage)
        assertEquals(CeremonyStage.NONE, summary.copy(error = "Model unavailable").ceremonyStage)
    }

    @Test
    fun ceremonyWaitsForAFreeScreen() {
        val stage = CeremonyStage.RESULTS

        assertFalse(mayStartCeremony(stage = stage, isResumed = true, isAudioBusy = true, isCovered = false))
        assertFalse(mayStartCeremony(stage = stage, isResumed = false, isAudioBusy = false, isCovered = false))
        assertFalse(mayStartCeremony(stage = stage, isResumed = true, isAudioBusy = false, isCovered = true))
        assertFalse(
            mayStartCeremony(stage = CeremonyStage.NONE, isResumed = true, isAudioBusy = false, isCovered = false),
        )
        assertTrue(mayStartCeremony(stage = stage, isResumed = true, isAudioBusy = false, isCovered = false))
        // A call during the ceremony ends it unseen, like leaving the foreground.
        assertTrue(mustEndCeremony(stage = stage, isResumed = true, isAudioBusy = true, isCovered = false))
        assertTrue(mustEndCeremony(stage = stage, isResumed = false, isAudioBusy = false, isCovered = false))
        assertTrue(
            mustEndCeremony(stage = CeremonyStage.NONE, isResumed = true, isAudioBusy = false, isCovered = false),
        )
        // The high scores, opened as the ceremony was about to show.
        assertTrue(mustEndCeremony(stage = stage, isResumed = true, isAudioBusy = false, isCovered = true))
        assertFalse(mustEndCeremony(stage = stage, isResumed = true, isAudioBusy = false, isCovered = false))
    }

    @Test
    fun severalBadgesShareOneCeremony() {
        val unseen =
            listOf(
                BadgeLevel(Badge.LIGHTNING, 2),
                BadgeLevel(Badge.FIRST_DOODLE, 1),
                BadgeLevel(Badge.PHOTO_FINISH, 1),
                BadgeLevel(Badge.FIRST_PERFECT_GAME, 1),
                BadgeLevel(Badge.EASY_EXPERT, 1),
            )

        val ceremony = requireNotNull(badgeCeremony(unseen))

        // New pins come first, so the whole cue goes to one; upgrades follow.
        assertEquals(
            listOf(Badge.FIRST_DOODLE, Badge.PHOTO_FINISH, Badge.FIRST_PERFECT_GAME),
            ceremony.pins.map { it.level.badge },
        )
        assertEquals(listOf(CeremonyCue.FULL, CeremonyCue.HIT, CeremonyCue.HIT), ceremony.pins.map { it.cue })
        assertEquals(listOf(BadgeLevel(Badge.EASY_EXPERT, 1), BadgeLevel(Badge.LIGHTNING, 2)), ceremony.more)
        assertEquals(unseen.toSet(), ceremony.levels.toSet())
        assertNull(badgeCeremony(emptyList()))
    }

    @Test
    fun upgradesGetOnlyTheShortHit() {
        val ceremony = requireNotNull(badgeCeremony(listOf(BadgeLevel(Badge.PHOTO_FINISH, 2))))

        assertTrue(ceremony.pins.single().isUpgrade)
        assertEquals(CeremonyCue.HIT, ceremony.pins.single().cue)
    }

    @Test
    fun pinsFollowTheCuePoints() {
        val ceremony = requireNotNull(badgeCeremony(listOf(BadgeLevel(Badge.FIRST_DOODLE, 1), badge(Badge.LIGHTNING))))
        val full = CeremonyCue.FULL

        assertEquals(CeremonyFrame(pin = 0, pinMs = 0, landed = 0, isFinished = false), ceremony.frameAt(0))
        assertEquals(0, ceremony.frameAt(full.landMs - 1).landed)
        assertEquals(1, ceremony.frameAt(full.landMs).landed)
        assertEquals(CeremonyFrame(pin = 1, pinMs = 0, landed = 1, isFinished = false), ceremony.frameAt(full.endMs))
        assertEquals(2, ceremony.frameAt(full.endMs + CeremonyCue.HIT.landMs).landed)
        assertTrue(ceremony.frameAt(ceremony.durationMs).isFinished)
        // The first band hit colours the pin, and each short cue starts just before the pin it colours.
        assertEquals(4_030L, full.colorMs)
        assertEquals(CeremonyCue.HIT.colorMs, CeremonyCue.HIT.cueMs + 35)
        assertEquals(CeremonyCue.HIT.landMs, CeremonyCue.HIT.cueMs + 2_045)
    }

    @Test
    fun ceremonyMarksItsLevelsSeen() {
        store.stats = PlayerStats().record(playedGame())
        val ceremony = requireNotNull(badgeCeremony(store.stats.unseen))

        recorder.markSeen(ceremony.levels)

        assertTrue(store.stats.unseen.isEmpty())
        assertTrue(store.stats.badges.isNotEmpty())
        assertNull(badgeCeremony(store.stats.unseen))
    }

    @Test
    fun skippedLevelsUpgradeShownPin() {
        val gold = BadgeLevel(badge = Badge.ON_A_ROLL, level = 3, previous = 1)
        val newSilver = BadgeLevel(badge = Badge.LIGHTNING, level = 2, previous = 0)

        val ceremony = requireNotNull(badgeCeremony(listOf(gold, newSilver)))

        // A first pin that starts at silver is still new and gets the whole cue; gold upgrades the bronze pin.
        assertEquals(listOf(newSilver, gold), ceremony.pins.map { it.level })
        assertEquals(listOf(false, true), ceremony.pins.map { it.isUpgrade })
        assertEquals(CeremonyCue.FULL, ceremony.pins.first().cue)
    }

    @Test
    fun badgeThatRoseAgainStaysUnseen() {
        val stats = PlayerStats(unseen = listOf(BadgeLevel(Badge.LIGHTNING, 2), BadgeLevel(Badge.FIRST_DOODLE, 1)))

        val seen = stats.seen(listOf(BadgeLevel(Badge.LIGHTNING, 1), BadgeLevel(Badge.FIRST_DOODLE, 1)))

        assertEquals(listOf(BadgeLevel(Badge.LIGHTNING, 2)), seen.unseen)
        assertEquals(stats, stats.seen(emptyList()))
    }

    @Test
    fun homeReplaysMissedCeremony() {
        observer.observe(soloGame(results = 1).copy(phase = GamePhase.Recognized))
        val home = GameState(route = AppRoute.Home, isDemo = false)
        observer.observe(home)

        assertEquals(listOf(Badge.FIRST_DOODLE), store.stats.unseen.map { it.badge })
        assertEquals(CeremonyStage.HOME, home.ceremonyStage)
        assertEquals(CeremonyStage.NONE, home.copy(isLoading = true).ceremonyStage)
        assertEquals(CeremonyStage.NONE, home.copy(error = "Model unavailable").ceremonyStage)
        assertEquals(store.stats.unseen, requireNotNull(badgeCeremony(store.stats.unseen)).levels)
    }

    @Test
    fun demoGamesShowNoCeremony() {
        val demo = soloGame(results = 3).copy(isDemo = true, phase = GamePhase.Recognized)
        observer.observe(soloGame(results = 2))
        observer.observe(demo)
        val summary = demo.copy(phase = GamePhase.GameComplete)
        observer.observe(summary)

        assertTrue(store.stats.unseen.isEmpty())
        assertEquals(CeremonyStage.NONE, summary.ceremonyStage)
    }

    @Test
    fun nearbyWaitsForStandings() {
        val match =
            MultiplayerMatchState(
                matchId = "m1",
                settings = MultiplayerSettings(),
                players = listOf(MultiplayerMatchPlayer(id = "me", name = "Me")),
            )

        assertEquals(CeremonyStage.RESULTS, match.copy(phase = MultiplayerMatchPhase.COMPLETE).ceremonyStage)
        MultiplayerMatchPhase.entries
            .filter { it != MultiplayerMatchPhase.COMPLETE }
            .forEach { phase -> assertEquals(CeremonyStage.NONE, match.copy(phase = phase).ceremonyStage) }
        assertEquals(CeremonyStage.NONE, (null as MultiplayerMatchState?).ceremonyStage)
    }

    private fun badge(badge: Badge) = BadgeLevel(badge, 1)

    private fun soloGame(results: Int) =
        GameState(
            route = AppRoute.Game,
            isDemo = false,
            localSessionId = "solo",
            totalRounds = 3,
            players = listOf("Ana"),
            roundResults =
                List(results) { index ->
                    RoundResult(
                        target = "drawing_$index",
                        elapsedMilliseconds = 9_000,
                        points = 700,
                        outcome = RoundOutcome.RECOGNIZED,
                        model = DrawingDifficulty.EASY,
                    )
                },
        )
}
