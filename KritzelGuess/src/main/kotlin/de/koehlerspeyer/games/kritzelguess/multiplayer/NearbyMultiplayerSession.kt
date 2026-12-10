/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.multiplayer

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.nearby.Nearby
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Main-thread session owner; foreground service keeps established connections alive. */
@Suppress(
    "TooManyFunctions",
) // Explicit lobby event surface; radio, protocol, authentication and queueing are split by responsibility.
@SuppressLint("MissingPermission", "StaticFieldLeak") // Singleton receives applicationContext exclusively.
internal class NearbyMultiplayerSession private constructor(internal val context: Context) {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val playerNames = PlayerRepository(context)
    internal val mutableState = MutableStateFlow(MultiplayerLobbyState(UUID.randomUUID().toString()))
    val state = mutableState.asStateFlow()
    internal val mutableMessages = MutableSharedFlow<MultiplayerMessage>(extraBufferCapacity = 128)
    val messages = mutableMessages.asSharedFlow()
    internal val client by lazy { Nearby.getConnectionsClient(context) }
    internal val diagnostics = NearbyDiagnostics(this)
    internal val handshake = NearbyHandshake(this)
    internal val protocol = LobbyProtocol(this)
    internal val outbox = NearbyOutbox(this)
    internal val radio = NearbySessionRadio(this)
    internal val found = mutableMapOf<String, FoundEndpoint>()
    internal val peerEndpoints = mutableMapOf<String, String>()
    internal val endpointPlayers = mutableMapOf<String, String>()
    internal val lastSeen = mutableMapOf<String, Long>()
    internal val disconnectedAt = mutableMapOf<String, Long>()
    internal val secrets = mutableMapOf<String, ByteArray>()
    internal val revoked = mutableSetOf<String>()
    internal var ownSessionId = UUID.randomUUID().toString()
    internal var hostSessionId: String? = null
    internal var target: FoundEndpoint? = null
    internal var reconnectSecret: ByteArray? = null
    internal var reconnectStartedAt: Long? = null
    internal var isForeground = true
    internal var joinRequestedAt: Long? = null
    internal var isolatedAt: Long? = null
    private var closingUntil = 0L
    private var renaming: Job? = null

    // The advertised name or symbol no longer matches the profile.
    private var isAdvertisementStale = false

    init {
        scope.launch {
            while (true) {
                delay(NearbyLimits.DISCONNECT_DRAIN_MS)
                if (state.value.role != LobbyRole.CLOSED) tickSession()
            }
        }
    }

    fun open() {
        // Also guard delayed reopen callbacks after a parent revokes permission.
        if (!ParentControlsRepository(context).read().isNearbyEnabled || state.value.role != LobbyRole.CLOSED) return
        if (closingUntil > now()) {
            scope.launch {
                delay(closingUntil - now() + NearbyLimits.REOPEN_DELAY_MARGIN_MS)
                open()
            }
            return
        }
        val isAvailable =
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        // The same name as Player 1 in games on this device; the lobby is shown as that player's lobby.
        val nickname =
            LobbyWire.safeName(
                    value = playerNames.firstName(),
                    maxBytes = NearbyLimits.NAME_BYTES,
                    maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
                )
                .ifBlank { context.getString(R.string.player_number, 1) }
        val symbol = PlayerSymbol.fromSaved(playerNames.nearbySymbol())
        diagnostics.reset()
        // A fresh session advertises the current profile from the start.
        isAdvertisementStale = false
        ownSessionId = UUID.randomUUID().toString()
        val selfId = UUID.randomUUID().toString()
        publishState(
            state.value.copy(
                selfId = selfId,
                role = LobbyRole.ALONE,
                nickname = nickname,
                symbol = symbol,
                hostId = selfId,
                players = listOf(LobbyPlayer(id = selfId, name = nickname, symbol = symbol)),
                isAvailable = isAvailable,
                notice = if (isAvailable) state.value.notice else R.string.mp_connection_unavailable,
            ),
        )
        startRadio()
    }

    fun close() {
        if (state.value.role == LobbyRole.CLOSED) return
        outbox.clearReplays()
        val packet = LobbyWire.packet(if (state.value.isHost) LobbyWire.CLOSE else LobbyWire.LEAVE)
        peerEndpoints.values.toList().forEach { sendPacket(it, packet) }
        secrets.clear()
        reconnectSecret = null
        revoked.clear()
        stopRadio()
        val generation = radio.generation
        closingUntil = now() + NearbyLimits.DISCONNECT_DRAIN_MS
        scope.launch {
            delay(NearbyLimits.DISCONNECT_DRAIN_MS)
            if (generation == radio.generation) {
                client.stopAllEndpoints()
                outbox.clear()
            }
            closingUntil = 0
        }
        peerEndpoints.clear()
        endpointPlayers.clear()
        lastSeen.clear()
        disconnectedAt.clear()
        found.clear()
        handshake.clear()
        target = null
        hostSessionId = null
        reconnectStartedAt = null
        isolatedAt = null
        joinRequestedAt = null
        publishState(
            MultiplayerLobbyState(state.value.selfId, nickname = state.value.nickname, symbol = state.value.symbol),
        )
        NearbySessionService.stop(context)
    }

