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
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerLimits
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import kotlin.math.abs
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Dedicated four/five physical-device flow; never started by the existing paired runner. */
@Suppress("TooManyFunctions") // Real UI setup and isolated scenario dispatch share one retained controller.
class LocalPartyMultiplayerTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(LocalE2eLocaleRule()).around(PlayTogetherAccessRule()).around(compose)
    private lateinit var config: LocalPartyConfig
    private lateinit var journal: LocalPartyJournal
    private lateinit var scenario: LocalPartyScenario
    private var controller: MultiplayerViewModel? = null

    @Test
    @Suppress(
        "TooGenericExceptionCaught", // Preserve evidence before rethrowing the original failure.
        "CoroutineLaunchedInTestWithoutRunTest", // Nearby and real clocks cannot use virtual test time.
    )
    fun nearbyPartyRecovery() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Dedicated party runner required", args.getString("party") == "1")
        config = LocalPartyConfig(args)
        journal = LocalPartyJournal(config) { controller }
        try {
            enterLobby()
            joinParty()
            if (config.scenario == "capacity") {
                checkCapacity()
            } else {
                configureAndStart()
                when (config.scenario) {
                    "settings" -> scenario.settingsMatch()
                    "active-loss" -> scenario.activeGuestLoss()
                    "host-loss" -> scenario.hostLoss()
                    "spectator" -> scenario.spectatorLoss()
                    "normal-points",
                    "normal-survival",
                    "host-elimination" -> scenario.fullMatch()
                }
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

    private fun enterLobby() {
        check(!compose.activity.getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            "Unlock every physical device before the party run"
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            compose.activity.setTurnScreenOn(true)
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        compose.waitUntil(timeoutMillis = ACTIVITY_WAIT_MS) {
            compose.onAllNodesWithTag("play_together").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.activity.useTestAgeChecker()
        // The lobby opens under the profile name, which stays fixed for the whole session.
        compose.editProfile(config.name())
        click("play_together")
        compose.waitForIdle()
        controller = ViewModelProvider(compose.activity).get("nearby-multiplayer", MultiplayerViewModel::class.java)
        scenario =
            LocalPartyScenario(
                config = config,
                journal = journal,
                controller = model(),
                assertTag = ::assertTag,
                awaitFinalResultsUi = ::awaitFinalResultsUi,
                awaitDrawingUi = { compose.awaitDrawingPrompt() },
                click = { click(it) },
            )
        scenario.await("automatic own lobby") { model().lobby.value.role == LobbyRole.ALONE }
        journal.publish("lobby_created")
    }

    private fun joinParty() {
        if (config.isHost) {
            config.memberRoles.drop(1).forEach { peer -> letIn(peer) }
        } else if (!config.isOverflow) {
            scenario.await("serialized join for ${config.role}") { journal.marker("join-${config.role}").exists() }
            scenario.await("host discovery") { model().lobby.value.lobbies.any { it.name == config.hostLobbyName } }
            val lobby = model().lobby.value.lobbies.first { it.name == config.hostLobbyName }
            click("join_${lobby.id}")
            letIn(config.role)
        }
        if (!config.isOverflow) {
            scenario.await("all authenticated players") {
                val lobby = model().lobby.value
                lobby.players.size == config.participantCount && lobby.players.all { it.isConnected }
            }
            val players = model().lobby.value.players
            val names = players.map { it.name }.toSet()
            assertEquals(config.memberRoles.map { config.name(it) }.toSet(), names)
            assertTrue(!model().lobby.value.isJoinAllowed)
            journal.publish("party_joined")
        }
    }

    private fun letIn(peer: String) {
        // The host lets each new player in by name; the joining guest only waits for that.
        if (config.isHost) {
            scenario.await("join request from $peer") {
                model().lobby.value.verification?.name == config.name(peer)
            }
            compose.onNodeWithTag("multiplayer_join_request").assertExists()
            click("multiplayer_confirm", scroll = false)
        }
        scenario.await("verified membership for $peer") {
            val lobby = model().lobby.value
            lobby.verification == null &&
                lobby.players.any { it.name == config.name(peer) } &&
                lobby.role == if (config.isHost) LobbyRole.HOST else LobbyRole.GUEST
        }
        journal.publish("joined_$peer")
    }

    private fun checkCapacity() {
        if (config.isOverflow) {
            scenario.await("four slots occupied") { journal.marker("overflow-join").exists() }
            scenario.await("full host remains advertised") {
                model().lobby.value.lobbies.any { it.name == config.hostLobbyName }
            }
            val lobby = model().lobby.value.lobbies.first { it.name == config.hostLobbyName }
            val started = SystemClock.elapsedRealtime()
            click("join_${lobby.id}")
            scenario.await("full lobby rejection", CAPACITY_WAIT_MS) {
                val value = model().lobby.value
                value.role == LobbyRole.ALONE && value.notice == R.string.mp_connection_full
            }
            assertNull(model().lobby.value.verification)
            assertEquals(1, model().lobby.value.players.size)
            compose.onNodeWithText(compose.activity.getString(R.string.mp_connection_full)).assertExists()
            journal.publish(
                "capacity_rejected",
                JSONObject().put("fullRejectionMs", SystemClock.elapsedRealtime() - started),
            )
        } else {
            journal.publish("capacity_watch")
        }
        scenario.await("all devices checked full rejection") { journal.marker("capacity").exists() }
        if (!config.isOverflow) {
            assertEquals(config.participantCount, model().lobby.value.players.size)
            assertNull(model().lobby.value.verification)
        }
        journal.screenshot("capacity")
        scenario.barrier(stage = "capacity_checked", marker = "capacity-complete")
    }

    private fun configureAndStart() {
        val mode = partyMode(config.scenario, config.mode)
        val expected = if (config.isSurvival) GameFormat.ALL_YOU_CAN_DRAW else GameFormat.POINTS_CHALLENGE
        if (config.isHost) {
            val label =
                if (expected == GameFormat.ALL_YOU_CAN_DRAW) R.string.all_you_can_draw else R.string.points_challenge
            compose.onNodeWithTag("multiplayer_settings_edit").performScrollTo().performClick()
            clickText(compose.activity.getString(label))
            compose.selectLobbyMode(mode)
            compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(
                SemanticsActions.SetProgress,
            ) {
                it(ROUND_PERCENT.toFloat())
            }
            compose.onNodeWithTag("multiplayer_settings_done").performScrollTo().performClick()
        }
        scenario.await("shared settings") {
            val settings = model().state.value.settings
            settings.format == expected && settings.mode == mode && settings.timePercent == ROUND_PERCENT
        }
        if (config.scenario == "settings") configureSettingsEndpoints()
        if (config.isHost) {
            scenario.await("all guests ready") {
                val lobby = model().lobby.value
                lobby.players.filter { it.id != lobby.selfId }.all { it.id in model().state.value.ready }
            }
            click("multiplayer_start")
        } else {
            click("multiplayer_ready")
        }
    }

    private fun configureSettingsEndpoints() {
        // The host edits the game in the settings popup: the rounds stepper, then optionally the time.
        fun hostSettings(roundCount: Int, percent: Int? = null) {
            if (!config.isHost) return
            compose.onNodeWithTag("multiplayer_settings_edit").performScrollTo().performClick()
            val current = model().state.value.settings.rounds
            val step = if (roundCount < current) R.string.mp_fewer_rounds else R.string.mp_more_rounds
            repeat(abs(roundCount - current)) {
                compose.onNodeWithContentDescription(compose.activity.getString(step)).performScrollTo().performClick()
                compose.waitForIdle()
            }
            if (percent != null) {
                compose.onNodeWithTag("round_duration").performScrollTo().performSemanticsAction(
                    SemanticsActions.SetProgress,
                ) {
                    it(percent.toFloat())
                }
            }
            compose.onNodeWithTag("multiplayer_settings_done").performScrollTo().performClick()
        }
        fun shared(roundCount: Int, percent: Int, stage: String) {
            scenario.await("shared settings $roundCount rounds / $percent%") {
                val settings = model().state.value.settings
                settings.mode == GameMode.EASY && settings.rounds == roundCount && settings.timePercent == percent
            }
            journal.publish(
                stage,
                JSONObject().put("configuredRounds", roundCount).put("configuredTimePercent", percent),
            )
            journal.screenshot(stage)
            scenario.barrier(stage = stage)
        }
        hostSettings(1, percent = 25)
        shared(roundCount = 1, percent = 25, stage = "settings_minimum")
        hostSettings(MultiplayerLimits.MAX_ROUNDS, percent = 200)
        shared(roundCount = MultiplayerLimits.MAX_ROUNDS, percent = 200, stage = "settings_maximum")
        hostSettings(1)
        shared(roundCount = 1, percent = 200, stage = "settings_final")
    }

    private fun model(): MultiplayerViewModel = checkNotNull(controller)

    private fun click(tag: String, scroll: Boolean = true) {
        val node = compose.onNodeWithTag(tag)
        if (scroll) node.performScrollTo()
        node.performClick()
    }

    private fun awaitFinalResultsUi() {
        compose.waitUntil(timeoutMillis = ACTIVITY_WAIT_MS) {
            val hasReveal = compose.onAllNodesWithTag("multiplayer_reveal").fetchSemanticsNodes().isNotEmpty()
            val hasOldNext = compose.onAllNodesWithTag("multiplayer_next").fetchSemanticsNodes().isNotEmpty()
            val hasReturn = compose.onAllNodesWithTag("multiplayer_return_lobby").fetchSemanticsNodes().isNotEmpty()
            hasReveal && !hasOldNext && (!config.isHost || hasReturn)
        }
        assertTag("multiplayer_reveal")
    }

    private fun assertTag(tag: String) {
        compose.onNodeWithTag(tag).assertExists()
    }

    private fun clickText(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private companion object {
        const val ROUND_PERCENT = 50
        const val ACTIVITY_WAIT_MS = 30_000L
        const val CAPACITY_WAIT_MS = 15_000L
    }
}

// The settings scenario measures the full 120-second timeout at 200% on every peer.
internal fun partyMode(scenario: String, requested: GameMode): GameMode =
    if (scenario == "settings") GameMode.EASY else requested

// The timer preview repeats the same level names as the difficulty chips.
internal fun ComposeTestRule.selectLobbyMode(mode: GameMode) {
    onNodeWithTag("mode_${mode.name.lowercase()}").performScrollTo().performClick()
}
