/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.GamePhase
import de.koehlerspeyer.games.kritzelguess.game.GameReducer
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.LabelComparator
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundTransitions
import de.koehlerspeyer.games.kritzelguess.game.applyAnalysis
import de.koehlerspeyer.games.kritzelguess.game.practice
import de.koehlerspeyer.games.kritzelguess.game.setClockRunning
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection

/** Without this pause, the help would pop up again and again while the child is still drawing. */
internal const val STUCK_AFTER_MS = 5_000L

/**
 * An attempt with what its rules remember beyond the screen. Its times use the round's clock, which stops in a pause.
 */
internal data class CampaignTurn(
    val attempt: CampaignAttempt,
    /** The finished strokes on the paper. */
    val strokeCount: Int = 0,
    val inkChangedAtMs: Long = 0,
    /** When the first line began on blank paper, or null if this paper was not blank. */
    val firstLineAtMs: Long? = null,
    /** The round after a correct guess that came due while the pen was down. It is announced when the pen lifts. */
    val heldGuess: GameState? = null,
    /** The player closed the help. Only a changed drawing brings it back by itself. */
    val isHelpDeclined: Boolean = false,
) {
    /** The robot still looks at the drawing and may guess. */
    val isGuessing
        get() = attempt.round.isDrawingEnabled && heldGuess == null && !attempt.isTimeUpShown
}

/**
 * Pure rules for one try at a place. As with [GameReducer], the caller passes every event in order with the monotonic
 * time, and the revision of the drawing after each change.
 */
internal class CampaignAttempts(config: GameConfig) {
    private val reducer = GameReducer(config)

    /**
     * Opens the paper with the clock stopped. An [unfinished] drawing continues, also when the robot has guessed it
     * already. If the place asks for another object by now, the robot has to guess the drawing again. On blank paper,
     * the player first chooses what to draw, or brings the [replaced] drawing back.
     */
    fun start(
        place: CampaignPlace,
        roundId: Long,
        unfinished: UnfinishedDrawing? = null,
        replaced: UnfinishedDrawing? = null,
    ): CampaignTurn {
        // Every drawing starts as gently as Easy, because these pictures are worth keeping.
        val pace = DrawingDifficulty.EASY
        val opening =
            GameState(
                selectedModel = place.pool,
                firstGuessDelayMs = pace.defaultFirstGuessDelayMs,
                guessIntervalMs = pace.defaultGuessIntervalMs,
                isDemo = false,
            )
        val known = unfinished?.takeIf { it.promptId == place.promptId }
        val guesses = known?.guesses.orEmpty()
        // The clock goes on from the last guess, so the history stays in order.
        val elapsedMs = guesses.lastOrNull()?.elapsedMilliseconds ?: 0
        val round =
            reducer
                .practice(opening, place.promptId, now = 0)
                .copy(
                    roundId = roundId,
                    accumulatedMs = elapsedMs,
                    elapsedMilliseconds = elapsedMs,
                    nextGuessAtMs = elapsedMs + opening.firstGuessDelayMs,
                )
        val guessedStrokes = known?.guessedStrokes
        val attempt =
            CampaignAttempt(
                    place = place,
                    round =
                        if (guessedStrokes == null) {
                            round.copy(guessHistory = guesses, guessAttempts = guesses.size)
                        } else {
                            RoundTransitions.finish(round, RoundOutcome.RECOGNIZED, now = 0)
                        },
                    guessedStrokes = guessedStrokes,
                    isChoosing = unfinished == null,
                    replaced = replaced,
                )
                .withClock(usedMs = known?.usedMs ?: 0)
        return CampaignTurn(
            attempt = attempt,
            strokeCount = unfinished?.strokes.orEmpty().size,
            inkChangedAtMs = elapsedMs,
        )
    }

