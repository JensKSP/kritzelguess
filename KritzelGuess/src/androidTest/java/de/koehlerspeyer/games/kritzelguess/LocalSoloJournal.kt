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
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

internal class LocalSoloConfig(args: Bundle) {
    val format = requireNotNull(args.getString("soloFormat"))
    val mode = GameMode.valueOf(requireNotNull(args.getString("soloMode")))
    val runId = requireNotNull(args.getString("runId"))
    val isSurvival = format == "survival"
    val prefix = "$runId-solo-$format-${mode.name.lowercase()}"
    val playerName = "Solo acceptance"

    init {
        require(format in setOf("points", "survival"))
        require(!isSurvival || mode.fixedModel != null)
        require(runId.matches(Regex("[a-zA-Z0-9_-]{1,16}")))
        require(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".qa")) {
            "Solo acceptance may only use the isolated QA application"
        }
    }
}

/** Real game state and screenshots, with no recognition or timing substitutions. */
internal class LocalSoloJournal(private val config: LocalSoloConfig, private val game: () -> GameViewModel) {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.filesDir, "solo-e2e").also { check(it.exists() || it.mkdirs()) }
    private val milestones = linkedSetOf<String>()
    private var completedResults = JSONArray()

    fun publish(stage: String, extra: JSONObject = JSONObject()) {
        milestones += stage
        val state = game().state.value
        if (state.phase == GamePhase.GameComplete) completedResults = results(state.roundResults)
        val data =
            JSONObject()
                .put("caseId", "SOLO-${config.format.uppercase()}-${config.mode}")
                .put("runId", config.runId)
                .put("deviceModel", Build.MODEL)
                .put("processId", Process.myPid())
                .put("elapsedRealtimeMs", SystemClock.elapsedRealtime())
                .put("stage", stage)
                .put("milestones", JSONArray(milestones.toList()))
                .put("phase", state.phase.name)
                .put("target", state.target)
                .put("difficulty", state.selectedModel.name)
                .put("durationMs", state.roundDurationMs)
                .put("isDemo", state.isDemo)
                .put("isLoading", state.isLoading)
                .put("gameMode", state.gameMode.name)
                .put("error", state.error)
                .put("guesses", JSONArray(state.guessHistory.map { it.label }))
                .put("results", results(state.roundResults))
                .put("completedResults", completedResults)
        extra.keys().forEach { data.put(it, extra.get(it)) }
        val text = data.toString()
        File(directory, "${config.prefix}.json").writeText(text)
        File(directory, "${config.prefix}.jsonl").appendText(text + "\n")
    }

    private fun results(rounds: List<RoundResult>): JSONArray =
        JSONArray(
            rounds.map { result ->
                JSONObject().apply {
                    put("target", result.target)
                    put("outcome", result.outcome.name)
                    put("points", result.points)
                    put("elapsedMs", result.elapsedMilliseconds)
                    put("difficulty", result.model.name)
                    put("durationMs", result.timeLimitMs)
                    put("guesses", JSONArray(result.guessHistory.map { it.label }))
                }
            },
        )

    fun screenshot(name: String) {
        val screenshot = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(directory, "${config.prefix}-$name.png").outputStream().use {
                check(screenshot.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it))
            }
        } finally {
            screenshot.recycle()
        }
    }

    private companion object {
        const val PNG_QUALITY = 100
    }
}
