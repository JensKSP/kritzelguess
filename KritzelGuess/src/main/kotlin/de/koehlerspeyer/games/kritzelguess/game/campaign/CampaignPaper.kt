/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.DrawingSession
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.gameTicker
import de.koehlerspeyer.games.kritzelguess.ml.Recognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/**
 * The paper for one place at a time. It turns gestures, the clock and the robot's answers into events of the attempt
 * and passes each new state to [publish]. The robot looks on only while the drawing shows, the app is in front and the
 * engine works.
 */
@Suppress("TooManyFunctions") // One owner keeps the document, the attempt and the ticker in step.
internal class CampaignPaper(
    recognizer: Recognizer,
    config: GameConfig,
    private val clock: MonotonicClock,
    private val scope: CoroutineScope,
    private val publish: (CampaignAttempt?) -> Unit,
) {
    private val session = DrawingSession(recognizer, config)
    private val rules = CampaignAttempts(config)
    private var turn: CampaignTurn? = null
    private var ticker: Job? = null
    private var attemptId = 0L
    private var isShown = false
    private var isResumed = false
    private var isEngineReady = false
    private var reportedDaylightMs = 0L
    val document = session.document

    val attempt
        get() = turn?.attempt

    // Only the robot needs the engine. A drawing it has guessed can be finished without it.
    private val isRunning
        get() = isShown && isResumed && (isEngineReady || attempt?.isGuessed == true)

    /** Puts down blank paper or the place's unfinished drawing. Late answers about an earlier one never match it. */
    fun open(place: CampaignPlace, unfinished: UnfinishedDrawing?, daylightUsedMs: Long) {
        if (unfinished == null) {
            session.reset()
        } else {
            session.restore(DrawingSnapshot(unfinished.strokes, revision = 0, editEpoch = 0))
        }
        reportedDaylightMs = daylightUsedMs
        update(
            rules.start(
                place = place,
                roundId = ++attemptId,
                unfinished = unfinished,
                daylightUsedMs = daylightUsedMs,
            ),
        )
        isShown = true
        syncRunning()
    }

    /** Stops the robot without touching the drawing, for example while the preview shows. */
    fun hide() {
        isShown = false
        syncRunning()
    }

    fun show() {
        isShown = true
        syncRunning()
    }

    fun close() {
        isShown = false
        turn = null
        syncTicker()
        session.reset()
        publish(null)
    }

    fun setResumed(resumed: Boolean) {
        isResumed = resumed
        syncRunning()
    }

    fun setEngineReady(ready: Boolean) {
        isEngineReady = ready
        if (ready) session.forgetSamples()
        syncRunning()
    }

    /** The drawing as the journey keeps it, or null for blank paper. */
    fun unfinished(): UnfinishedDrawing? {
        val current = attempt
        if (current == null || document.isEmpty) return null
        return UnfinishedDrawing(
            promptId = current.place.promptId,
            strokes = document.snapshot().strokesToKeep(),
            guessedStrokes = current.guessedStrokes,
            stars = current.stars,
            // Once the robot knows the drawing, its stars say all that matters.
            guesses = if (current.isGuessed) emptyList() else current.round.guessHistory,
            isLate = current.isLate,
        )
    }

    /** The daylight used since the paper was opened or since the last call. */
    fun takeDaylight(): Long {
        val used = turn?.daylightUsedMs ?: return 0
        return (used - reportedDaylightMs).also { reportedDaylightMs = used }
    }

    fun begin(x: Float, y: Float) {
        val isOpen = attempt?.isPaperOpen == true && document.strokeCount < MAX_STROKES
        if (isOpen && document.begin(x, y, clock.nowMs())) change(rules::penDown)
    }

    fun point(x: Float, y: Float) {
        if (attempt?.isPaperOpen == true && document.append(x, y, clock.nowMs())) change(rules::inkAdded)
    }

    fun finish() {
        if (!document.hasActiveStroke) return
        document.finish()
        change { turn, now -> rules.penUp(turn, document.strokeCount, now) }
    }

    fun undo() {
        if (attempt?.isUndoAvailable(document) == true && document.undo()) inkRemoved()
    }

    fun clear() {
        val current = attempt ?: return
        if (current.isPaperOpen && !current.isGuessed && document.clear()) inkRemoved()
    }

    private fun inkRemoved() = change { turn, now -> rules.inkRemoved(turn, document.strokeCount, now) }

    fun setHelpShown(isHelpShown: Boolean) = change { turn, _ ->
        if (!isShown || turn.attempt.isHelpShown == isHelpShown) turn else turn.withHelp(isHelpShown)
    }

    fun setExampleShown(isExampleShown: Boolean) = change { turn, _ ->
        if (isShown) turn.copy(attempt = turn.attempt.copy(isExampleShown = isExampleShown)) else turn
    }

    fun closeSuccess() = change { turn, _ -> turn.copy(attempt = turn.attempt.copy(isSuccessShown = false)) }

    private fun change(step: (CampaignTurn, Long) -> CampaignTurn) {
        turn?.let { update(step(it, clock.nowMs())) }
    }

    private fun update(next: CampaignTurn) {
        val round = next.attempt.round.copy(drawingRevision = document.revision, editEpoch = document.editEpoch)
        val attempt = next.attempt.copy(round = round)
        turn = next.copy(attempt = attempt)
        syncTicker()
        publish(attempt)
    }

    private fun syncRunning() {
        // Lifting the pen can announce a held guess, and a guessed drawing no longer waits for the engine.
        if (!isRunning) finish()
        val round = attempt?.round
        if (round == null || round.isPaused != isRunning) return
        document.invalidate()
        change { turn, now -> rules.setRunning(turn, isRunning, now) }
    }

    private fun syncTicker() {
        val isTicking = attempt?.run { round.isDrawingEnabled } == true
        if (isTicking && ticker?.isActive != true) {
            ticker = scope.gameTicker(::tick)
        } else if (!isTicking) {
            ticker?.cancel()
        }
    }

    private fun tick() {
        change(rules::tick)
        val current = turn?.takeIf { it.isGuessing && !document.isEmpty } ?: return
        session.sample(current.attempt.round, clock.nowMs()) { request, result ->
            change { turn, now -> rules.analysis(turn = turn, request = request, result = result, now = now) }
        }
    }
}
