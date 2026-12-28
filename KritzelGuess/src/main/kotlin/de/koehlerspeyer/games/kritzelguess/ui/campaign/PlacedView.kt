/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.canDraw
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.DialogAction
import de.koehlerspeyer.games.kritzelguess.ui.DialogButtons
import de.koehlerspeyer.games.kritzelguess.ui.DialogParts
import de.koehlerspeyer.games.kritzelguess.ui.DoodleDialog
import de.koehlerspeyer.games.kritzelguess.ui.InkPicture
import de.koehlerspeyer.games.kritzelguess.ui.doodleName

/** A drawing in the picture with the stars of its place. */
internal data class PlacedView(
    val placeId: String,
    val drawing: PlacedDrawing,
    val stars: Int,
    /** A new drawing for this place was left halfway. */
    val isRedrawn: Boolean,
    val isDrawable: Boolean,
    /** A hidden extra has no stars to earn. */
    val isExtra: Boolean,
)

/** What the picture holds at [placeId], or null while nothing is drawn there. */
internal fun placedView(state: CampaignUiState, placeId: String): PlacedView? {
    val progress = state.progress
    val drawing = progress.placed[placeId]
    val place = CampaignRoute.place(placeId)
    if (drawing == null || place == null) return null
    return PlacedView(
        placeId = placeId,
        drawing = drawing,
        stars = drawing.stars,
        isRedrawn = placeId in progress.unfinished,
        isDrawable = state.canDraw(placeId),
        isExtra = place.isExtra,
    )
}

/**
 * A drawing that is already in the picture, large enough to look at. The player can keep it or draw something there
 * again, for the fun of it or for the stars that are still missing.
 */
@Composable
internal fun PlacedDrawingDialog(view: PlacedView, onDraw: () -> Unit, onClose: () -> Unit) {
    val drawing = view.drawing
    // A redraw that was left halfway goes on where it stopped.
    val draw = if (view.isRedrawn) R.string.campaign_help_keep else R.string.campaign_draw_again
    DoodleDialog(
        title = doodleName(drawing.promptId),
        onDismiss = onClose,
        modifier = Modifier.testTag("journey_placed_drawing"),
        parts =
            DialogParts(
                alignment = Alignment.CenterHorizontally,
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(draw),
                                onClick = onDraw,
                                tag = "journey_draw_again",
                                isEnabled = view.isDrawable,
                            ),
                        dismiss = DialogAction(stringResource(R.string.close), onClose, "journey_close_drawing"),
                    )
                },
            ),
    ) {
        if (!view.isExtra) StarRow(view.stars, size = 32.dp)
        val snapshot = remember(drawing) { DrawingSnapshot(strokes = drawing.strokes, revision = 0, editEpoch = 0) }
        InkPicture(Modifier.fillMaxWidth().aspectRatio(1f)) { snapshot }
    }
}
