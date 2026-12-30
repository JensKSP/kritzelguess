/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignShapeTest {
    private val words =
        CampaignRoute.stops
            .flatMap { it.everyPlace }
            .flatMapTo(linkedSetOf()) { place -> (place.choices + place.former).map { it.promptId } }

    @Test
    fun fillsWhatTheOutsideCannotReach() {
        // The box has a gap that is narrow enough to bridge and a hole inside that stays filled.
        val shape = traceEdge(mask { x, y -> isBox(x, y) && !(y == 20 && x in 45..49) })
        assertBounds(shape = shape, left = 20f, top = 20f, right = 80f, bottom = 70f)
        assertEquals(60f * 50f, area(shape), 60f)
    }

    @Test
    fun dropsLooseLinesAndOtherObjects() {
        val stain = traceEdge(mask { x, y -> isBox(x, y) || y in 5..7 && x in 5..7 })
        assertBounds(shape = stain, left = 20f, top = 20f, right = 80f, bottom = 70f)
        // A whisker of 16 pixels leaves no more than a small bump where it grew.
        val whisker = traceEdge(mask { x, y -> isBox(x, y) || y in 40..42 && x in 80..95 })
        assertTrue("${whisker.maxOf { it.x }}", whisker.maxOf { it.x } < 84f)
    }

    @Test
    fun emptyExampleHasNoShape() {
        assertTrue(traceShapes(CampaignShapeMask(side = 100)).isEmpty())
        assertNull(traceExample(promptId = "rabbit", side = 100) { _, _ -> false })
    }

    @Test
    fun borderWalksAroundEveryCorner() {
        val cells = listOf(2 to 2, 3 to 2, 2 to 3)
        val border = mask { x, y -> x to y in cells }.border()
        assertEquals(Offset(x = 2f, y = 2f), border.first())
        assertEquals(8, border.distinct().size)
        assertEquals(3f, area(border), 0f)
    }

    @Test
    fun everyChoiceHasAShape() {
        words.forEach { word ->
            val bounds = checkNotNull(outline(word)) { word }.size
            assertTrue("$word: $bounds", bounds.width in 60f..224f && bounds.height in 60f..224f)
        }
    }

    @Test
    fun shapesKeepTheirParts() {
        // A lollipop without its stick is only a circle.
        val cut = words.filter { word ->
            val example = ImageIO.read(File("src/main/assets/references/$word.png"))
            val ink =
                (0 until example.height).flatMap { y ->
                    (0 until example.width).filter { x -> example.raster.getSample(x, y, 0) < 128 }.map { it to y }
                }
            val shape = checkNotNull(outline(word)).size
            val width = ink.maxOf { it.first } - ink.minOf { it.first }
            val height = ink.maxOf { it.second } - ink.minOf { it.second }
            shape.width < width * WHOLE || shape.height < height * WHOLE
        }
        // These lose nothing but ties, feelers and a tongue.
        assertEquals(listOf("apron", "bee", "dragonfly", "snake"), cut)
    }

    @Test
    fun loosePiecesStayTogether() {
        val pieces = words.associateWith { checkNotNull(outline(it)).pieces.size }.filterValues { it > 1 }
        assertEquals(mapOf("flip_flops" to 2, "bell" to 2, "sun" to 9, "candle" to 2), pieces)
    }

    private fun traceEdge(ink: CampaignShapeMask) = traceShapes(ink).first().smoothBorder()

    private fun outline(promptId: String): PromptOutline? {
        val example = ImageIO.read(File("src/main/assets/references/$promptId.png"))
        return traceExample(promptId = promptId, side = example.width) { x, y ->
            example.raster.getSample(x, y, 0) < 128
        }
    }

    private fun mask(side: Int = 100, isFilled: (Int, Int) -> Boolean) =
        CampaignShapeMask(side).filledWhere { isFilled(it.x, it.y) }

    private fun isBox(x: Int, y: Int) = x in 20..79 && y in 20..69 && (x < 24 || x > 75 || y < 24 || y > 65)

    private fun assertBounds(shape: List<Offset>, left: Float, top: Float, right: Float, bottom: Float) {
        assertEquals(left, shape.minOf { it.x }, TOLERANCE)
        assertEquals(top, shape.minOf { it.y }, TOLERANCE)
        assertEquals(right, shape.maxOf { it.x }, TOLERANCE)
        assertEquals(bottom, shape.maxOf { it.y }, TOLERANCE)
    }

    private fun area(corners: List<Offset>) =
        corners
            .zip(corners.drop(1) + corners.first())
            .sumOf { (a, b) -> (a.x * b.y - b.x * a.y).toDouble() }
            .toFloat() / 2

    private companion object {
        const val TOLERANCE = 1.5f
        const val WHOLE = .9f
    }
}
