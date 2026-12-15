/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import androidx.core.util.tryWrite
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBitmapRenderer
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The latest recognized drawing per prompt, stored as a private image without stroke times or player names. */
internal class DrawingCollectionRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val app = context.applicationContext
    private val directory = File(app.filesDir, "recognized-drawings")
    private val catalog by lazy { app.resources.getStringArray(R.array.doodle_ids).toSet() }

    private suspend fun <T> access(block: () -> T): T = lock.withLock { withContext(ioDispatcher) { block() } }

    suspend fun record(id: String, snapshot: DrawingSnapshot) = access {
        if (id in catalog && !snapshot.isEmpty) savePicture(id, snapshot)
    }

    private fun savePicture(id: String, snapshot: DrawingSnapshot) {
        val bitmap = DrawingBitmapRenderer.render(snapshot)
        try {
            AtomicFile(picture(id)).tryWrite { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output)) {
                    throw IOException("Could not encode drawing")
                }
            }
        } catch (_: IOException) {
            // An interrupted write or a full disk leaves the previous picture intact.
            return
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun loadPicture(id: String, isThumbnail: Boolean = false): Bitmap? = access {
        val options = BitmapFactory.Options().apply { inSampleSize = if (isThumbnail) THUMBNAIL_SAMPLE else 1 }
        if (id in catalog && picture(id).isFile) BitmapFactory.decodeFile(picture(id).path, options) else null
    }

    suspend fun loadExample(id: String, isThumbnail: Boolean = false): Bitmap? =
        withContext(ioDispatcher) {
            try {
                app.assets.open("references/$id.png").use { stream ->
                    val options = BitmapFactory.Options().apply { inSampleSize = if (isThumbnail) 2 else 1 }
                    BitmapFactory.decodeStream(stream, null, options)
                }
            } catch (_: FileNotFoundException) {
                null
            }
        }

    private fun picture(id: String) = File(directory, "$id.png")

    private companion object {
        const val THUMBNAIL_SAMPLE = 4
        const val PNG_QUALITY = 100

        // A newly opened collection must see any write still pending from the last round.
        val lock = Mutex()
    }
}
