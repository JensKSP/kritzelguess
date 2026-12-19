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
    /** The round after a correct guess that came due while the pen was down. It is announced when the pen lifts. */
    val heldGuess: GameState? = null,
    /** The player closed the help. Only a changed drawing brings it back by itself. */
    val isHelpDeclined: Boolean = false,
    /** How much of the stop's day is gone. */
    val daylightUsedMs: Long = 0,
    /** Up to when the round's clock has been taken from the day. */
    val daylightCountedAtMs: Long = 0,
) {
    /** The robot still looks at the drawing and may guess. */
    val isGuessing
        get() = attempt.round.isDrawingEnabled && heldGuess == null
}

/**
 * Pure rules for one try at a place. As with [GameReducer], the caller passes every event in order with the monotonic
 * time, and the revision of the drawing after each change.
 */
internal class CampaignAttempts(config: GameConfig) {
    private val reducer = GameReducer(config)

    /**
     * Opens the paper with the clock stopped. An [unfinished] drawing continues, also when the robot has guessed it
     * already. If the place asks for another object by now, the robot has to guess the drawing again. [daylightUsedMs]
     * is how much of the stop's day is gone.
     */
    fun start(
        place: CampaignPlace,
        roundId: Long,
        unfinished: UnfinishedDrawing? = null,
        daylightUsedMs: Long = 0,
    ): CampaignTurn {
        // Every stage starts as gently as Easy, because these pictures are worth keeping.
        val pace = DrawingDifficulty.EASY
        val opening =
            GameState(
                selectedModel = place.stage.pool,
                firstGuessDelayMs = pace.defaultFirstGuessDelayMs,
                guessIntervalMs = pace.defaultGuessIntervalMs,
                isDemo = false,
            )
        val round =
            reducer
                .practice(opening, place.promptId, now = 0)
                .copy(roundId = roundId, nextGuessAtMs = opening.firstGuessDelayMs)
        val known = unfinished?.takeIf { it.promptId == place.promptId }
        val guessedStrokes = known?.guessedStrokes
        val attempt =
            CampaignAttempt(
                place = place,
                round =
                    if (guessedStrokes == null) {
                        round.copy(guessHistory = known?.guesses.orEmpty())
                    } else {
                        RoundTransitions.finish(round, RoundOutcome.RECOGNIZED, now = 0)
                    },
                guessedStrokes = guessedStrokes,
                daylightUsedMs = inSeconds(daylightUsedMs),
                isLate = daylightUsedMs >= DAY_MS || known?.isLate == true,
                stars = known?.stars ?: 0,
            )
        return CampaignTurn(
            attempt,
            strokeCount = unfinished?.strokes.orEmpty().size,
            daylightUsedMs = daylightUsedMs,
        )
    }

    /**
     * Stops or continues the clock and the robot. The caller lifts the pen first and invalidates the drawing, so the
     * robot looks at it again after a pause. It still knows that it was stuck, and help that is open stays open.
     */
    fun setRunning(turn: CampaignTurn, isRunning: Boolean, now: Long): CampaignTurn {
        val round = reducer.setClockRunning(turn.attempt.round, isRunning, now)
        return turn.copy(attempt = turn.attempt.copy(round = round))
    }

