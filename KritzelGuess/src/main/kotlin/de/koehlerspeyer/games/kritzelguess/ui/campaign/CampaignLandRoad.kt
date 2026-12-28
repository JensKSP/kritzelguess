/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.util.lerp
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.polygon
import kotlin.math.hypot
import kotlin.random.Random

/** A point in the middle of a road or river, which is [width] units wide there. */
internal data class WayPoint(val x: Float, val y: Float, val width: Float)

/** The points of a way, written as "x,y,width" with spaces between them. */
internal fun wayPoints(points: String) =
    points.split(" ").map { point ->
        val (x, y, width) = point.split(",").map { it.toFloat() }
        WayPoint(x = x, y = y, width = width)
    }

/** The road through the whole land. [reach] tells for each stop how many of its points lead there. */
internal class LandRoad(points: String, private val reach: Map<String, Int>) : LandLayer {
    private val way = wayPoints(points).smooth()

    /** The ground that the road covers, piece by piece. */
    val areas = way.zipWithNext { from, to ->
        Rect(offset = Offset(x = from.x, y = from.y), size = Size.Zero)
            .union(Rect(offset = Offset(x = to.x, y = to.y), size = Size.Zero))
            .inflate(maxOf(a = from.width, b = to.width) / 2 + ROAD_EDGE)
    }

    // A few pebbles instead of a line in the middle, so it stays a country road.
    private val pebbles =
        Random(PEBBLES).let { random ->
            way.filterIndexed { index, _ -> index % PEBBLE_STEP == PEBBLE_STEP / 2 }
                .map { point ->
                    oval(
                        x = point.x + random.nextFloat() * PEBBLE_SPREAD - PEBBLE_SPREAD / 2,
                        y = point.y + (random.nextFloat() - HALF) * point.width * SLANT * HALF,
                        radiusX = point.width * PEBBLE_SIZE,
                        radiusY = point.width * PEBBLE_SIZE * HALF,
                        color = Pebble,
                    )
                }
        }

    /** The road, which is trodden as far as the [furthest] stop. */
    fun layers(furthest: String): List<DoodleLayer> {
        val trodden = way.take((reach.getValue(furthest) - 1) * STEPS + 1)
        return listOf(
            road(way.ribbon(grow = ROAD_EDGE), RoadEdge),
            road(way.ribbon(), QuietRoad),
            road(trodden.ribbon(), OpenRoad),
        ) + pebbles
    }

    private fun road(path: Path, color: Color) = DoodleLayer(path, fill = color, pen = null)
}

/** A trodden path from the road to a door. */
internal fun trail(points: String): LandItem {
    val way = wayPoints(points).smooth()
    return LandItem(
        CampaignPainting(
            listOf(
                DoodleLayer(way.ribbon(grow = TRAIL_EDGE), fill = RoadEdge, pen = null),
                DoodleLayer(way.ribbon(), fill = QuietTrail, pen = null),
            ),
        ),
    )
}

/** A river with its sandy banks. A light stripe shows how it flows. */
internal fun river(points: String): LandItem {
    val way = wayPoints(points).smooth()
    return LandItem(
        CampaignPainting(
            listOf(
                DoodleLayer(way.ribbon(grow = BANK), fill = Sand, pen = null),
                DoodleLayer(way.ribbon(), fill = Water, pen = null),
                DoodleLayer(way.map { it.copy(width = it.width * CURRENT) }.ribbon(), fill = LightWater, pen = null),
            ),
        ),
    )
}

// A curve through all the points, with a few steps from each one to the next.
internal fun List<WayPoint>.smooth(): List<WayPoint> {
    val ends = listOf(first()) + this + last()
    val curve =
        ends.windowed(size = 4).flatMap { four ->
            (0 until STEPS).map { step ->
                val share = step / STEPS.toFloat()
                fun mix(value: (WayPoint) -> Float) = curve(four.map(value), share)
                WayPoint(x = mix { it.x }, y = mix { it.y }, width = mix { it.width })
            }
        }
    return curve + last()
}

// Catmull and Rom's spline from the second to the third of the four [points].
private fun curve(points: List<Float>, share: Float): Float {
    val (before, from, to, after) = points
    val middle = lerp(start = from, stop = to, fraction = share)
    val near =
        lerp(start = lerp(start = before, stop = from, fraction = share + 1), stop = middle, fraction = (share + 1) / 2)
    val far = lerp(start = middle, stop = lerp(start = to, stop = after, fraction = share - 1), fraction = share / 2)
    return lerp(start = near, stop = far, fraction = share)
}

// Seen at a slant from above, a way is narrower where it runs across.
internal fun List<WayPoint>.ribbon(grow: Float = 0f): Path {
    val sides = mapIndexed { index, point ->
        val before = this[maxOf(a = 0, b = index - 1)]
        val after = this[minOf(a = lastIndex, b = index + 1)]
        val along = Offset(x = after.x - before.x, y = (after.y - before.y) / SLANT)
        val length = hypot(x = along.x, y = along.y).coerceAtLeast(1f)
        val half = point.width / 2 + grow
        val out = Offset(x = -along.y / length * half, y = along.x / length * half * SLANT)
        val middle = Offset(x = point.x, y = point.y)
        middle + out to middle - out
    }
    return polygon(sides.map { it.first } + sides.asReversed().map { it.second })
}

private const val STEPS = 14
private const val HALF = .5f
private const val SLANT = .62f
internal const val ROAD_EDGE = 2.5f
private const val TRAIL_EDGE = 1.2f
private const val BANK = 4f
private const val CURRENT = .28f

private const val PEBBLES = 3
private const val PEBBLE_STEP = 9
private const val PEBBLE_SPREAD = 8f
private const val PEBBLE_SIZE = .055f

internal val RoadEdge = Color(0xFFC9B07A)
private val OpenRoad = Color(0xFFF1DDA6)
private val QuietRoad = Color(0xFFE6DAC0)
internal val QuietTrail = Color(0xFFEFDDB0)
private val Pebble = Color(0xFFD3BB86)
internal val Sand = Color(0xFFEBD9AE)
internal val Water = Color(0xFF8CC4E6)
internal val LightWater = Color(0xFFA9D6EF)
