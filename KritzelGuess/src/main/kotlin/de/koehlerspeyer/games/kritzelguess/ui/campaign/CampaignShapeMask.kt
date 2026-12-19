/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset

/** Black and white cells of a square picture. Everything past its edge is white. */
internal class CampaignShapeMask(val side: Int, private val cells: BooleanArray = BooleanArray(side * side)) {
    init {
        require(cells.size == side * side)
    }

    val filled
        get() = cells.count { it }

    operator fun get(x: Int, y: Int) = x in 0 until side && y in 0 until side && cells[y * side + x]

    /** Fills every cell that [isFilled] picks, next to those already filled. */
    fun filledWhere(isFilled: (IntOffset) -> Boolean) =
        CampaignShapeMask(
            side,
            BooleanArray(cells.size) { cells[it] || isFilled(IntOffset(x = it % side, y = it / side)) },
        )

    fun inverted() = CampaignShapeMask(side, BooleanArray(cells.size) { !cells[it] })

    /** Adds every cell within [radius] of a filled one. */
    fun grown(radius: Int): CampaignShapeMask {
        val disc = (-radius..radius).flatMap { y -> (-radius..radius).map { x -> x to y } }
        // Half a cell more than the radius makes small discs round instead of pointed.
        val brush = disc.filter { (x, y) -> x * x + y * y <= radius * radius + radius }
        val result = cells.copyOf()
        // Only cells at a border can reach one that is still empty.
        forEachFilled { x, y ->
            if (NEIGHBORS.any { (dx, dy) -> !this[x + dx, y + dy] }) {
                brush.forEach { (dx, dy) ->
                    if (x + dx in 0 until side && y + dy in 0 until side) result[(y + dy) * side + x + dx] = true
                }
            }
        }
        return CampaignShapeMask(side, result)
    }

    /** The connected cells of the same colour as ([startX], [startY]). */
    fun areaAt(startX: Int, startY: Int): CampaignShapeMask {
        val isFilled = this[startX, startY]
        val area = BooleanArray(cells.size)
        val open = ArrayDeque(listOf(startY * side + startX))
        area[open.first()] = true
        while (open.isNotEmpty()) {
            val cell = open.removeLast()
            NEIGHBORS.forEach { (dx, dy) ->
                val x = cell % side + dx
                val y = cell / side + dy
                val next = y * side + x
                val isInside = x in 0 until side && y in 0 until side
                if (isInside && cells[next] == isFilled && !area[next]) {
                    area[next] = true
                    open += next
                }
            }
        }
        return CampaignShapeMask(side, area)
    }

    /** The largest connected shape, or null when nothing is filled. */
    fun largestShape(): CampaignShapeMask? {
        val seen = BooleanArray(cells.size)
        var largest: CampaignShapeMask? = null
        var largestSize = 0
        forEachFilled { x, y ->
            if (!seen[y * side + x]) {
                val shape = areaAt(startX = x, startY = y)
                shape.forEachFilled { shapeX, shapeY -> seen[shapeY * side + shapeX] = true }
                if (shape.filled > largestSize) {
                    largest = shape
                    largestSize = shape.filled
                }
            }
        }
        return largest
    }

    /** The corners passed when walking once around this connected shape, clockwise from its top edge. */
    fun border(): List<Offset> {
        val first = cells.indexOf(true)
        if (first < 0) return emptyList()
        val corners = mutableListOf<Offset>()
        var x = first % side
        var y = first / side
        var heading = Heading.Right
        do {
            corners += Offset(x = x.toFloat(), y = y.toFloat())
            // Turning left first keeps two cells that only touch at a corner together.
            heading =
                listOf(heading.left(), heading, heading.right(), heading.right().right()).first {
                    this[x + it.insideX, y + it.insideY] && !this[x + it.outsideX, y + it.outsideY]
                }
            x += heading.dx
            y += heading.dy
        } while (x != first % side || y != first / side)
        return corners
    }

    private inline fun forEachFilled(action: (x: Int, y: Int) -> Unit) {
        for (cell in cells.indices) {
            if (cells[cell]) action(cell % side, cell / side)
        }
    }
}

/**
 * The outline of what a line drawing shows: everything the outside cannot reach. Gaps in the lines are bridged first,
 * and whiskers or other loose lines are dropped at the end because they would only fray the shape. The picture needs an
 * empty margin, so that the outside reaches all sides.
 */
internal fun traceShape(ink: CampaignShapeMask): List<Offset> {
    val outside = ink.grown(GAP).areaAt(startX = 0, startY = 0)
    // The outside gets back what bridging the gaps took from it.
    val solid = outside.grown(GAP).inverted()
    val core = solid.inverted().grown(LOOSE_LINE).inverted()
    return core.grown(LOOSE_LINE).largestShape()?.smoothBorder().orEmpty()
}

/** The border without the steps of its cells, and with fewer corners. */
internal fun CampaignShapeMask.smoothBorder(): List<Offset> {
    val border = border()
    return border.indices.step(CORNER_STEP).map { corner ->
        val near = (-SMOOTHING..SMOOTHING).map { border[(corner + it).mod(border.size)] }
        Offset(x = near.map { it.x }.average().toFloat(), y = near.map { it.y }.average().toFloat())
    }
}

// The steps along the cells' edges, with the cell inside the shape on the right and the one outside on the left.
private enum class Heading(
    val dx: Int,
    val dy: Int,
    val insideX: Int,
    val insideY: Int,
    val outsideX: Int,
    val outsideY: Int,
) {
    Right(dx = 1, dy = 0, insideX = 0, insideY = 0, outsideX = 0, outsideY = -1),
    Down(dx = 0, dy = 1, insideX = -1, insideY = 0, outsideX = 0, outsideY = 0),
    Left(dx = -1, dy = 0, insideX = -1, insideY = -1, outsideX = -1, outsideY = 0),
    Up(dx = 0, dy = -1, insideX = 0, insideY = -1, outsideX = -1, outsideY = -1);

    fun right() = entries[(ordinal + 1) % entries.size]

    fun left() = entries[(ordinal + entries.size - 1) % entries.size]
}

private val NEIGHBORS = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)

// In pixels of the bundled examples, whose lines are 4 to 5 pixels wide. This keeps the space between two legs open.
private const val GAP = 4
private const val LOOSE_LINE = 4
private const val CORNER_STEP = 3
private const val SMOOTHING = 3
