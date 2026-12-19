/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import de.koehlerspeyer.games.kritzelguess.drawing.DrawingDocument
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel

/** The test tags of the panels around a paper. A wide screen shows one side panel instead of the other two. */
internal data class PaperPanels(val header: String, val tools: String, val side: String) {
    val tags = setOf(header, tools, side)
}

/** A paper that takes a reference trace, in the regular game or in the picture journey. */
internal data class TracedPaper(
    val document: DrawingDocument,
    val brushWidth: Float,
    val panels: PaperPanels,
    /** Names the current drawing. A trace stops once another one starts or the paper closes, which gives null. */
    val openDrawing: () -> Any?,
    val phase: () -> String,
)

internal fun GameViewModel.tracedPaper() =
    TracedPaper(
        document = document,
        brushWidth = config.brushWidth,
        panels = PaperPanels(header = "game_header_panel", tools = "game_tools_panel", side = "game_side_panel"),
        openDrawing = { state.value.run { (sessionId to roundId).takeIf { isDrawingEnabled } } },
        phase = { state.value.phase.name },
    )

/** The paper stays open after the robot's guess, so a trace always finishes unless the player leaves it. */
internal fun CampaignViewModel.tracedPaper(brushWidth: Float) =
    TracedPaper(
        document = document,
        brushWidth = brushWidth,
        panels =
            PaperPanels(header = "journey_header_panel", tools = "journey_tools_panel", side = "journey_side_panel"),
        openDrawing = { state.value.attempt?.run { (place.id to round.roundId).takeIf { isPaperOpen } } },
        phase = { state.value.attempt?.run { round.phase.name } ?: "Closed" },
    )
