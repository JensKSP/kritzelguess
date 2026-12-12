/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import java.io.File
import java.security.MessageDigest
import kotlin.math.ceil
import org.json.JSONObject

/** Largest missed detail as a fraction of the longer axis, comparing corresponding pen strokes. */
internal fun maxTraceDeviation(planned: DrawingSnapshot, actual: DrawingSnapshot): Float {
    if (planned.strokes.size != actual.strokes.size || actual.isEmpty || actual.strokes.any { it.points.isEmpty() }) {
        return 1f
    }
    val points = planned.strokes.flatMap { it.points }
    val span =
        maxOf(
            a = points.maxOf { it.x } - points.minOf { it.x },
            b = points.maxOf { it.y } - points.minOf { it.y },
            c = 1f,
        )
    // Check both vertices and segment interiors. Missing an edge can leave every vertex on other ink.
    val spacing = span * LocalReferenceTrace.MAX_TIMED_DEVIATION / 4f
    return planned.strokes.zip(actual.strokes).maxOf { (source, delivered) ->
        maxOf(
            a = missedInk(source = source, delivered = delivered, spacing = spacing),
            b = missedInk(source = delivered, delivered = source, spacing = spacing),
        )
    } / span
}

private fun missedInk(source: Stroke, delivered: Stroke, spacing: Float): Float {
    val path = delivered.points.map { Offset(x = it.x, y = it.y) }
    var start = source.points.first().let { Offset(x = it.x, y = it.y) }
    var worst = distanceToInk(start, path)
    for (point in source.points.drop(1)) {
        val end = Offset(x = point.x, y = point.y)
        val delta = end - start
        val steps = ceil(delta.getDistance() / spacing).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val position = start + delta * (i.toFloat() / steps)
            worst = maxOf(a = worst, b = distanceToInk(position, path))
        }
        worst = maxOf(a = worst, b = distanceToInk(end, path))
        start = end
    }
    return worst
}

private fun distanceToInk(position: Offset, path: List<Offset>): Float {
    var nearest = (position - path.first()).getDistance()
    for (i in 1 until path.size) {
        val origin = path[i - 1]
        val delta = path[i] - origin
        val offset = position - origin
        val lengthSquared = delta.getDistanceSquared()
        if (lengthSquared > 0) {
            val projection = (offset.x * delta.x + offset.y * delta.y) / lengthSquared
            val fraction = projection.coerceIn(minimumValue = 0f, maximumValue = 1f)
            nearest = minOf(a = nearest, b = (offset - delta * fraction).getDistance())
        }
    }
    return nearest
}

/** Only the media test package reads authored ink. The normal app has no prompt or playback interface. */
internal class CaptureDrawing(
    val target: String,
    val drawing: DrawingSnapshot,
    val sha256: String,
    val scene: CaptureScene,
) {
    fun createGame(activity: MainActivity, initial: GameViewModel): GameViewModel {
        val mode =
            GameMode.entries
                .filter { it.fixedModel != null }
                .singleOrNull { mode ->
                    val difficulty = checkNotNull(mode.fixedModel)
                    activity.assets.open("ml/${difficulty.name.lowercase()}.txt").bufferedReader().useLines {
                        it.contains(target)
                    }
                }
        requireNotNull(mode) { "Unknown or ambiguous drawing prompt: $target" }
        initial.home()
        // The game always loads Easy first. Keep its catalogue valid until the requested mode is active.
        val startup = if (mode == GameMode.EASY) emptyList() else checkNotNull(initial.catalog).ids
        val config = initial.config.copy(targetAllowlist = startup.toSet() + target)
        val container = AppContainer(activity.applicationContext, config)
        return ViewModelProvider(activity, container.viewModelFactory)["capture", GameViewModel::class.java].apply {
            setGameMode(mode)
            setRoundDuration(scene.roundSeconds * 1000L)
        }
    }

    /** Synchronize with the host's screen recorder without changing the round clock. */
    fun recorderCue(cue: String) {
        if (InstrumentationRegistry.getArguments().getString("mediaVideo") != "1") return
        val directory = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        val reply = File(directory, "$cue.ack")
        check(!reply.exists() && File(directory, cue).createNewFile())
        val deadline = SystemClock.elapsedRealtime() + 15_000
        while (!reply.exists()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Missing recorder acknowledgement for $cue" }
            SystemClock.sleep(40)
        }
    }

    companion object {
        fun read(brushWidth: Float): CaptureDrawing? {
            val target = InstrumentationRegistry.getArguments().getString("mediaTarget") ?: return null
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName.endsWith(".media.qa"))
            val source = File(context.filesDir, "media.json")
            require(source.length() in 1..512_000)
            val bytes = source.readBytes()
            val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            val settings = File(context.filesDir, "scene.json")
            require(settings.length() in 1..8192)
            val scene = CaptureScene(JSONObject(settings.readText()))
            return CaptureDrawing(
                target = target,
                drawing = parse(JSONObject(bytes.decodeToString()), target, brushWidth),
                sha256 = sha,
                scene = scene,
            )
        }

        fun parse(source: JSONObject, target: String, brushWidth: Float): DrawingSnapshot {
            require(source.getString("target") == target && source.getInt("version") == 1)
            val strokes = source.getJSONArray("strokes")
            require(strokes.length() in 1..100)
            var previous = -1L
            val ink =
                List(strokes.length()) { index ->
                    val path = strokes.getJSONArray(index)
                    require(path.length() >= 2)
                    val points =
                        List(path.length()) { i ->
                            val sample = path.getJSONArray(i)
                            require(sample.length() == 3)
                            val x = sample.getDouble(0).toFloat()
                            val y = sample.getDouble(1).toFloat()
                            val time = sample.getLong(2)
                            require(x in 0f..1024f && y in 0f..1024f)
                            require(time in 0L..60_000L && time > previous && sample.getDouble(2) == time.toDouble())
                            if (index > 0 && i == 0) require(time - previous >= 40L)
                            previous = time
                            StrokePoint(x = x, y = y, timestampMs = time)
                        }
                    Stroke(points = points, width = brushWidth)
                }
            return DrawingSnapshot(strokes = ink, revision = 0, editEpoch = 0)
        }
    }
}
