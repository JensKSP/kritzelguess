/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

internal class LocalE2eConfig(args: Bundle) {
    val role = requireNotNull(args.getString("role"))
    val scenario = requireNotNull(args.getString("case"))
    val runId = requireNotNull(args.getString("runId"))
    val isHost = role == "host"
    val isSurvival = scenario == "survival"
    val isIsolation = scenario == "isolation"
    // A lobby carries its host's name, so the run ID in every name keeps this run apart from older lobbies.
    val hostLobbyName = name("host")
    val prefix = "$runId-$scenario"

    init {
        require(role in setOf("host", "guest"))
        require(scenario in setOf("points", "survival", "isolation"))
        require(runId.matches(Regex("[a-zA-Z0-9_-]{1,16}")))
        require(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".qa")) {
            "The two-device harness must never run against the user's production application"
        }
    }

    fun name(peer: String = role): String = "$peer-$runId".take(NearbyLimits.NICKNAME_CHARACTERS)
}

/** Machine-readable milestones let the host compare physical devices before authorizing confirmation. */
internal class LocalE2eJournal(
    private val config: LocalE2eConfig,
    private val controller: () -> MultiplayerViewModel?,
) {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.filesDir, "e2e").also { check(it.exists() || it.mkdirs()) }
    private val milestones = linkedSetOf<String>()
    private val rounds = JSONArray()
    private var verificationCode = ""

    fun marker(name: String): File = File(directory, "${config.prefix}-$name")

    fun publish(stage: String, extra: JSONObject = JSONObject()) {
        milestones += stage
        if (extra.has("verificationCode")) verificationCode = extra.getString("verificationCode")
        val data =
            snapshot()
                .put("stage", stage)
                .put("milestones", JSONArray(milestones.toList()))
                .put("rounds", rounds)
                .put("verificationCode", verificationCode)
        extra.keys().forEach { key -> data.put(key, extra.get(key)) }
        val text = data.toString()
        val temporary = File(directory, "${config.prefix}-${config.role}.tmp")
        temporary.writeText(text)
        check(temporary.renameTo(File(directory, "${config.prefix}-${config.role}.json")))
        File(directory, "${config.prefix}-${config.role}.jsonl").appendText(text + "\n")
        Log.i("KGLocalE2E", text)
    }

    fun snapshot(): JSONObject {
        val data =
            JSONObject()
                .put("role", config.role)
                .put("case", config.scenario)
                .put("runId", config.runId)
                .put("elapsedRealtimeMs", SystemClock.elapsedRealtime())
                .put("model", Build.MODEL)
                .put("manufacturer", Build.MANUFACTURER)
                .put("apiLevel", Build.VERSION.SDK_INT)
                .put("processId", Process.myPid())
        controller()?.let { active ->
            captureLobby(data, active)
            captureGame(data, active)
            captureInference(data, active)
            captureMatch(data, active)
        }
        return data
    }

    private fun captureLobby(data: JSONObject, active: MultiplayerViewModel) {
        val lobby = active.lobby.value
        data
            .put("selfId", lobby.selfId)
            .put("hostId", lobby.hostId)
            .put("lobbyRole", lobby.role.name)
            .put("isIsolated", lobby.isIsolated)
            .put("isDefeated", lobby.isDefeated)
            .put("isMigrating", lobby.isMigrating)
            .put("hostEpoch", lobby.hostEpoch)
            .put("missingPlayerIds", JSONArray(lobby.missingPlayerIds.toList()))
            .put("lobbyNotice", lobby.notice)
            .put("lobbyName", lobby.lobbyName)
            .put(
                "members",
                JSONArray(
                    lobby.players.map {
                        JSONObject().put("id", it.id).put("name", it.name).put("connected", it.isConnected)
                    },
                ),
            )
    }

    private fun captureGame(data: JSONObject, active: MultiplayerViewModel) {
        val ui = active.state.value
        val game = active.game.state.value
        data
            .put("localPhase", game.phase.name)
            .put("isDemo", game.isDemo)
            .put("isLoading", game.isLoading)
            .put("modelError", game.error)
            .put("clockOffsetMs", ui.clockOffsetMs)
            .put("clockUncertaintyMs", ui.clockUncertaintyMs)
            .put("localElapsedMs", game.elapsedMilliseconds)
            .put(
                "guesses",
                JSONArray(
                    game.guessHistory.map {
                        JSONObject().put("label", it.label).put("atMs", it.elapsedMilliseconds)
                    },
                ),
            )
            .put(
                "replays",
                JSONArray(
                    ui.replays.map { (id, replay) ->
                        JSONObject()
                            .put("playerId", id)
                            .put("events", replay.events.size)
                            .put("durationMs", replay.durationMs)
                            .put("incomplete", replay.isIncomplete)
                    },
                ),
            )
    }

    private fun captureInference(data: JSONObject, active: MultiplayerViewModel) {
        val game = active.game.state.value
        data
            .put("guessAttempts", game.guessAttempts)
            .put("nextGuessAtMs", game.nextGuessAtMs)
            .put("pendingGuesses", JSONArray(game.pendingGuesses.map { it.label }))
            .put("drawingRevision", game.drawingRevision)
            .put("drawingEditEpoch", game.editEpoch)
            .put("isDrawingEnabled", game.isDrawingEnabled)
            .put("isLocalPaused", game.isPaused)
            .put("isDocumentEmpty", active.game.document.isEmpty)
    }

    private fun captureMatch(data: JSONObject, active: MultiplayerViewModel) {
        val match = active.state.value.match ?: return
        data.put("matchId", match.matchId).put("phase", match.phase.name).put("matchFinished", match.isMatchFinished)
        match.round?.let { round ->
            data
                .put("round", round.number)
                .put("targetId", round.targetId)
                .put("recognizedCount", round.recognizedCount)
                .put("startsAtMs", round.startsAtMs)
                .put("durationMs", round.durationMs)
                .put("finalized", round.isFinalized)
        }
    }

    fun recordRound(round: MultiplayerRound, observedMs: Long) {
        rounds.put(
            JSONObject()
                .put("number", round.number)
                .put("targetId", round.targetId)
                .put("recognizedCount", round.recognizedCount)
                .put("showExample", round.isExampleShown)
                .put("observedEndMs", observedMs)
                .put("durationMs", round.durationMs)
                .put(
                    "results",
                    JSONArray(
                        round.results.map { result ->
                            JSONObject()
                                .put("playerId", result.playerId)
                                .put("outcome", result.outcome.name)
                                .put("elapsedMs", result.elapsedMs)
                                .put("points", result.points)
                        },
                    ),
                ),
        )
    }

    fun screenshot(name: String) {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        try {
            File(directory, "${config.prefix}-${config.role}-$name.png").outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output))
            }
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val PNG_QUALITY = 100
    }
}

internal fun File.readTextOrNull(): String? = if (exists()) readText().trim() else null
