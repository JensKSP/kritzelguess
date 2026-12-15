/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository

private data class Pictures(val drawing: Bitmap? = null, val example: Bitmap? = null)

@Composable
internal fun CollectionThumbnail(
    id: String,
    pictures: DrawingCollectionRepository,
    recognized: Int,
    modifier: Modifier = Modifier,
) {
    val images by
        produceState(initialValue = Pictures(), key1 = pictures, key2 = id, key3 = recognized) {
            // Older games counted attempts but did not keep the actual drawing.
            val drawing = if (recognized > 0) pictures.loadPicture(id, isThumbnail = true) else null
            value =
                if (drawing != null) {
                    Pictures(drawing = drawing)
                } else {
                    Pictures(example = pictures.loadExample(id, isThumbnail = true))
                }
        }
    val tag = if (images.drawing != null) "ink_$id" else "example_$id"
    Picture(images.drawing ?: images.example, modifier, tag)
}

@Composable
internal fun CollectionPictureDialog(
    id: String,
    pictures: DrawingCollectionRepository,
    recognized: Int,
    onPractice: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isExample by rememberSaveable(id) { mutableStateOf(false) }
    val images by
        produceState(initialValue = Pictures(), key1 = pictures, key2 = id, key3 = recognized) {
            val drawing = if (recognized > 0) pictures.loadPicture(id) else null
            value = Pictures(drawing, pictures.loadExample(id))
        }
    DoodleDialog(
        title = doodleName(id),
        onDismiss = onDismiss,
        modifier = Modifier.testTag("collection_preview"),
        parts =
            DialogParts(
                alignment = Alignment.CenterHorizontally,
                buttons = {
                    DialogButtons(
                        confirm = DialogAction(stringResource(R.string.practice), onPractice, "practice_start"),
                        dismiss = DialogAction(stringResource(R.string.close), onDismiss, "preview_close"),
                    )
                },
            ),
    ) {
        if (images.drawing != null && images.example != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                FilterChip(
                    selected = !isExample,
                    onClick = { isExample = false },
                    label = { Text(stringResource(R.string.drawings_mine)) },
                    modifier = Modifier.testTag("preview_mine"),
                )
                FilterChip(
                    selected = isExample,
                    onClick = { isExample = true },
                    label = { Text(stringResource(R.string.drawings_example)) },
                    modifier = Modifier.testTag("preview_example"),
                )
            }
        }
        val isShowingExample = images.drawing == null || isExample && images.example != null
        if (isShowingExample) {
            Picture(images.example, Modifier, "preview_sample_picture")
        } else {
            Picture(images.drawing, Modifier, "preview_own_picture")
        }
    }
}

// Both the saved ink and the examples are black on white paper, even in the dark theme.
@Composable
private fun Picture(bitmap: Bitmap?, modifier: Modifier, tag: String) {
    Box(modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.small).background(Color.White)) {
        bitmap?.let { picture ->
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().testTag(tag),
            )
        }
    }
}
