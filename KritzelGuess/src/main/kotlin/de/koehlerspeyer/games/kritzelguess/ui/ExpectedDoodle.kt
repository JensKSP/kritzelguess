/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.DoodleExamples
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ExpectedDoodle(target: String, model: DoodleModel, ioDispatcher: CoroutineDispatcher = Dispatchers.IO) {
    val assets = LocalContext.current.assets
    val bitmap by
        produceState<ImageBitmap?>(initialValue = null, key1 = target, key2 = model, key3 = assets to ioDispatcher) {
            value = null
            value =
                withContext(ioDispatcher) {
                    DoodleExamples.read(assets)[model]?.get(DoodleExamples.labelKey(target))?.let { example ->
                        DrawingBitmapRenderer.render(example.toSnapshot()).asImageBitmap()
                    }
                }
        }
    bitmap?.let { image ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Image(
                image,
                stringResource(R.string.expected_doodle_description, humanizeLabel(target)),
                Modifier.size(120.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .testTag("expected_doodle"),
            )
            Text(stringResource(R.string.expected_doodle_caption), style = MaterialTheme.typography.labelMedium)
        }
    }
}
