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
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerRound
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.NearbyLimits
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

internal class LocalPartyConfig(args: Bundle) {
    val role = requireNotNull(args.getString("role"))
    val scenario = requireNotNull(args.getString("case"))
    val runId = requireNotNull(args.getString("runId"))
    val participantCount = requireNotNull(args.getString("players", "4")).toInt()
    val mode =
        when (args.getString("mode", "easy")) {
            "easy" -> GameMode.EASY
            "medium" -> GameMode.MEDIUM
            "difficult" -> GameMode.DIFFICULT
            "random" -> GameMode.RANDOM
            "increasing" -> GameMode.INCREASING
            else -> error("Unknown difficulty")
        }
    val memberRoles = allowedRoles.take(participantCount)
    val victimRoles = memberRoles.drop(1).dropLast(1)
    val spectatorRole = memberRoles.last()
    val prefix = "$runId-party-$scenario"
    val isHost = role == "host"
    val isOverflow = role == "overflow"
    val isVictim = role in victimRoles
    val isSpectator = role == spectatorRole
    val isSurvival = scenario in setOf("spectator", "normal-survival", "host-elimination")
    // A lobby carries its host's name, so the run ID in every name keeps this run apart from older lobbies.
    val hostLobbyName = name("host")

    init {
        require(participantCount in MIN_PLAYERS..MAX_PLAYERS)
        require(role in memberRoles || isOverflow && scenario == "capacity")
        require(scenario in cases)
        require(scenario != "settings" || participantCount == MIN_PLAYERS)
        require(runId.matches(Regex("[a-zA-Z0-9_-]{1,16}")))
        require(!isSurvival || mode.fixedModel != null)
        require(scenario !in setOf("active-loss", "spectator") || participantCount >= THREE_PLAYERS)
        check(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".qa"))
    }

    fun name(peer: String = role): String = "$peer-$runId".take(NearbyLimits.NICKNAME_CHARACTERS)

    companion object {
        const val MIN_PLAYERS = 2
        const val THREE_PLAYERS = 3
        const val MAX_PLAYERS = 4
        val allowedRoles = listOf("host", "guest1", "guest2", "guest3", "overflow")
        val cases =
            setOf(
                "capacity",
                "settings",
                "active-loss",
                "host-loss",
                "spectator",
                "normal-points",
                "normal-survival",
                "host-elimination",
            )
    }
}

/** Dedicated evidence format; the existing two-device runner and its barriers remain independent. */
internal class LocalPartyJournal(
    val config: LocalPartyConfig,
    private val controller: () -> MultiplayerViewModel?,
) {
    private val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "e2e")
    private val milestones = linkedSetOf<String>()
    private val codes = JSONObject()
    private val rounds = JSONArray()
    private var transportCount = 0

    init {
        check(directory.exists() || directory.mkdirs())
    }

    fun marker(name: String): File = File(directory, "${config.prefix}-$name")

    fun verification(peer: String, code: String) {
        codes.put(peer, code)
        publish("verification_$peer")
    }

    fun publish(stage: String, extra: JSONObject = JSONObject()) {
        milestones += stage
        val data =
            snapshot()
                .put("stage", stage)
                .put("milestones", JSONArray(milestones.toList()))
                .put("verificationCodes", codes)
                .put("rounds", rounds)
        extra.keys().forEach { key -> data.put(key, extra.get(key)) }
        val encoded = data.toString()
        val temporary = File(directory, "${config.prefix}-${config.role}.tmp")
        temporary.writeText(encoded)
        check(temporary.renameTo(File(directory, "${config.prefix}-${config.role}.json")))
        val history = data.optJSONArray("transportHistory") ?: JSONArray()
        val firstNewRecord = if (history.length() < transportCount) 0 else transportCount
        val delta = JSONArray()
        for (index in firstNewRecord until history.length()) {
            delta.put(history.get(index))
        }
        transportCount = history.length()
        data.put("transportHistory", delta)
        File(directory, "${config.prefix}-${config.role}.jsonl").appendText(data.toString() + "\n")
    }

    fun snapshot(): JSONObject {
        val data =
            JSONObject()
                .put("role", config.role)
                .put("case", config.scenario)
                .put("model", Build.MODEL)
                .put("apiLevel", Build.VERSION.SDK_INT)
                .put("processId", Process.myPid())
                .put("elapsedRealtimeMs", SystemClock.elapsedRealtime())
        controller()?.let { active -> capture(data, active) }
        return data
    }

    private fun capture(data: JSONObject, active: MultiplayerViewModel) {
        val lobby = active.lobby.value
        val ui = active.state.value
        val match = ui.match
        val game = active.game.state.value
        data
            .put("selfId", lobby.selfId)
            .put("hostId", lobby.hostId)
            .put("lobbyRole", lobby.role.name)
            .put("isIsolated", lobby.isIsolated)
            .put("isDefeated", lobby.isDefeated)
            .put("isConnectionDefeat", ui.isConnectionDefeat)
            .put("isPaused", match?.isPaused)
            .put("isLocalPaused", game.isPaused)
            .put("configuredRounds", ui.settings.rounds)
            .put("configuredDurationMs", ui.settings.durationMs)
            .put("localElapsedMs", game.elapsedMilliseconds)
            .put("localPhase", game.phase.name)
            .put("guessAttempts", game.guessAttempts)
            .put("guesses", JSONArray(game.guessHistory.map { it.label }))
            .put("modelError", game.error)
            .put("notice", lobby.notice)
            .put("missingNames", JSONArray(ui.missingPlayerNames))
            .put("transportHistory", JSONArray(active.session.diagnostics.historySnapshot))
            .put(
                "members",
                JSONArray(
                    lobby.players.map { player ->
                        JSONObject()
                            .put("id", player.id)
                            .put("name", player.name)
                            .put("isConnected", player.isConnected)
                    },
                ),
            )
        if (match != null) {
            data
                .put("matchId", match.matchId)
                .put("phase", match.phase.name)
                .put("round", match.round?.number)
                .put("targetId", match.round?.targetId)
                .put("difficulty", match.round?.run { difficulty.name })
                .put("recognizedCount", match.round?.recognizedCount)
                .put("activeIds", JSONArray(match.activePlayers.map { it.id }))
        }
    }

    fun recordRound(round: MultiplayerRound, elapsedMs: Long) {
        rounds.put(
            JSONObject()
                .put("number", round.number)
                .put("targetId", round.targetId)
                .put("difficulty", round.difficulty.name)
                .put("recognizedCount", round.recognizedCount)
                .put("isExampleShown", round.isExampleShown)
                .put("observedElapsedMs", elapsedMs)
                .put(
                    "results",
                    JSONArray(
                        round.results.map { result ->
                            JSONObject()
                                .put("playerId", result.playerId)
                                .put("outcome", result.outcome.name)
                                .put("elapsedMs", result.elapsedMs)
                        },
                    ),
                ),
        )
    }

    fun screenshot(label: String) {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        try {
            File(directory, "${config.prefix}-${config.role}-$label.png").outputStream().use { output ->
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
