/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Tests session shutdown without opening the permission-request UI or connecting to another device. */
class ParentSessionPermissionTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(PlayTogetherAccessRule(isAllowed = true)).around(compose)
    private val store = ViewModelStore()

    @After
    fun cleanup() {
        compose.runOnIdle { store.clear() }
    }

    @Test
    fun revocationStopsActiveSession() {
        val controller = openSession()
        compose.runOnIdle { assertEquals(LobbyRole.ALONE, controller.lobby.value.role) }
        revoke()
        compose.waitUntil(5000) { controller.lobby.value.role == LobbyRole.CLOSED }
        compose.runOnIdle {
            controller.open()
            controller.backToLobbyAfterDefeat()
            controller.session.open()
            assertEquals(LobbyRole.CLOSED, controller.lobby.value.role)
        }
    }

    @Test
    fun delayedReopenNeedsPermission() {
        val controller = openSession()
        compose.runOnIdle {
            controller.leave()
            controller.open()
            assertEquals(LobbyRole.CLOSED, controller.lobby.value.role)
        }
        revoke()
        val deadline = SystemClock.uptimeMillis() + NearbyLimits.DISCONNECT_DRAIN_MS + 500
        compose.waitUntil(5000) { SystemClock.uptimeMillis() >= deadline }
        compose.runOnIdle { assertEquals(LobbyRole.CLOSED, controller.lobby.value.role) }
    }

    private fun openSession(): MultiplayerViewModel {
        lateinit var controller: MultiplayerViewModel
        compose.runOnIdle {
            val game = ViewModelProvider(compose.activity)[GameViewModel::class.java]
            controller = MultiplayerViewModel(compose.activity, game)
            store.put("parent-session", controller)
            controller.open()
        }
        return controller
    }

    private fun revoke() = runBlocking {
        ParentControlsRepository(compose.activity)
            .save(
                pin = "732946",
                isNearbyEnabled = false,
                isSharingEnabled = false,
            )
    }
}
