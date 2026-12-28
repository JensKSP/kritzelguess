/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the eraser does not touch looks the same as before, in the lines as [traceStroke] draws them. */
class ErasedShapeTest {
    // The first corner is tiny and sits between long ways, the second one is wide.
    @Test
    fun untouchedCornersStay() {
        val corners = stroke(100f to 100f, 600f to 100f, 601f to 104f, 601f to 600f, 100f to 600f)
        val rest = listOf(corners).rubbed(from = PaperSpot(x = 200f, y = 600f), to = PaperSpot(x = 200f, y = 600f))
        assertEquals(2, rest.size)
        assertKept(corners, rest) { it.x < 300f && it.y > 500f }
    }

    @Test
    fun anyLineKeepsItsShape() {
        repeat(200) { seed ->
            val random = Random(seed)
            val line =
                stroke(*Array(random.nextInt(from = 3, until = 12)) { random.coordinate() to random.coordinate() })
            val drawn = line.points.asDrawn()
            assertSame("seed $seed: cutting again changes nothing", drawn, drawn.asDrawn())
            assertKept(line, listOf(line.copy(points = drawn)), seed) { false }
        }
    }

    // A finger that rubs slowly along the end of a line cuts it with every move.
    @Test
    fun longRubKeepsTheRest() {
        val turns = 400
        val spiral =
            stroke(
                *Array(turns) { step ->
                    val angle = step * 6 * PI / turns
                    val radius = 60 + step
                    (512 + radius * cos(angle)).toFloat() to (512 + radius * sin(angle)).toFloat()
                },
            )
        val zigzag = stroke(100f to 100f, 900f to 200f, 100f to 300f, 900f to 400f, 100f to 500f, 900f to 600f)
        listOf(spiral, zigzag).forEach { line ->
            val end = line.points.last()
            val before = line.points[line.points.lastIndex - 1]
            val spots =
                List(300) { step ->
                    between(start = end, end = before, share = step / 600f).let { PaperSpot(x = it.x, y = it.y) }
                }
            val rest = spots.zipWithNext().fold(listOf(line)) { ink, (from, to) -> ink.rubbed(from, to) }
            assertTrue(rest != listOf(line))
            assertKept(line, rest) { point -> spots.any { it.distanceTo(point) < ERASER_RADIUS + EDGE } }
        }
    }

    private fun Random.coordinate() = nextDouble(from = 0.0, until = 1000.0).toFloat()

    private fun stroke(vararg way: Pair<Float, Float>) =
        Stroke(way.map { (x, y) -> StrokePoint(x = x, y = y, timestampMs = 0) }, width = 24f)

    // Each spot of the old ink, except where the eraser was, has ink close to it, and there is no ink elsewhere.
    private fun assertKept(line: Stroke, rest: List<Stroke>, seed: Int = 0, isErased: (PaperSpot) -> Boolean) {
        val old = line.ink()
        val new = rest.map { it.ink() }
        val lost = old.filterNot(isErased).maxOf { spot -> new.minOf { it.distanceTo(spot) } }
        val added = new.flatten().maxOf { old.distanceTo(it) }
        assertTrue("seed $seed: the old line is $lost away", lost <= TOLERANCE)
        assertTrue("seed $seed: the new line is $added away", added <= TOLERANCE)
    }

    // Spots on the curves, as the player sees them.
    private fun Stroke.ink(): List<PaperSpot> {
        val spots = mutableListOf<PaperSpot>()
        traceStroke(
            points,
            object : StrokePath {
                override fun move(x: Float, y: Float) {
                    spots += PaperSpot(x = x, y = y)
                }

                override fun quadratic(cx: Float, cy: Float, x: Float, y: Float) {
                    val start = spots.last()
                    (1..STEPS).mapTo(spots) { step ->
                        val share = step.toFloat() / STEPS
                        val rest = 1 - share
                        PaperSpot(
                            x = rest * rest * start.x + 2 * rest * share * cx + share * share * x,
                            y = rest * rest * start.y + 2 * rest * share * cy + share * share * y,
                        )
                    }
                }

                override fun line(x: Float, y: Float) {
                    spots += PaperSpot(x = x, y = y)
                }
            },
        )
        return spots
    }

    private fun List<PaperSpot>.distanceTo(spot: PaperSpot): Float =
        zipWithNext().minOfOrNull { (start, end) -> spot.distanceTo(start, end) } ?: Float.MAX_VALUE

    private fun PaperSpot.distanceTo(other: PaperSpot) = hypot(x = x - other.x, y = y - other.y)

    private fun PaperSpot.distanceTo(start: PaperSpot, end: PaperSpot): Float {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val length = dx * dx + dy * dy
        val along = (x - start.x) * dx + (y - start.y) * dy
        // Both ends may be the same spot.
        val share = (along / length.coerceAtLeast(Float.MIN_VALUE)).coerceIn(minimumValue = 0f, maximumValue = 1f)
        return distanceTo(PaperSpot(x = start.x + dx * share, y = start.y + dy * share))
    }

    private companion object {
        const val STEPS = 12

        // Of a line that is 24 units wide.
        const val TOLERANCE = 1.5f * LINE_ACCURACY

        // The rounding of the line right beside the eraser.
        const val EDGE = 8f
    }
}
