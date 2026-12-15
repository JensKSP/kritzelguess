/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.multiplayer

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import de.koehlerspeyer.games.kritzelguess.data.TargetRepository
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingReplay
import de.koehlerspeyer.games.kritzelguess.drawing.ReplayMemoryBudget
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyMultiplayerSession
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal data class MultiplayerUiState(
    val settings: MultiplayerSettings = MultiplayerSettings(),
    val ready: Set<String> = emptySet(),
    val match: MultiplayerMatchState? = null,
    val replays: Map<String, DrawingReplay> = emptyMap(),
    val notice: Int? = null,
    val clockOffsetMs: Long = 0,
    val clockUncertaintyMs: Long = Long.MAX_VALUE,
    val isPreparationTimedOut: Boolean = false,
    val isConnectionDefeat: Boolean = false,
    val missingPlayerNames: List<String> = emptyList(),
)

/** Activity-retained coordinator; Nearby's process owner maintains the actual peer links. */
@Suppress("TooManyFunctions") // Explicit lobby, wire and game event surface; codecs and replay queues are separate.
internal class MultiplayerViewModel(
    context: Context,
    val game: GameViewModel,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    internal val replayDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val appContext = context.applicationContext
    private val preferences = PlayPreferences(appContext)
    val session = NearbyMultiplayerSession.get(appContext)
    val lobby = session.state
    internal val mutableState = MutableStateFlow(MultiplayerUiState())
    val state = mutableState.asStateFlow()
    private var isOpened = false
    internal var engine: MultiplayerMatchEngine? = null
    internal val prepared = mutableSetOf<String>()
    internal val scheduleAcks = mutableSetOf<String>()
    internal var preparedKey = ""
    internal var reportedReadyKey = ""
    internal var startedKey = ""
    internal var rosterKey = ""
    internal val recovery = MultiplayerRecoveryState()
    internal var knownHostId: String? = null
    internal var knownHostEpoch = 0L
    internal val knownPlayerNames = mutableMapOf<String, String>()
    private var lastPing = 0L
    internal var lastResult = 0L
    internal var pendingDrawing: MatchDrawing? = null
    internal var lastReplay = 0L
    internal var lastReplayVersion = -1L
    internal var isLastReplayFinished = false
    internal var lastPreparedReport = 0L
    internal var lastScheduleAck = 0L
    internal val resultCache = MultiplayerResultCache(appContext)
    internal var hostFingerprint = ""
    internal var isReplayEncoding = false
    private val targets = mutableMapOf<DrawingDifficulty, TargetRepository>()
    private var randomDifficulties: List<DrawingDifficulty> = emptyList()
    internal val fingerprint = viewModelScope.async(ioDispatcher) { multiplayerFingerprint(appContext) }
    internal val replayTransfer =
        MultiplayerReplayTransfer(selfId = { lobby.value.selfId }, send = ::send) { id, replay ->
            mutableState.value = state.value.copy(replays = ReplayMemoryBudget.retain(state.value.replays, id, replay))
        }

    init {
        viewModelScope.launch { lobby.collect { if (isOpened) membershipChanged(it) } }
        viewModelScope.launch { session.messages.collect { if (isOpened) receivePacket(it.senderId, it.payload) } }
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                if (isOpened) tick()
            }
        }
    }

    fun open() {
        if (isOpened) return
        isOpened = true
        if (state.value.match == null) mutableState.value = MultiplayerUiState(settings = preferences.lobbySettings())
        if (resultCache.hasAbandonedMatch && state.value.match == null) {
            val checkpoint = resultCache.load()
            mutableState.value =
                state.value.copy(
                    match = checkpoint,
                    isConnectionDefeat = true,
                    missingPlayerNames = resultCache.missingNames(checkpoint),
                )
        } else {
            session.open()
        }
        viewModelScope.launch {
            fingerprint.await()
            if (lobby.value.isHost) broadcastLobby()
        }
    }

    fun leave() {
        resultCache.clearActiveMarker()
        isOpened = false
        engine = null
        session.close()
        game.leaveNetworkRound()
        game.restorePlayDefaults(preferences.load())
        mutableState.value = MultiplayerUiState()
        resetRoundTracking()
        recovery.isActive = false
        recovery.checkpoints.clear()
        rosterKey = ""
        hostFingerprint = ""
    }

    fun backToLobbyAfterDefeat() {
        resetMatch()
        session.close()
        rosterKey = ""
        hostFingerprint = ""
        knownPlayerNames.clear()
        recovery.isActive = false
        session.open()
    }

    fun settings(value: MultiplayerSettings) {
        if (!(lobby.value.isHost || lobby.value.isJoinAllowed) || state.value.match != null) return
        val selected =
            if (state.value.settings.format == value.format) {
                value
            } else {
                value.copy(mode = preferences.load().modes.getValue(value.format))
            }
        if (selected == state.value.settings) return
        preferences.saveLobby(selected)
        mutableState.value = state.value.copy(settings = selected, ready = emptySet())
        broadcastLobby()
    }

    fun ready() {
        viewModelScope.launch { updateReady(fingerprint.await()) }
    }

    private fun updateReady(ownFingerprint: String) {
        if (!isOpened) return
        if (hostFingerprint.isNotEmpty() && hostFingerprint != ownFingerprint) {
            mutableState.value = state.value.copy(notice = R.string.mp_incompatible)
        } else {
            val isNextReady = lobby.value.selfId !in state.value.ready
            if (lobby.value.isHost) {
                markReady(lobby.value.selfId, isNextReady)
            } else {
                session.sendToHost(
                    MultiplayerAppWire.encode(
                        MultiplayerPacket(
                            type = MultiplayerPacketType.READY,
                            value = if (isNextReady) 1 else 0,
                            payload = ownFingerprint.toByteArray(),
                        ),
                    ),
                )
            }
        }
    }

    fun start() {
        val members = lobby.value.players
        val isHosting = state.value.match == null && fingerprint.isCompleted && lobby.value.isHost
        val isSufficient = members.size >= MultiplayerLimits.MIN_PLAYERS
        val isPeersReady = members.all { it.isConnected && (it.id == lobby.value.selfId || it.id in state.value.ready) }
        if (!isHosting || !isSufficient || !isPeersReady) {
            return
        }
        targets.clear()
        randomDifficulties = emptyList()
        engine =
            MultiplayerMatchEngine(
                matchId = UUID.randomUUID().toString(),
                settings = state.value.settings,
                players = members.map { MultiplayerMatchPlayer(id = it.id, name = it.name, symbol = it.symbol) },
                hostEpoch = lobby.value.hostEpoch,
                hostPlayerId = lobby.value.selfId,
            )
        session.setInMatch(true)
        prepareNextRound()
    }

    fun next() {
        val match = state.value.match ?: return
        if (match.isMatchFinished) {
            if (match.phase == MultiplayerMatchPhase.REVEAL) {
                if (lobby.value.isHost) {
                    engine?.run { publish(showMatchResults()) }
                } else {
                    mutableState.value = state.value.copy(match = match.copy(phase = MultiplayerMatchPhase.COMPLETE))
                }
            }
            return
        }
        if (lobby.value.isHost) {
            markReady(lobby.value.selfId, true)
            maybeAdvance()
        } else {
            session.sendToHost(
                MultiplayerAppWire.encode(
                    MultiplayerPacket(
                        type = MultiplayerPacketType.NEXT_READY,
                        matchId = match.matchId,
                        round = match.round?.number ?: 0,
                        value = 1,
                    ),
                ),
            )
        }
    }

    fun returnToLobby() {
        if (!lobby.value.isHost) return
        session.broadcast(MultiplayerAppWire.encode(MultiplayerPacket(type = MultiplayerPacketType.RETURN_LOBBY)))
        resetMatch()
        broadcastLobby()
    }

    fun retryPreparation() {
        val match = state.value.match ?: return
        if (match.phase !in setOf(MultiplayerMatchPhase.PREPARING, MultiplayerMatchPhase.COUNTDOWN)) return
        mutableState.value = state.value.copy(isPreparationTimedOut = false, notice = null)
        reportedReadyKey = ""
        lastPreparedReport = 0L
        if (lobby.value.isHost) {
            engine?.renewPreparationDeadline(sessionNowMs())
            engine?.cancelRound()
            prepareNextRound()
        } else {
            if (game.state.value.error != null) game.retry()
            mutableState.value = state.value.copy(clockUncertaintyMs = Long.MAX_VALUE)
            session.sendToHost(MultiplayerAppWire.encode(MultiplayerPacket(type = MultiplayerPacketType.STATE_REQUEST)))
        }
    }

    internal fun broadcastLobby() {
        if (!lobby.value.isHost || !fingerprint.isCompleted) return
        viewModelScope.launch {
            val configuration =
                MultiplayerLobbyConfiguration(
                    settings = state.value.settings,
                    ready = state.value.ready,
                    fingerprint = fingerprint.await(),
                )
            val match = state.value.match
            session.broadcast(
                MultiplayerAppWire.encode(
                    MultiplayerPacket(
                        type = MultiplayerPacketType.LOBBY,
                        matchId = match?.matchId.orEmpty(),
                        round = match?.round?.number ?: 0,
                        value = match?.round?.startsAtMs ?: 0,
                        payload = MultiplayerAppWire.encodeLobby(configuration),
                    ),
                ),
            )
        }
    }

    internal fun markReady(id: String, ready: Boolean) {
        mutableState.value = state.value.copy(ready = if (ready) state.value.ready + id else state.value.ready - id)
        broadcastLobby()
    }

    internal fun prepareNextRound() {
        val current = engine ?: return
        val number = (current.state.round?.number ?: 0) + if (current.state.round?.isFinalized != false) 1 else 0
        val retryDifficulty = current.state.round?.takeIf { !it.isFinalized }?.difficulty
        val difficulty =
            retryDifficulty
                ?: when (current.state.settings.mode) {
                    GameMode.INCREASING -> {
                        DrawingDifficulty.entries[(number - 1) % DrawingDifficulty.entries.size]
                    }
                    GameMode.RANDOM -> {
                        if (randomDifficulties.isEmpty()) randomDifficulties = DrawingDifficulty.entries.shuffled()
                        randomDifficulties.first().also { randomDifficulties = randomDifficulties.drop(1) }
                    }
                    GameMode.EASY,
                    GameMode.MEDIUM,
                    GameMode.DIFFICULT -> {
                        checkNotNull(current.state.settings.mode.fixedModel)
                    }
                }
        val repository =
            targets.getOrPut(difficulty) {
                val pool =
                    appContext.assets.open("ml/${difficulty.name.lowercase()}.txt").bufferedReader().use {
                        it.readLines().filter(String::isNotBlank)
                    }
                TargetRepository(pool)
            }
        prepared.clear()
        scheduleAcks.clear()
        mutableState.value =
            state.value.copy(ready = emptySet(), replays = emptyMap(), isPreparationTimedOut = false, notice = null)
        publish(
            current.prepareRound(targetId = repository.nextTarget(), difficulty = difficulty, nowMs = sessionNowMs()),
        )
    }

    internal fun publish(match: MultiplayerMatchState) {
        applyMatch(match)
        session.broadcast(
            MultiplayerAppWire.encode(
                MultiplayerPacket(
                    type = MultiplayerPacketType.MATCH,
                    matchId = match.matchId,
                    payload = MultiplayerGameCodec.encodeState(match),
                ),
            ),
        )
    }

    private fun tick() {
        val localNow = SystemClock.elapsedRealtime()
        if (lobby.value.role == LobbyRole.GUEST && localNow - lastPing >= PING_MS) {
            lastPing = localNow
            session.sendToHost(
                MultiplayerAppWire.encode(MultiplayerPacket(type = MultiplayerPacketType.PING, value = localNow)),
            )
        }
        advanceRecovery(localNow)
        state.value.match?.let { current ->
            prepareLocal(current)
            if (current.phase == MultiplayerMatchPhase.COUNTDOWN && localNow - lastScheduleAck >= ACK_RETRY_MS) {
                acknowledgeSchedule(current)
            }
            hostTick(sessionNowMs())
            reportLocalResult(sessionNowMs())
            captureReplay(localNow)
            replayTransfer.tick(localNow, replayPeers())
        }
    }

    internal fun maybeAdvance() {
        val current = engine ?: return
        val match = current.state
        val isReveal = match.phase == MultiplayerMatchPhase.REVEAL && !match.isMatchFinished && !match.isPaused
        if (!isReveal || requiresConnectionPause(match)) return
        val isPlaybackOver =
            match.phaseDeadlineAtMs?.let {
                sessionNowMs() >= it
            } == true
        val areConnected = match.activePlayers.all { it.isConnected }
        val areReady = match.activePlayers.all { it.id in state.value.ready }
        if (areConnected && (isPlaybackOver || areReady)) {
            prepareNextRound()
        }
    }

    internal fun replayPeers(): List<String> =
        if (lobby.value.isHost) {
            lobby.value.players.filter { it.isConnected && it.id != lobby.value.selfId }.map { it.id }
        } else {
            listOfNotNull(lobby.value.hostId)
        }

    internal fun send(id: String, packet: MultiplayerPacket) =
        session.sendToPlayer(
            id,
            MultiplayerAppWire.encode(packet),
            lowPriority = packet.type == MultiplayerPacketType.REPLAY,
        )

    internal fun resetMatch() {
        resultCache.clearActiveMarker()
        engine = null
        game.leaveNetworkRound()
        session.setInMatch(false)
        mutableState.value = MultiplayerUiState(settings = state.value.settings)
        resetRoundTracking()
    }

    private fun resetRoundTracking() {
        pendingDrawing = null
        replayTransfer.reset(id = "", number = 0)
        preparedKey = ""
        reportedReadyKey = ""
        startedKey = ""
        prepared.clear()
        scheduleAcks.clear()
    }

    internal fun cacheMatch(match: MultiplayerMatchState) = resultCache.store(match, lobby.value.selfId)

    override fun onCleared() {
        if (isOpened) {
            session.close()
        }
    }

    private companion object {
        const val ACK_RETRY_MS = 500L
        const val TICK_MS = 50L
        const val PING_MS = 1_000L
    }
}
