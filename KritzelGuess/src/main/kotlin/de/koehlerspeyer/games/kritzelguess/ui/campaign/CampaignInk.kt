/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.ui.DialogCloseButton
import de.koehlerspeyer.games.kritzelguess.ui.DialogParts
import de.koehlerspeyer.games.kritzelguess.ui.DoodleDialog
import de.koehlerspeyer.games.kritzelguess.ui.doodleName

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
