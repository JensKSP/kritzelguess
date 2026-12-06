/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ml

import android.content.res.AssetManager
import android.os.Looper
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.sqrt
import org.tensorflow.lite.Interpreter

private const val MAX_SEQUENCE_LENGTH = 200
private const val STROKE_FEATURES = 5
private const val SOURCE_GRID_SIZE = 255f
private const val SIMPLIFICATION_GRID_UNITS = 2f
private const val MAX_MOVEMENT = 1000f
private const val FLOAT_BYTES = 4
private const val BATCH_SIZE = 1

/** Exact continuous-stroke preprocessing used by the published Sketchformer checkpoint. */
internal object SketchformerPreprocessor {
    fun preprocess(drawing: DrawingSnapshot): ByteBuffer {
        val allPoints = drawing.strokes.flatMap { it.points }
        val span =
            if (allPoints.isEmpty()) {
                1f
            } else {
                max(
                        a = allPoints.maxOf { it.x } - allPoints.minOf { it.x },
                        b = allPoints.maxOf { it.y } - allPoints.minOf { it.y },
                    )
                    .coerceAtLeast(1f)
            }
        val tolerance = span * SIMPLIFICATION_GRID_UNITS / SOURCE_GRID_SIZE
        val lines =
            drawing.strokes.mapNotNull { stroke ->
                simplify(stroke.points, tolerance).takeIf { it.isNotEmpty() }
            }
        val relative = mutableListOf<FloatArray>()
        var previous: StrokePoint? = null
        lines.forEach { line ->
            line.forEachIndexed { index, point ->
                previous?.let { old ->
                    relative +=
                        floatArrayOf(
                            (point.x - old.x).coerceIn(minimumValue = -MAX_MOVEMENT, maximumValue = MAX_MOVEMENT),
                            (point.y - old.y).coerceIn(minimumValue = -MAX_MOVEMENT, maximumValue = MAX_MOVEMENT),
                            if (index == line.lastIndex) 1f else 0f,
                        )
                }
                previous = point
            }
        }
        return packSequence(relative.take(MAX_SEQUENCE_LENGTH))
    }

    private fun packSequence(retained: List<FloatArray>): ByteBuffer {
        var x = 0f
        var y = 0f
        var minX = 0f
        var maxX = 0f
        var minY = 0f
        var maxY = 0f
        retained.forEach { point ->
            x += point[0]
            y += point[1]
            minX = minOf(a = minX, b = x)
            maxX = maxOf(a = maxX, b = x)
            minY = minOf(a = minY, b = y)
            maxY = maxOf(a = maxY, b = y)
        }
        val scale = max(a = maxX - minX, b = maxY - minY).coerceAtLeast(1f)
        val buffer =
            ByteBuffer.allocateDirect(MAX_SEQUENCE_LENGTH * STROKE_FEATURES * FLOAT_BYTES)
                .order(ByteOrder.nativeOrder())
        repeat(MAX_SEQUENCE_LENGTH) { index ->
            if (index < retained.size) {
                val point = retained[index]
                buffer.putFloat(point[0] / scale)
                buffer.putFloat(point[1] / scale)
                buffer.putFloat(1f - point[2])
                buffer.putFloat(point[2])
                buffer.putFloat(if (index == MAX_SEQUENCE_LENGTH - 1) 1f else 0f)
            } else {
                buffer.putFloat(0f)
                buffer.putFloat(0f)
                buffer.putFloat(0f)
                buffer.putFloat(0f)
                buffer.putFloat(1f)
            }
        }
        buffer.rewind()
        return buffer
    }