    fun join(lobbyId: String) {
        if (!state.value.isJoinAllowed) return
        val endpoint = found[lobbyId] ?: return
        target = endpoint
        joinRequestedAt = now()
        publishState(state.value.copy(role = LobbyRole.JOINING, notice = null))
        // Retain advertising until the verified guest role commits, allowing crossed joins.
        request(endpoint, false)
    }

    fun confirmConnection(accept: Boolean) {
        handshake.confirm(accept)
    }

    fun setNickname(name: String) {
        val clean =
            LobbyWire.safeName(
                value = name,
                maxBytes = NearbyLimits.NAME_BYTES,
                maxCharacters = NearbyLimits.NICKNAME_CHARACTERS,
            )
        if (clean.isBlank()) return
        playerNames.saveFirstName(clean)
        publishState(
            state.value.copy(
                nickname = clean,
                players = state.value.players.map { if (it.id == state.value.selfId) it.copy(name = clean) else it },
            ),
        )
        announceProfile()
    }

    /**
     * Picks this player's symbol. Symbols other players wear cannot be picked; a guest asks the host, who keeps the old
     * symbol if someone else got there first. Symbols stay fixed during a match.
     */
    fun setSymbol(symbol: PlayerSymbol) {
        val value = state.value
        if (value.isInMatch || symbol in value.takenSymbols) return
        playerNames.saveNearbySymbol(symbol.name)
        val isOwnRoster = value.role != LobbyRole.GUEST
        publishState(
            value.copy(
                symbol = symbol,
                players =
                    if (isOwnRoster) {
                        value.players.map { if (it.id == value.selfId) it.copy(symbol = symbol) else it }
                    } else {
                        value.players
                    },
            ),
        )
        announceProfile()
    }

    private fun announceProfile() {
        val value = state.value
        if (value.role == LobbyRole.ALONE) {
            readvertise()
        } else if (value.isHost) {
            // Connected lobbies keep their advertisement; it catches up once the host is alone again.
            isAdvertisementStale = true
            protocol.broadcastRoster()
        } else if (value.role == LobbyRole.GUEST) {
            peerEndpoints[value.hostId]?.let { endpoint ->
                sendPacket(
                    endpoint,
                    LobbyWire.packet(LobbyWire.NAME) {
                        writeUTF(value.nickname)
                        writeByte(value.symbol.ordinal)
                    },
                )
            }
        }
    }

    fun kick(playerId: String) {
        if (!state.value.isHost || playerId == state.value.selfId) return
        secrets.remove(playerId)
        revoked.add(playerId)
        disconnectedAt.remove(playerId)
        val endpoint = peerEndpoints.remove(playerId)
        publishState(state.value.copy(players = state.value.players.filterNot { it.id == playerId }))
        protocol.broadcastRoster()
        if (endpoint != null) {
            endpointPlayers.remove(endpoint)
            sendPacket(endpoint, LobbyWire.packet(LobbyWire.REMOVE))
            scope.launch {
                delay(NearbyLimits.DISCONNECT_DRAIN_MS)
                client.disconnectFromEndpoint(endpoint)
            }
        }
        restoreAlone()
    }

    /** Clears a shown connection notice once the player has acknowledged it. */
    fun dismissNotice() {
        if (state.value.notice != null) publishState(state.value.copy(notice = null))
    }

    fun setInMatch(isInMatch: Boolean) {
        if (!isInMatch) outbox.clearReplays()
        publishState(state.value.copy(isInMatch = isInMatch))
        if (isInMatch) handshake.cancelNewAdmissions() else restoreAlone()
        refreshConnectivity()
        if (state.value.isHost) protocol.broadcastRoster()
    }

    fun sendToHost(payload: ByteArray, lowPriority: Boolean = false) {
        if (state.value.isHost) {
            mutableMessages.tryEmit(MultiplayerMessage(state.value.selfId, payload.copyOf()))
        } else {
            state.value.hostId?.let { sendToPlayer(it, payload, lowPriority) }
        }
    }

    fun sendToPlayer(playerId: String, payload: ByteArray, lowPriority: Boolean = false) {
        require(payload.size <= LobbyWire.MAX_APPLICATION_BYTES)
        peerEndpoints[playerId]?.let { endpoint ->
            sendPacket(
                endpoint,
                LobbyWire.packet(LobbyWire.APPLICATION) {
                    writeInt(payload.size)
                    write(payload)
                },
                lowPriority,
            )
        }
    }

