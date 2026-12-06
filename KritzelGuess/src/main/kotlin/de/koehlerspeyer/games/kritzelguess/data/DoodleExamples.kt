/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.res.AssetManager
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.ml.DoodleModel
import java.io.DataInputStream
import java.util.Locale

private const val COORDINATE_MASK = 0xff
private const val EXAMPLE_SCALE = 3f
private const val EXAMPLE_OFFSET = 128f
private const val EXAMPLE_BRUSH_WIDTH = 24f
private const val DIFFICULT_MODEL_MASK = 4

/** Byte coordinates preserve the original simplified Quick Draw strokes without storing bitmaps. */
internal data class DoodleExample(val strokes: List<ByteArray>) {
    fun toSnapshot(): DrawingSnapshot {
        val points = strokes.map { stroke ->
            List(stroke.size / 2) { index ->
                StrokePoint(
                    x = (stroke[index * 2].toInt() and COORDINATE_MASK) * EXAMPLE_SCALE + EXAMPLE_OFFSET,
                    y = (stroke[index * 2 + 1].toInt() and COORDINATE_MASK) * EXAMPLE_SCALE + EXAMPLE_OFFSET,
                    timestampMs = 0,
                )
            }
        }
        return DrawingSnapshot(points.map { Stroke(it, EXAMPLE_BRUSH_WIDTH) }, revision = 1, editEpoch = 0)
    }
}

internal object DoodleExamples {
    const val ASSET_PATH = "examples/doodles.bin"
    private const val FORMAT_MAGIC = 0x54444531 // TDE1

    fun read(assets: AssetManager): Map<DoodleModel, Map<String, DoodleExample>> =
        assets.open(ASSET_PATH).use { source ->
            DataInputStream(source).use(::read)
        }

    private fun read(input: DataInputStream): Map<DoodleModel, Map<String, DoodleExample>> {
        require(input.readInt() == FORMAT_MAGIC) { "Unsupported doodle example format" }
        val examples = DoodleModel.entries.associateWith { mutableMapOf<String, DoodleExample>() }
        repeat(input.readUnsignedShort()) {
            val label = input.readUTF()
            val models = input.readUnsignedByte()
            val strokes =
                List(input.readUnsignedShort()) {
                    ByteArray(input.readUnsignedShort() * 2).also(input::readFully)
                }
            val example = DoodleExample(strokes)
            DoodleModel.entries.forEach { model ->
                if (models and modelMask(model) != 0) {
                    require(examples.getValue(model).put(label, example) == null)
                }
            }
        }
        require(input.read() == -1) { "Unexpected trailing doodle data" }
        return examples
    }

    fun labelKey(label: String): String = label.lowercase(Locale.ROOT).replace(oldChar = '_', newChar = ' ')

    private fun modelMask(model: DoodleModel): Int =
        when (model) {
            DoodleModel.QUICK_DRAW_100 -> 1
            DoodleModel.QUICK_DRAW_200 -> 2
            DoodleModel.QUICK_DRAW_345 -> DIFFICULT_MODEL_MASK
        }
}