    private fun simplify(points: List<StrokePoint>, tolerance: Float): List<StrokePoint> {
        if (points.size <= 2) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        fun visit(first: Int, last: Int) {
            if (last <= first + 1) return
            var greatest = -1f
            var candidate = -1
            for (index in first + 1 until last) {
                val distance = segmentDistance(point = points[index], start = points[first], end = points[last])
                if (distance > greatest) {
                    greatest = distance
                    candidate = index
                }
            }
            if (greatest > tolerance) {
                keep[candidate] = true
                visit(first, candidate)
                visit(candidate, last)
            }
        }
        visit(first = 0, last = points.lastIndex)
        return points.filterIndexed { index, _ -> keep[index] }
    }

    private fun segmentDistance(point: StrokePoint, start: StrokePoint, end: StrokePoint): Float {
        val dx = end.x - start.x
        val dy = end.y - start.y
        if (dx == 0f && dy == 0f) {
            return sqrt(
                (point.x - start.x) * (point.x - start.x) + (point.y - start.y) * (point.y - start.y),
            )
        }
        val ratio =
            (((point.x - start.x) * dx + (point.y - start.y) * dy) / (dx * dx + dy * dy)).coerceIn(
                minimumValue = 0f,
                maximumValue = 1f,
            )
        return sqrt(
            (point.x - (start.x + ratio * dx)) * (point.x - (start.x + ratio * dx)) +
                (point.y - (start.y + ratio * dy)) * (point.y - (start.y + ratio * dy)),
        )
    }
}

internal class StrokeTFLiteDoodleClassifier(
    assets: AssetManager,
    private val modelCatalog: LabelCatalog,
    val catalog: LabelCatalog = modelCatalog,
    modelPath: String = "ml/sketchformer-345.tflite",
) : AutoCloseable {
    private val interpreter = loadValidated(assets, modelPath)
    private val output = Array(1) { FloatArray(modelCatalog.ids.size) }
    private val included = catalog.ids.toHashSet()

    private fun loadValidated(assets: AssetManager, modelPath: String): Interpreter {
        val model =
            assets.openFd(modelPath).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                    channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.declaredLength)
                }
            }
        val runtime = Interpreter(model, Interpreter.Options().setNumThreads(2))
        var isValidated = false
        try {
            require(runtime.inputTensorCount == 1 && runtime.outputTensorCount == 1)
            require(
                runtime
                    .getInputTensor(0)
                    .shape()
                    .contentEquals(
                        intArrayOf(BATCH_SIZE, MAX_SEQUENCE_LENGTH, STROKE_FEATURES),
                    ),
            )
            require(
                runtime
                    .getOutputTensor(0)
                    .shape()
                    .contentEquals(
                        intArrayOf(BATCH_SIZE, modelCatalog.ids.size),
                    ),
            )
            require(
                runtime.getInputTensor(0).dataType().name == "FLOAT32" &&
                    runtime.getOutputTensor(0).dataType().name == "FLOAT32",
            )
            require(catalog.ids.all { it in modelCatalog.ids })
            isValidated = true
            return runtime
        } finally {
            if (!isValidated) runtime.close()
        }
    }

    fun classify(drawing: DrawingSnapshot): List<Prediction> {
        if (drawing.isEmpty) return emptyList()
        interpreter.run(SketchformerPreprocessor.preprocess(drawing), output)
        val probabilities = OutputMath.probabilities(output[0], ModelSpec())
        val selected = modelCatalog.ids.indices.filter { modelCatalog.ids[it] in included }
        val selectedSum = selected.sumOf { probabilities[it].toDouble() }.toFloat()
        require(selectedSum.isFinite() && selectedSum > 0f)
        return selected
            .map { Prediction(modelCatalog.ids[it], probabilities[it] / selectedSum) }
            .sortedByDescending { it.confidence }
    }

    override fun close() = interpreter.close()
}

internal class StrokeAnalysisEngine(
    override val info: ClassifierInfo,
    private val classifier: StrokeTFLiteDoodleClassifier,
) : AnalysisEngine {
    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
        check(Looper.myLooper() != Looper.getMainLooper())
        return AnalysisResult(classifier.classify(request.drawing), WritingDetection.Unavailable)
    }

    override fun close() = classifier.close()
}