    fun broadcast(payload: ByteArray, lowPriority: Boolean = false) {
        if (state.value.isHost) peerEndpoints.keys.toList().forEach { sendToPlayer(it, payload, lowPriority) }
    }

    // Nearby carries the lobby name and symbol in the advertisement, so a change needs a new one once typing pauses.
    private fun readvertise() {
        isAdvertisementStale = true
        renaming?.cancel()
        renaming = scope.launch {
            delay(RENAME_SETTLE_MS)
            // A join request waiting for an answer postpones the restart; resumeStaleAdvertisement picks it up.
            if (isAdvertisementStale && state.value.isJoinAllowed) {
                isAdvertisementStale = false
                stopRadio()
                startRadio()
            }
        }
    }

    /** Sends a rename or symbol change that a join request or a connected lobby held back, once joins are open. */
    internal fun resumeStaleAdvertisement() {
        if (isAdvertisementStale && state.value.isJoinAllowed && renaming?.isActive != true) readvertise()
    }

    fun setForeground(isForeground: Boolean) {
        this.isForeground = isForeground
        if (!isForeground) {
            handshake.cancelNewAdmissions()
            if (state.value.role == LobbyRole.JOINING) joinFailed()
            if (state.value.role == LobbyRole.ALONE) stopRadio()
        } else {
            startRadio()
        }
    }

    internal fun request(endpoint: FoundEndpoint, isReconnect: Boolean) {
        if (handshake.pending.containsKey(endpoint.endpointId) || endpoint.endpointId in handshake.awaitingDisconnect) {
            return
        }
        val value = state.value
        val info =
            LobbyWire.request(
                EndpointIdentity(
                    sessionId = ownSessionId,
                    name = value.nickname,
                    playerId = value.selfId,
                    targetSessionId = endpoint.sessionId,
                    isReconnect = isReconnect,
                    symbol = value.ownSymbol,
                ),
            )
        client.requestConnection(info, endpoint.endpointId, handshake.lifecycle).addOnFailureListener { failure ->
            logNearbyFailure("request", failure)
            if (!isReconnect && state.value.role == LobbyRole.JOINING) joinFailed()
        }
    }

    internal fun startRadio() {
        radio.start()
    }

    internal fun stopDiscovery() {
        radio.stopDiscovery()
    }

    internal fun stopAdvertising() {
        radio.stopAdvertising()
    }

    private fun stopRadio() {
        radio.stop()
    }

    internal fun refreshConnectivity() = refreshSessionConnectivity()

    internal fun now(): Long = SystemClock.elapsedRealtime()

    internal fun dropConnection(endpoint: String, cause: NearbyDropCause = NearbyDropCause.REQUESTED) {
        diagnostics.localDrop(endpoint = endpoint, cause = cause)
        handshake.awaitingDisconnect.add(endpoint)
        client.disconnectFromEndpoint(endpoint)
        protocol.disconnected(endpoint)
    }

    internal fun notice(resource: Int) {
        publishState(state.value.copy(notice = resource))
    }

    internal fun sendPacket(endpoint: String, bytes: ByteArray, lowPriority: Boolean = false) {
        outbox.offer(endpoint, bytes, lowPriority)
    }

    internal fun joinFailed(reason: Int = R.string.mp_connection_rejected) {
        target = null
        joinRequestedAt = null
        handshake.clear()
        publishState(
            state.value.copy(
                role = LobbyRole.ALONE,
                verification = null,
                notice = reason,
            ),
        )
        startRadio()
    }

    internal fun restoreAlone() {
        val isOnlyLocalPlayer = state.value.players.size == 1 && disconnectedAt.isEmpty()
        val isLobbySession = !state.value.isInMatch && !state.value.isDefeated
        if (state.value.isHost && isOnlyLocalPlayer && isLobbySession) {
            publishState(state.value.copy(role = LobbyRole.ALONE))
            NearbySessionService.stop(context)
            startRadio()
        }
    }

    companion object {
        @Volatile private var instance: NearbyMultiplayerSession? = null

        fun get(context: Context): NearbyMultiplayerSession =
            instance
                ?: synchronized(this) {
                    instance ?: NearbyMultiplayerSession(context.applicationContext).also { instance = it }
                }
    }
}

internal data class FoundEndpoint(
    val endpointId: String,
    val sessionId: String,
    val name: String,
    val hostId: String = "",
    val symbol: PlayerSymbol = PlayerSymbol.HAT,
)

// Long enough to skip the keystrokes of one word, short enough that others see the new name quickly.
private const val RENAME_SETTLE_MS = 800L
