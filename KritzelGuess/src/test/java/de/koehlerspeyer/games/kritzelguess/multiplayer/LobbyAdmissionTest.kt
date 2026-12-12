/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyAdmissionTest {
    private val first = "00000000-0000-0000-0000-000000000001"
    private val second = "00000000-0000-0000-0000-000000000002"
    private val third = "00000000-0000-0000-0000-000000000003"

    private fun state(role: LobbyRole) =
        MultiplayerLobbyState(
            selfId = first,
            role = role,
            hostId = first,
            players = listOf(LobbyPlayer(id = first, name = "Host")),
        )

    @Test
    fun crossedRequestsChooseOneHost() {
        val isFirstAccepted =
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.JOINING),
                ownSession = first,
                identity =
                    EndpointIdentity(sessionId = second, name = "Second", playerId = second, targetSessionId = first),
                outgoingSession = second,
                isAdmissionPaused = false,
            )
        val isSecondAccepted =
            LobbyAdmission.acceptsFirstJoin(
                state =
                    state(LobbyRole.JOINING)
                        .copy(
                            selfId = second,
                            players = listOf(LobbyPlayer(id = second, name = "Second")),
                        ),
                ownSession = second,
                identity =
                    EndpointIdentity(sessionId = first, name = "First", playerId = first, targetSessionId = second),
                outgoingSession = first,
                isAdmissionPaused = false,
            )
        assertTrue(isFirstAccepted)
        assertFalse(isSecondAccepted)
    }

    @Test
    fun rejectUnrelatedCrossedJoin() {
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.JOINING),
                ownSession = first,
                identity =
                    EndpointIdentity(sessionId = third, name = "Third", playerId = third, targetSessionId = first),
                outgoingSession = second,
                isAdmissionPaused = false,
            ),
        )
    }

    @Test
    fun radiosOffBlockJoins() {
        val lobby = state(LobbyRole.ALONE).copy(radioIssue = NearbyRadioIssue.WIFI_OFF)
        assertFalse(lobby.isJoinAllowed)
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = lobby,
                ownSession = first,
                identity =
                    EndpointIdentity(sessionId = second, name = "Second", playerId = second, targetSessionId = first),
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
    }

    @Test
    fun pendingAndBackgroundLockJoin() {
        val request = EndpointIdentity(sessionId = second, name = "Second", playerId = second, targetSessionId = first)
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.ALONE),
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = true,
            ),
        )
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.ALONE),
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = true,
            ),
        )
        assertTrue(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.ALONE),
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
    }

    @Test
    fun checkMatchAndCapacityFirst() {
        val request = EndpointIdentity(sessionId = second, name = "Second", playerId = second, targetSessionId = first)
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.HOST).copy(isInMatch = true),
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
        val full = state(LobbyRole.HOST).copy(players = List(4) { LobbyPlayer(id = "Player$it", name = "Player") })
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = full,
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
    }

    @Test
    fun rejectJoinsAsGuestOrClosed() {
        val request = EndpointIdentity(sessionId = second, name = "Second", playerId = second, targetSessionId = first)
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.GUEST),
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.CLOSED),
                ownSession = first,
                identity = request,
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
    }

    @Test
    fun rejectDuplicateIdentity() {
        assertFalse(
            LobbyAdmission.acceptsFirstJoin(
                state = state(LobbyRole.ALONE),
                ownSession = first,
                identity =
                    EndpointIdentity(sessionId = second, name = "Impostor", playerId = first, targetSessionId = first),
                outgoingSession = null,
                isAdmissionPaused = false,
            ),
        )
    }
}
