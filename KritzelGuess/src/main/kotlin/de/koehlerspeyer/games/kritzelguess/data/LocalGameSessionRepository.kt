/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import android.util.AtomicFile
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.LocalGameCheckpoint
import de.koehlerspeyer.games.kritzelguess.game.LocalGameCheckpointCodec
import de.koehlerspeyer.games.kritzelguess.game.LocalGameSessionStore
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.ModelTiming
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** One local suspended game. Atomic replacement prevents partial writes from losing a usable checkpoint. */
internal class LocalGameSessionRepository(context: Context) : LocalGameSessionStore {
    private val file = AtomicFile(File(context.filesDir, "local-game.gz"))
    private val modelVersion = context.assets.open("ml/manifest.json").bufferedReader().use { it.readText() }

    override fun load(): LocalGameCheckpoint? {
        if (!file.baseFile.exists()) return null
        return try {
            file.openRead().use { input ->
                GZIPInputStream(input).use { compressed ->
                    DataInputStream(compressed).use { data ->
                        require(data.readUTF() == modelVersion)
                        LocalGameCheckpointCodec.read(data)
                    }
                }
            }
        } catch (_: IOException) {
            clear()
            null
        } catch (_: IllegalArgumentException) {
            clear()
            null
        } catch (_: IndexOutOfBoundsException) {
            clear()
            null
        }
    }

    override fun save(
        state: GameState,
        drawing: DrawingSnapshot,
        models: List<DrawingDifficulty>,
        timings: Map<DrawingDifficulty, ModelTiming>,
    ) {
        if (state.route != AppRoute.Game || state.isNetworkGame || models.isEmpty()) return
        val bytes =
            try {
                encode(LocalGameCheckpoint(state = state, drawing = drawing, roundModels = models, timings = timings))
            } catch (_: IllegalArgumentException) {
                clear()
                null
            }
        if (bytes != null) write(bytes)
    }

    private fun write(bytes: ByteArray) {
        val output =
            try {
                file.startWrite()
            } catch (_: IOException) {
                return
            }
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (_: IOException) {
            file.failWrite(output)
        }
    }

    private fun encode(checkpoint: LocalGameCheckpoint): ByteArray =
        ByteArrayOutputStream().use { output ->
            GZIPOutputStream(output).use { compressed ->
                DataOutputStream(compressed).use { data ->
                    data.writeUTF(modelVersion)
                    LocalGameCheckpointCodec.write(checkpoint, data)
                }
            }
            output.toByteArray()
        }

    override fun clear() = file.delete()
}