    /**
     * Stops or continues the clock and the robot. The caller lifts the pen first and invalidates the drawing, so the
     * robot looks at it again after a pause. It still knows that it was stuck, and help that is open stays open. A last
     * look ends here, and a new one starts right after the pause.
     */
    fun setRunning(turn: CampaignTurn, isRunning: Boolean, now: Long): CampaignTurn {
        val round = reducer.setClockRunning(turn.attempt.round, isRunning, now)
        val isChecking = turn.attempt.isChecking && !turn.attempt.isLastLook
        val attempt = turn.attempt.copy(round = round, lastLookAtMs = null, isChecking = isChecking)
        val changed = turn.copy(attempt = attempt)
        return if (isRunning) changed.withLastLook(now) else changed
    }

    fun penDown(turn: CampaignTurn, now: Long): CampaignTurn {
        val started = if (turn.strokeCount == 0) turn.withFirstLine(now) else turn
        val drawing = started.attempt.withRunningClock(now).copy(isPenDown = true, isChoosing = false, replaced = null)
        return inkAdded(started.copy(attempt = drawing), now)
    }

    fun inkAdded(turn: CampaignTurn, now: Long): CampaignTurn =
        inkChanged(turn, reducer.drawingChanged(turn.attempt.round, now), now)

    /** A pen that rested on the paper was still drawing, so the quiet time starts when it lifts. */
    fun penUp(turn: CampaignTurn, strokeCount: Int, now: Long): CampaignTurn {
        val lifted =
            turn.copy(
                attempt = turn.attempt.copy(isPenDown = false),
                strokeCount = strokeCount,
                inkChangedAtMs = RoundTransitions.elapsed(turn.attempt.round, now),
            )
        return lifted.heldGuess?.let { announce(lifted, it) } ?: lifted
    }

    /** Undo or clear took ink away. Guesses about the old drawing no longer count. */
    fun inkRemoved(turn: CampaignTurn, strokeCount: Int, now: Long): CampaignTurn {
        val changed = inkChanged(turn, reducer.edit(turn.attempt.round, now), now).copy(strokeCount = strokeCount)
        return if (strokeCount == 0) changed.withoutGuesses() else changed
    }

    private fun inkChanged(turn: CampaignTurn, round: GameState, now: Long) =
        turn.copy(
            attempt = turn.attempt.copy(round = round, isStuck = false, isHelpShown = false, isChecking = false),
            inkChangedAtMs = RoundTransitions.elapsed(round, now),
            isHelpDeclined = false,
        )

    /** The end of the time starts the robot's last look, and the end of that look closes the paper. */
    fun tick(turn: CampaignTurn, now: Long): CampaignTurn {
        if (!turn.isGuessing) return turn
        val timed = turn.withTimeLeft(now).withLastLook(now)
        return if (timed.isLastLookOver(now)) {
            timed.withTimeUp()
        } else {
            guessed(timed, reducer.tick(timed.attempt.round, now), now)
        }
    }

    /**
     * Writing on the paper ends a scored round. Here it is only a drawing the robot cannot guess. An answer after the
     * last look comes too late, also when the next [tick] has yet to say so.
     */
    fun analysis(turn: CampaignTurn, request: AnalysisRequest, result: AnalysisResult, now: Long): CampaignTurn {
        if (!turn.isGuessing || turn.isLastLookOver(now)) return turn
        val drawingOnly = result.copy(writing = WritingDetection.Unavailable)
        val round =
            reducer.applyAnalysis(state = turn.attempt.round, request = request, result = drawingOnly, now = now)
        return guessed(turn, round, now)
    }

    private fun guessed(turn: CampaignTurn, round: GameState, now: Long): CampaignTurn =
        when {
            round.phase != GamePhase.Recognized ->
                turn.copy(attempt = turn.attempt.copy(round = turn.paced(round, now))).withStuckRobot(now)
            turn.attempt.isPenDown -> turn.copy(heldGuess = round)
            else -> announce(turn, round)
        }

