/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ml

import android.content.res.AssetManager
import com.turbodoodle.game.data.LabelCatalog
import com.turbodoodle.game.drawing.DrawingSnapshot
import com.turbodoodle.game.drawing.StrokePoint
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
object SketchformerPreprocessor {
    fun preprocess(drawing: DrawingSnapshot): ByteBuffer {
        val allPoints = drawing.strokes.flatMap { it.points }
        val span =
            if (allPoints.isEmpty()) 1f
            else
                max(
                        allPoints.maxOf { it.x } - allPoints.minOf { it.x },
                        allPoints.maxOf { it.y } - allPoints.minOf { it.y },
                    )
                    .coerceAtLeast(1f)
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
                            (point.x - old.x).coerceIn(-MAX_MOVEMENT, MAX_MOVEMENT),
                            (point.y - old.y).coerceIn(-MAX_MOVEMENT, MAX_MOVEMENT),
                            if (index == line.lastIndex) 1f else 0f,
                        )
                }
                previous = point
            }
        }
        val retained = relative.take(MAX_SEQUENCE_LENGTH)
        var x = 0f
        var y = 0f
        var minX = 0f
        var maxX = 0f
        var minY = 0f
        var maxY = 0f
        retained.forEach {
            x += it[0]
            y += it[1]
            minX = minOf(minX, x)
            maxX = maxOf(maxX, x)
            minY = minOf(minY, y)
            maxY = maxOf(maxY, y)
        }
        val scale = max(maxX - minX, maxY - minY).coerceAtLeast(1f)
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
                val distance = segmentDistance(points[index], points[first], points[last])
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
        visit(0, points.lastIndex)
        return points.filterIndexed { index, _ -> keep[index] }
    }

    private fun segmentDistance(point: StrokePoint, start: StrokePoint, end: StrokePoint): Float {
        val dx = end.x - start.x
        val dy = end.y - start.y
        if (dx == 0f && dy == 0f)
            return sqrt(
                (point.x - start.x) * (point.x - start.x) + (point.y - start.y) * (point.y - start.y),
            )
        val ratio = (((point.x - start.x) * dx + (point.y - start.y) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        return sqrt(
            (point.x - (start.x + ratio * dx)) * (point.x - (start.x + ratio * dx)) +
                (point.y - (start.y + ratio * dy)) * (point.y - (start.y + ratio * dy)),
        )
    }
}

class StrokeTFLiteDoodleClassifier(
    assets: AssetManager,
    private val modelCatalog: LabelCatalog,
    val catalog: LabelCatalog = modelCatalog,
    modelPath: String = "ml/sketchformer-345.tflite",
) : AutoCloseable {
    private val interpreter: Interpreter
    private val output = Array(1) { FloatArray(modelCatalog.ids.size) }
    private val included = catalog.ids.toHashSet()

    init {
        val model =
            assets.openFd(modelPath).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                    channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.declaredLength)
                }
            }
        interpreter = Interpreter(model, Interpreter.Options().setNumThreads(2))
        try {
            require(interpreter.inputTensorCount == 1 && interpreter.outputTensorCount == 1)
            require(
                interpreter
                    .getInputTensor(0)
                    .shape()
                    .contentEquals(
                        intArrayOf(BATCH_SIZE, MAX_SEQUENCE_LENGTH, STROKE_FEATURES),
                    ),
            )
            require(
                interpreter
                    .getOutputTensor(0)
                    .shape()
                    .contentEquals(
                        intArrayOf(BATCH_SIZE, modelCatalog.ids.size),
                    ),
            )
            require(
                interpreter.getInputTensor(0).dataType().name == "FLOAT32" &&
                    interpreter.getOutputTensor(0).dataType().name == "FLOAT32",
            )
            require(catalog.ids.all { it in modelCatalog.ids })
        } catch (failure: Exception) {
            interpreter.close()
            throw failure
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

class StrokeAnalysisEngine(
    override val info: ClassifierInfo,
    private val classifier: StrokeTFLiteDoodleClassifier,
) : AnalysisEngine {
    override suspend fun analyze(request: AnalysisRequest): AnalysisResult {
        check(android.os.Looper.myLooper() != android.os.Looper.getMainLooper())
        return AnalysisResult(classifier.classify(request.drawing), WritingDetection.Unavailable)
    }

    override fun close() = classifier.close()
}
