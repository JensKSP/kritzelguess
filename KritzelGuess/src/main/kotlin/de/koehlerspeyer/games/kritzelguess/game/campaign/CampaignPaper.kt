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
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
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
    val document = session.document

    val attempt
        get() = turn?.attempt

    // A line that was begun in time may be finished, but nobody rubs out after the time.
    private val strokeGraceMs
        get() = if (document.isEraser) 0 else LAST_LINE_MS

    // Only the robot needs the engine. A drawing it has guessed can be finished without it.
    private val isRunning
        get() = isShown && isResumed && (isEngineReady || attempt?.isGuessed == true)

    /** Puts down blank paper or the place's unfinished drawing. Late answers about an earlier one never match it. */
    fun open(place: CampaignPlace, unfinished: UnfinishedDrawing?) = open(place, unfinished, replaced = null)

    private fun open(place: CampaignPlace, unfinished: UnfinishedDrawing?, replaced: UnfinishedDrawing?) {
        if (unfinished == null) {
            session.reset()
        } else {
            session.restore(
                DrawingSnapshot(
                    strokes = unfinished.strokes,
                    revision = 0,
                    editEpoch = 0,
                    penStrokes = unfinished.penStrokes,
                ),
            )
        }
        update(rules.start(place = place, roundId = ++attemptId, unfinished = unfinished, replaced = replaced))
        isShown = true
        syncRunning()
    }

    /**
     * Blank paper for a drawing of another [level]. Only once its time is over, a drawing gives way to it. Undo can
     * still bring that one back.
     */
    fun choose(level: DrawingDifficulty) {
        val current = attempt?.takeIf { isShown } ?: return
        val replaced = if (current.isTimeUpShown) unfinished() else current.replaced
        if (document.isEmpty || current.isTimeUpShown) {
            open(current.place.atLevel(level), unfinished = null, replaced = replaced)
        }
    }

    fun start() = change { turn, _ -> turn.copy(attempt = turn.attempt.copy(isChoosing = false)) }

    /** Stops the robot and closes the paper without touching the drawing, as while it is saved. */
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
        // Without the robot nobody takes another look, so its choices show at once. A last look waits like the clock.
        if (!ready && attempt?.isChecking == true) change { turn, _ -> turn.withHelp(isShown = true) }
    }

    /** The drawing as the journey keeps it, or null for blank paper. */
    fun unfinished(): UnfinishedDrawing? {
        val current = turn?.run { withTimeLeft(clock.nowMs()).attempt }
        if (current == null || document.isEmpty) return null
        val drawing = document.snapshot()
        return UnfinishedDrawing(
            promptId = current.place.promptId,
            strokes = drawing.strokesToKeep(),
            guessedStrokes = current.guessedStrokes,
            // Once the robot knows the drawing, it has nothing left to guess.
            guesses = if (current.isGuessed) emptyList() else current.round.guessHistory,
            usedMs = current.usedMs,
            penStrokes = drawing.penStrokes,
            level = current.place.level,
        )
    }

    fun begin(x: Float, y: Float) {
        val isOpen = attempt?.isPaperOpen == true && document.strokeCount < MAX_STROKES
        if (isOpen && !isTimeOver(graceMs = 0) && document.begin(x, y, clock.nowMs())) {
            if (document.isEraser) inkRemoved() else change(rules::penDown)
        }
    }

    fun point(x: Float, y: Float) {
        val isOpen = attempt?.isPaperOpen == true && !isTimeOver(strokeGraceMs)
        if (isOpen && document.append(x, y, clock.nowMs())) {
            if (document.isEraser) inkRemoved() else change(rules::inkAdded)
        }
    }

    fun finish() {
        if (!document.hasActiveStroke) return
        val isRub = document.isEraser
        document.finish()
        if (!isRub) change { turn, now -> rules.penUp(turn, document.strokeCount, now) }
    }

    /** On blank paper, the drawing that gave way to it comes back. It goes on without a clock. */
    fun undo() {
        val current = attempt?.takeIf { it.isUndoAvailable(document) && !isTimeOver(graceMs = 0) } ?: return
        val replaced = current.replaced
        if (replaced != null) {
            // An older version may have asked for it here.
            open(current.place.showing(replaced.promptId, replaced.level) ?: current.place, unfinished = replaced)
        } else if (document.undo()) {
            inkRemoved()
        }
    }

    /** The robot's success stands, so nobody rubs out a guessed drawing. */
    fun toggleEraser() {
        val isUnguessed = attempt?.run { isPaperOpen && !isGuessed } == true
        if (isUnguessed) document.selectEraser(!document.isEraser)
    }

    /** Blank paper is a new start with the whole time and a new choice, also after a drawing from an older version. */
    fun clear() {
        val current = attempt?.takeIf { it.isPaperOpen && !it.isGuessed } ?: return
        if (!document.isEmpty && !document.hasActiveStroke && !isTimeOver(graceMs = 0)) {
            open(current.place.atLevel(current.place.level), unfinished = null)
        }
    }

    private fun inkRemoved() = change { turn, now -> rules.inkRemoved(turn, document.strokeCount, now) }

    /** The robot takes another look. While it cannot, its choices show at once. */
    fun check() {
        if (isShown) change { turn, now -> turn.withCheck(now) }
    }

    fun closeHelp() = change { turn, _ -> if (turn.attempt.isHelpShown) turn.withHelp(isShown = false) else turn }

    fun setExampleShown(isExampleShown: Boolean) = change { turn, _ ->
        val isAnswered = isShown && (turn.attempt.isExampleAllowed || !isExampleShown)
        if (isAnswered) turn.copy(attempt = turn.attempt.copy(isExampleShown = isExampleShown)) else turn
    }

    /** Goes on after the success or without a clock. */
    fun goOn() {
        // The robot has not looked at the drawing since the time was over.
        if (attempt?.isTimeUpShown == true) document.invalidate()
        change { turn, _ -> turn.copy(attempt = turn.attempt.copy(isSuccessShown = false, isTimeUpShown = false)) }
    }

    // The next tick says so as well, but the finger may be faster.
    private fun isTimeOver(graceMs: Long) = turn?.isTimeOver(clock.nowMs(), graceMs) == true

    private fun change(step: (CampaignTurn, Long) -> CampaignTurn) {
        turn?.let { update(step(it, clock.nowMs())) }
    }

    private fun update(next: CampaignTurn) {
        val round = next.attempt.round.copy(drawingRevision = document.revision, editEpoch = document.editEpoch)
        val attempt = next.attempt.copy(round = round)
        turn = next.copy(attempt = attempt)
        if (attempt.isGuessed && document.isEraser) document.selectEraser(false)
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
        // Lifting the pen can announce a held guess, which still counts.
        if (isTimeOver(strokeGraceMs)) finish()
        change(rules::tick)
        val current = turn?.takeIf { it.isGuessing && !document.isEmpty } ?: return
        session.sample(current.attempt.round, clock.nowMs()) { request, result ->
            change { turn, now -> rules.analysis(turn = turn, request = request, result = result, now = now) }
        }
    }
}