    // The success is final for this attempt, whatever the player adds to the drawing.
    private fun announce(turn: CampaignTurn, guessed: GameState): CampaignTurn {
        val current = turn.attempt.round
        return turn.copy(
            attempt =
                turn.attempt.copy(
                    round = guessed.copy(drawingRevision = current.drawingRevision, editEpoch = current.editEpoch),
                    guessedStrokes = turn.strokeCount,
                    drawnMs = turn.firstLineAtMs?.let { guessed.guessHistory.last().elapsedMilliseconds - it },
                    isSuccessShown = true,
                    lastLookAtMs = null,
                    isStuck = false,
                    isChecking = false,
                    isHelpShown = false,
                    isExampleShown = false,
                ),
            heldGuess = null,
        )
    }
}

// The time before the first guess starts with the first line. Otherwise whoever reads the card at leisure would pay for
// it with a wrong guess about half a line.
private fun CampaignTurn.withFirstLine(now: Long): CampaignTurn {
    val round = attempt.round
    val startedAtMs = RoundTransitions.elapsed(round, now)
    val nextGuessAtMs = round.nextGuessAtMs.coerceAtLeast(startedAtMs + round.firstGuessDelayMs)
    return copy(
        attempt = attempt.copy(round = round.copy(nextGuessAtMs = nextGuessAtMs)),
        firstLineAtMs = startedAtMs,
    )
}

// Blank paper is a new drawing, so the robot may say every word again.
private fun CampaignTurn.withoutGuesses(): CampaignTurn =
    copy(
        attempt = attempt.copy(round = attempt.round.copy(guessHistory = emptyList(), guessAttempts = 0)),
    )

private fun CampaignTurn.withStuckRobot(now: Long): CampaignTurn =
    when {
        attempt.isStuck || !isRobotStuck(now) -> this
        attempt.isLastLook -> withTimeUp()
        else -> withStuckHelp()
    }

private fun CampaignTurn.withStuckHelp(): CampaignTurn {
    val isHelpShown = attempt.isHelpShown || !isHelpDeclined
    return copy(attempt = attempt.copy(isStuck = true, isHelpShown = isHelpShown, isChecking = false))
}

// Blank paper is never analyzed, so it never makes the robot stuck.
private fun CampaignTurn.isRobotStuck(now: Long): Boolean {
    val round = attempt.round
    val isAnalyzed = round.lastAcceptedRevision == round.drawingRevision
    val elapsed = RoundTransitions.elapsed(round, now)
    // A player who is done draws nothing more.
    val isQuiet = !attempt.isPenDown && (attempt.isChecking || elapsed - inkChangedAtMs >= STUCK_AFTER_MS)
    // The help takes the place of the robot's last guess, so that guess first gets its time.
    val isLastGuessRead = elapsed >= round.nextGuessAtMs
    return isGuessing && isAnalyzed && isQuiet && isLastGuessRead && !hasUnspokenGuess(round)
}

// Labels the robot has said before stay in the list until the next guess is due, but it never repeats them.
private fun hasUnspokenGuess(round: GameState) =
    round.pendingGuesses.any { guess ->
        round.guessHistory.none { LabelComparator.equivalent(first = it.label, second = guess.label) }
    }

internal fun CampaignTurn.withHelp(isShown: Boolean): CampaignTurn =
    copy(
        attempt = attempt.copy(isHelpShown = isShown, isChecking = false),
        isHelpDeclined = !isShown,
    )

/**
 * After the robot's correct guess, undo takes back only the lines added since. On blank paper, it brings back the
 * drawing that was there before, also while the robot is away.
 */
internal fun CampaignAttempt.isUndoAvailable(document: DrawingDocument): Boolean {
    val finalStrokes = guessedStrokes ?: -1
    val hasNewLines = document.isUndoAvailable && document.strokeCount > finalStrokes
    return replaced != null || isPaperOpen && hasNewLines
}
