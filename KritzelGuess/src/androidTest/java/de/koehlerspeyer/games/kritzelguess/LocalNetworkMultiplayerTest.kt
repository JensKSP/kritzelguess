/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.KeyguardManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplayEventType
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerMatchPhase
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.activeElapsedMs
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Run only with tools/run_local_multiplayer_e2e.py and two different devices or emulators. */
@Suppress("TooManyFunctions") // One real-device scenario keeps its explicit UI steps together.
class LocalNetworkMultiplayerTest {
    val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(LocalE2eLocaleRule()).around(PlayTogetherAccessRule()).around(compose)
    private lateinit var config: LocalE2eConfig
    private lateinit var journal: LocalE2eJournal
    private var controller: MultiplayerViewModel? = null

    @Test
    @Suppress(
        "TooGenericExceptionCaught", // Preserve diagnostic evidence before rethrowing any test failure.
        "CoroutineLaunchedInTestWithoutRunTest", // Nearby and real device clocks require wall-clock execution.
    )
    fun nearbyDrawingAndRemoval() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Two-device runner arguments required", args.containsKey("role"))
        config = LocalE2eConfig(args)
        journal = LocalE2eJournal(config) { controller }
        try {
            prepareActivity()
            enterLobby()
            joinAndVerify()
            checkLocalRecovery(controller = model(), journal = journal, isHost = config.isHost, await = ::await)
            configureAndStart()
            if (config.isIsolation) {
                checkPermanentIsolation(controller = model(), journal = journal, await = ::await) {
                    compose.onNodeWithTag("multiplayer_defeat").assertExists()
                    compose.onNodeWithTag("multiplayer_notice").assertDoesNotExist()
                }
            } else {
                val rounds = if (config.isSurvival) 1 else POINTS_ROUNDS
                repeat(rounds) { index -> exerciseRound(index + 1) }
                checkMatchResults()
                checkRemoval()
            }
            journal.publish("done")
        } catch (failure: Throwable) {
            journal.publish("failed", JSONObject().put("error", failure.stackTraceToString()))
            journal.screenshot("failure")
            throw failure
        }
    }

    @After
    fun cleanup() {
        controller?.let { active -> InstrumentationRegistry.getInstrumentation().runOnMainSync { active.leave() } }
    }

    private fun prepareActivity() {
        val keyguard = compose.activity.getSystemService(KeyguardManager::class.java)
        check(!keyguard.isDeviceLocked) {
            "Unlock this device before paired E2E; the runner cannot dismiss a secure keyguard"
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            compose.activity.setTurnScreenOn(true)
            compose.activity.setShowWhenLocked(true)
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        // Tablet orientation and app-locale setup may recreate the Activity before its first root.
        compose.waitUntil(timeoutMillis = ACTIVITY_TIMEOUT_MS) {
            compose.onAllNodesWithTag("play_together").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.activity.useTestAgeChecker()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun enterLobby() {
        compose.waitForIdle()
        journal.publish("opening")
        // The lobby opens under the profile name, which stays fixed for the whole session.
        compose.editProfile(config.name())
        click("play_together")
        compose.waitForIdle()
        await("automatic lobby", LOBBY_TIMEOUT_MS) {
            controller = ViewModelProvider(compose.activity).get("nearby-multiplayer", MultiplayerViewModel::class.java)
            model().lobby.value.role == LobbyRole.ALONE
        }
        assertEquals(config.name(), model().lobby.value.lobbyName)
        journal.publish("lobby_created")
        journal.screenshot("lobby")
    }

    private fun joinAndVerify() {
        if (config.isHost) {
            // The guest chose this lobby by tapping Join; only the host decides, by the guest's name.
            await("join request", VERIFY_TIMEOUT_MS) {
                model().lobby.value.verification?.name == config.name("guest")
            }
            compose.onNodeWithTag("multiplayer_join_request").assertExists()
            click("multiplayer_confirm", scroll = false)
        } else {
            await("host discovery", LOBBY_TIMEOUT_MS) {
                model().lobby.value.lobbies.any { it.name == config.hostLobbyName }
            }
            val found = model().lobby.value.lobbies.first { it.name == config.hostLobbyName }
            click("join_${found.id}")
        }
        await("confirmed membership", LOBBY_TIMEOUT_MS) {
            val lobby = model().lobby.value
            lobby.players.size == 2 &&
                lobby.players.all { it.isConnected } &&
                lobby.role == if (config.isHost) LobbyRole.HOST else LobbyRole.GUEST
        }
        compose.onNodeWithTag("multiplayer_lobby_name").assertDoesNotExist()
        assertFalse(model().lobby.value.isJoinAllowed)
        journal.publish("joined")
    }

    private fun configureAndStart() {
        if (config.isHost) {
            val format = if (config.isSurvival) R.string.all_you_can_draw else R.string.points_challenge
            compose.onNodeWithTag("multiplayer_settings_edit").performScrollTo().performClick()
            clickText(compose.activity.getString(format))
            compose.selectLobbyMode(GameMode.EASY)
            compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(
                SemanticsActions.SetProgress,
            ) {
                it(ROUND_PERCENT.toFloat())
            }
            compose.onNodeWithTag("multiplayer_settings_done").performScrollTo().performClick()
        }
        await("settings synchronization", LOBBY_TIMEOUT_MS) {
            val settings = model().state.value.settings
            settings.mode == GameMode.EASY &&
                settings.timePercent == ROUND_PERCENT &&
                settings.format == if (config.isSurvival) GameFormat.ALL_YOU_CAN_DRAW else GameFormat.POINTS_CHALLENGE
        }
        assertEquals(POINTS_ROUNDS, model().state.value.settings.rounds)
        journal.publish("configured")
        if (config.isHost) {
            await("guest ready", LOBBY_TIMEOUT_MS) {
                model()
                    .lobby
                    .value
                    .players
                    .filter { it.id != model().lobby.value.selfId }
                    .all { it.id in model().state.value.ready }
            }
            click("multiplayer_start")
        } else {
            click("multiplayer_ready")
        }
        journal.publish("preparing")
    }

    private fun exerciseRound(number: Int) {
        await("drawing round $number", MODEL_TIMEOUT_MS) {
            val match = model().state.value.match
            match?.round?.number == number &&
                match.phase == MultiplayerMatchPhase.DRAWING &&
                model().game.state.value.isDrawingEnabled
        }
        val round = checkNotNull(checkNotNull(model().state.value.match).round)
        assertEquals(round.targetId, model().game.state.value.target)
        assertFalse("Real inference is required", model().game.state.value.isDemo)
        assertEquals(ROUND_MS, round.durationMs)
        journal.publish("drawing", JSONObject().put("targetId", round.targetId))
        val isDrawingRequired =
            config.isHost && number != POINTS_ROUNDS || !config.isSurvival && number == BOTH_DRAW_ROUND
        if (isDrawingRequired) {
            traceRound(round.targetId, number)
        } else if (number == FIRST_ROUND) {
            awaitHostRecognition()
        }
        await("round $number reveal", ROUND_MS + REVEAL_TIMEOUT_MS) {
            val match = model().state.value.match
            match?.round?.number == number && match.phase == MultiplayerMatchPhase.REVEAL
        }
        checkRound(number)
        journal.screenshot("round_$number")
        journal.publish("round_checked")
        advanceAfterRound(number)
    }

    private fun traceRound(target: String, number: Int) {
        compose.awaitOpenPaper(model())
        val strokes =
            LocalReferenceTrace.draw(model().game, target) { count ->
                journal.publish("tracing", JSONObject().put("tracedStrokes", count))
            }
        assertTrue("Reference trace contains real strokes", strokes > 0)
        if (!config.isSurvival && number == FIRST_ROUND) assertRoundRecovery()
        await("real recognition of $target", ROUND_MS) {
            val current = model().state.value.match?.round
            model().game.state.value.phase == GamePhase.Recognized || current?.isFinalized == true
        }
        assertEquals(
            "Real ONNX did not recognize the traced reference; inspect guess history",
            GamePhase.Recognized,
            model().game.state.value.phase,
        )
        journal.publish("recognized")
    }

    private fun awaitHostRecognition() {
        if (!config.isSurvival) assertRoundRecovery()
        await("other player recognized while own drawing is blank", ROUND_MS) {
            val match = model().state.value.match
            match?.round?.recognizedCount == 1
        }
        assertTrue(model().game.document.isEmpty)
        assertEquals(
            "One success must not end the shared round",
            MultiplayerMatchPhase.DRAWING,
            model().state.value.match?.phase,
        )
        journal.publish("waiting_for_timeout")
    }

    private fun advanceAfterRound(number: Int) {
        if (!config.isSurvival && number == FIRST_ROUND) {
            val waitedFrom = SystemClock.elapsedRealtime()
            journal.publish("auto_advance_wait")
            await("automatic next round without Ready", AUTO_ADVANCE_TIMEOUT_MS) {
                val match = model().state.value.match
                match?.round?.number == BOTH_DRAW_ROUND
            }
            journal.publish(
                "auto_advanced",
                JSONObject().put("autoAdvanceMs", SystemClock.elapsedRealtime() - waitedFrom),
            )
        } else if (config.isHost || model().state.value.match?.isMatchFinished != true) {
            // After the last round the host's tap opens the results on both devices.
            click("multiplayer_next")
        }
    }

    private fun checkRound(number: Int) {
        val ui = model().state.value
        val round = checkNotNull(checkNotNull(ui.match).round)
        checkNotNull(round.startsAtMs)
        val elapsed = ui.match.activeElapsedMs(SystemClock.elapsedRealtime() + ui.clockOffsetMs)
        val expected =
            when {
                number == BOTH_DRAW_ROUND -> 2
                number == POINTS_ROUNDS -> 0
                else -> 1
            }
        assertEquals(expected, round.recognizedCount)
        assertTrue(round.isFinalized)
        if (expected == 2) {
            assertTrue("All recognized must finish before the deadline", elapsed < ROUND_MS)
        } else {
            assertTrue("Blank participant must keep round open until timeout", elapsed >= ROUND_MS - CLOCK_MARGIN_MS)
        }
        if (expected == 0) {
            assertTrue(round.isExampleShown)
            compose.onNodeWithTag("expected_doodle").assertExists()
            // Everyone's time-lapse stays next to the example.
            compose.onNodeWithTag("multiplayer_replay_grid").assertExists()
        } else {
            assertFalse(round.isExampleShown)
            val hostId = checkNotNull(model().lobby.value.hostId)
            await("nonempty host replay on both devices", REVEAL_TIMEOUT_MS) {
                val replay = model().state.value.replays[hostId]
                replay?.run { events.any { it.type == DrawingReplayEventType.BEGIN } } == true
            }
            compose.onNodeWithTag("multiplayer_replay_grid").assertExists()
        }
        journal.recordRound(round, elapsed)
    }

    private fun assertRoundRecovery() {
        checkInRoundRecovery(controller = model(), journal = journal, await = ::await) {
            compose.onNodeWithTag("multiplayer_paused").assertExists()
            val missing = model().state.value.missingPlayerNames
            val lobby = model().lobby.value
            val other = lobby.players.single { it.id != lobby.selfId }.name
            assertTrue("Both screens must identify the missing player", other in missing)
        }
    }

    private fun checkMatchResults() {
        await("match results", REVEAL_TIMEOUT_MS) { model().state.value.match?.phase == MultiplayerMatchPhase.COMPLETE }
        val match = checkNotNull(model().state.value.match)
        assertTrue(match.isMatchFinished)
        assertEquals(if (config.isSurvival) 1 else POINTS_ROUNDS, match.history.size)
        if (config.isSurvival) {
            val hostId = checkNotNull(model().lobby.value.hostId)
            assertEquals(hostId, match.activePlayers.single().id)
            assertEquals(1, match.players.first { it.id != hostId }.eliminatedRound)
            assertEquals(hostId, match.standings.first().playerId)
        }
        compose.awaitFinalResultsUi(config.isHost)
        journal.screenshot("results")
        journal.publish("results_checked")
        await("both devices checked results", LOBBY_TIMEOUT_MS) { journal.marker("results").exists() }
    }

    private fun checkRemoval() {
        if (config.isHost) {
            click("multiplayer_return_lobby")
            await("returned lobby", LOBBY_TIMEOUT_MS) { model().state.value.match == null }
            val guest = model().lobby.value.players.single { it.id != model().lobby.value.selfId }
            click("kick_${guest.id}")
            await("host alone after removal", LOBBY_TIMEOUT_MS) { model().lobby.value.role == LobbyRole.ALONE }
            journal.publish("host_alone")
        } else {
            await("guest removed", LOBBY_TIMEOUT_MS) { model().lobby.value.role == LobbyRole.ALONE }
            assertEquals(R.string.mp_connection_removed, model().lobby.value.notice)
            val started = SystemClock.elapsedRealtime()
            while (SystemClock.elapsedRealtime() - started < NO_REJOIN_MS) {
                assertEquals("Removed guest must not automatically resume", LobbyRole.ALONE, model().lobby.value.role)
                SystemClock.sleep(POLL_MS)
            }
            assertEquals(1, model().lobby.value.players.size)
            journal.publish("removed_without_rejoin")
        }
        await("removal checked by both devices", LOBBY_TIMEOUT_MS) { journal.marker("removal").exists() }
    }

    private fun model(): MultiplayerViewModel = checkNotNull(controller)

    private fun click(tag: String, scroll: Boolean = true) {
        val node = compose.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.performClick()
    }

    private fun clickText(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun await(label: String, timeout: Long, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        var lastStatus = 0L
        while (!condition()) {
            if (SystemClock.elapsedRealtime() >= deadline) error("Timed out waiting for $label; ${journal.snapshot()}")
            if (SystemClock.elapsedRealtime() - lastStatus >= STATUS_INTERVAL_MS) {
                journal.publish("waiting", JSONObject().put("waitingFor", label))
                lastStatus = SystemClock.elapsedRealtime()
            }
            SystemClock.sleep(POLL_MS)
        }
    }

    private companion object {
        const val FIRST_ROUND = 1
        const val BOTH_DRAW_ROUND = 2
        const val POINTS_ROUNDS = 3
        const val ROUND_PERCENT = 50
        const val ROUND_MS = 30_000L
        const val ACTIVITY_TIMEOUT_MS = 30_000L
        const val LOBBY_TIMEOUT_MS = 60_000L
        const val VERIFY_TIMEOUT_MS = 25_000L
        const val AUTO_ADVANCE_TIMEOUT_MS = 55_000L
        const val MODEL_TIMEOUT_MS = 90_000L
        const val REVEAL_TIMEOUT_MS = 15_000L
        const val CLOCK_MARGIN_MS = 250L
        const val NO_REJOIN_MS = 3_000L
        const val POLL_MS = 50L
        const val STATUS_INTERVAL_MS = 1_000L
    }
}
