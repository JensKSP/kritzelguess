/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.campaign.PlacedDrawing
import de.koehlerspeyer.games.kritzelguess.ui.DialogAction
import de.koehlerspeyer.games.kritzelguess.ui.DialogButtons
import de.koehlerspeyer.games.kritzelguess.ui.DialogCloseButton
import de.koehlerspeyer.games.kritzelguess.ui.DialogParts
import de.koehlerspeyer.games.kritzelguess.ui.DoodleDialog
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

/** The player's strokes on a piece of paper, framed as on the drawing canvas. */
@Composable
internal fun InkPicture(modifier: Modifier = Modifier, drawing: () -> DrawingSnapshot) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = Paper,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                DrawingBitmapRenderer.drawInto(
                    canvas = canvas.nativeCanvas,
                    snapshot = drawing(),
                    size = size.minDimension,
                    color = Ink.toArgb(),
                )
            }
        }
    }
}

/** A drawing that is already in the picture, large enough to look at. The player can keep it or draw it again. */
@Composable
internal fun PlacedDrawingDialog(
    drawing: PlacedDrawing,
    isRedrawn: Boolean,
    onDraw: (() -> Unit)?,
    onClose: () -> Unit,
) {
    // A redraw that was left halfway goes on where it stopped.
    val draw = if (isRedrawn) R.string.campaign_help_keep else R.string.campaign_draw_again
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
                                onClick = { onDraw?.invoke() },
                                tag = "journey_draw_again",
                                isEnabled = onDraw != null,
                            ),
                        dismiss = DialogAction(stringResource(R.string.close), onClose, "journey_close_drawing"),
                    )
                },
            ),
    ) {
        StarRow(drawing.stars, size = 32.dp)
        val snapshot = remember(drawing) { DrawingSnapshot(strokes = drawing.strokes, revision = 0, editEpoch = 0) }
        InkPicture(Modifier.fillMaxWidth().aspectRatio(1f)) { snapshot }
    }
}

/** The bundled example. It never reaches the paper, and closing it shows the same drawing as before. */
@Composable
internal fun CampaignExample(promptId: String, onClose: () -> Unit) {
    DoodleDialog(
        title = doodleName(promptId),
        onDismiss = onClose,
        modifier = Modifier.testTag("journey_example"),
        parts =
            DialogParts(
                alignment = Alignment.CenterHorizontally,
                buttons = {
                    DialogCloseButton(
                        stringResource(R.string.campaign_help_keep),
                        onClose,
                        Modifier.testTag("journey_example_close"),
                    )
                },
            ),
    ) {
        ExampleImage(examplePicture(promptId), Modifier.fillMaxWidth().aspectRatio(1f))
    }
}

/** An example on white paper, as its lines are black in the dark theme too. */
@Composable
internal fun ExampleImage(picture: Bitmap?, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box {
            picture?.let {
                Image(bitmap = it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** The bundled example, or null until it is read. */
@Composable
internal fun examplePicture(promptId: String, isThumbnail: Boolean = false): Bitmap? {
    val context = LocalContext.current
    val picture by
        produceState<Bitmap?>(initialValue = null, key1 = promptId, key2 = isThumbnail) {
            value = DrawingCollectionRepository(context).loadExample(promptId, isThumbnail)
        }
    return picture
}