    fun penDown(turn: CampaignTurn, now: Long): CampaignTurn =
        inkAdded(turn.copy(attempt = turn.attempt.copy(isPenDown = true, isSuccessShown = false)), now)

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
        return if (strokeCount == 0) changed.withFreshChances() else changed
    }

    private fun inkChanged(turn: CampaignTurn, round: GameState, now: Long) =
        turn.copy(
            attempt = turn.attempt.copy(round = round, isStuck = false, isHelpShown = false),
            inkChangedAtMs = RoundTransitions.elapsed(round, now),
            isHelpDeclined = false,
        )

    fun tick(turn: CampaignTurn, now: Long): CampaignTurn {
        if (!turn.isGuessing) return turn
        val later = turn.withDaylight(now)
        return guessed(later, reducer.tick(later.attempt.round, now), now)
    }

    /** Writing on the paper ends a scored round. Here it is only a drawing the robot cannot guess. */
    fun analysis(turn: CampaignTurn, request: AnalysisRequest, result: AnalysisResult, now: Long): CampaignTurn {
        if (!turn.isGuessing) return turn
        val drawingOnly = result.copy(writing = WritingDetection.Unavailable)
        val round =
            reducer.applyAnalysis(state = turn.attempt.round, request = request, result = drawingOnly, now = now)
        return guessed(turn, round, now)
    }

    private fun guessed(turn: CampaignTurn, round: GameState, now: Long): CampaignTurn =
        when {
            round.phase != GamePhase.Recognized ->
                turn.copy(attempt = turn.attempt.copy(round = round)).withStuckRobot(now)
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
                    isSuccessShown = true,
                    isStuck = false,
                    isHelpShown = false,
                    isExampleShown = false,
                    stars = starsFor(turn.attempt.isLate, guesses = guessed.guessHistory.size),
                ),
            heldGuess = null,
        )
    }
}

// The sun moves only while the player draws. It waits for the first line, and while help or an example shows.
private fun CampaignTurn.withDaylight(now: Long): CampaignTurn {
    val elapsed = RoundTransitions.elapsed(attempt.round, now)
    val isDrawing = (strokeCount > 0 || attempt.isPenDown) && !attempt.isHelpShown && !attempt.isExampleShown
    val spent = if (isDrawing) elapsed - daylightCountedAtMs else 0
    val used = (daylightUsedMs + spent).coerceAtMost(DAY_MS)
    val isSunset = used >= DAY_MS && daylightUsedMs < DAY_MS
    return copy(
        attempt =
            attempt.copy(
                daylightUsedMs = inSeconds(used),
                isLate = attempt.isLate || isSunset,
                hasSunJustSet = attempt.hasSunJustSet || isSunset,
            ),
        daylightUsedMs = used,
        daylightCountedAtMs = elapsed,
    )
}

private fun inSeconds(ms: Long) = ms - ms % MS_PER_SECOND

private const val MS_PER_SECOND = 1_000L

// Blank paper is a new drawing, so the robot's earlier guesses and an earlier sunset no longer count against it.
private fun CampaignTurn.withFreshChances(): CampaignTurn =
    copy(
        attempt =
            attempt.copy(
                round = attempt.round.copy(guessHistory = emptyList(), guessAttempts = 0),
                isLate = daylightUsedMs >= DAY_MS,
            ),
    )

private fun CampaignTurn.withStuckRobot(now: Long): CampaignTurn =
    if (attempt.isStuck || !isRobotStuck(now)) {
        this
    } else {
        copy(attempt = attempt.copy(isStuck = true, isHelpShown = attempt.isHelpShown || !isHelpDeclined))
    }

// Blank paper is never analyzed, so it never makes the robot stuck.
private fun CampaignTurn.isRobotStuck(now: Long): Boolean {
    val round = attempt.round
    val isAnalyzed = round.lastAcceptedRevision == round.drawingRevision
    val elapsed = RoundTransitions.elapsed(round, now)
    val isQuiet = !attempt.isPenDown && elapsed - inkChangedAtMs >= STUCK_AFTER_MS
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
        attempt = attempt.copy(isHelpShown = isShown, isSuccessShown = attempt.isSuccessShown && !isShown),
        isHelpDeclined = !isShown,
    )

/** After the robot's correct guess, undo takes back only the lines added since. */
internal fun CampaignAttempt.isUndoAvailable(document: DrawingDocument): Boolean {
    val finalStrokes = guessedStrokes ?: 0
    return isPaperOpen && document.isUndoAvailable && document.strokeCount > finalStrokes
}
