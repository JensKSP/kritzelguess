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
    @Test
    fun fillsWhatTheOutsideCannotReach() {
        // The box has a gap that is narrow enough to bridge and a hole inside that stays filled.
        val shape = traceShape(mask { x, y -> isBox(x, y) && !(y == 20 && x in 45..49) })
        assertBounds(shape = shape, left = 20f, top = 20f, right = 80f, bottom = 70f)
        assertEquals(60f * 50f, area(shape), 60f)
    }

    @Test
    fun dropsLooseLinesAndOtherObjects() {
        val stain = traceShape(mask { x, y -> isBox(x, y) || y in 5..7 && x in 5..7 })
        assertBounds(shape = stain, left = 20f, top = 20f, right = 80f, bottom = 70f)
        // A whisker of 16 pixels leaves no more than a small bump where it grew.
        val whisker = traceShape(mask { x, y -> isBox(x, y) || y in 40..42 && x in 80..95 })
        assertTrue("${whisker.maxOf { it.x }}", whisker.maxOf { it.x } < 84f)
    }

    @Test
    fun emptyExampleHasNoShape() {
        assertEquals(emptyList<Offset>(), traceShape(CampaignShapeMask(side = 100)))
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
    fun everyFarmPromptHasAShape() {
        CampaignRoute.farm.places.forEach { place ->
            val outline = checkNotNull(outline(place.promptId)) { place.promptId }
            val bounds = outline.size
            assertTrue("${place.promptId}: $bounds", bounds.width in 80f..224f && bounds.height in 80f..224f)
        }
    }

    @Test
    fun coopHasHatchesButNoHen() {
        val coop = checkNotNull(outline("chicken_coop"))
        assertEquals(2, coop.openings.size)
        // With the hen, the example is about twice as high.
        assertTrue("${coop.size}", coop.size.height < 140f)
        assertEquals(emptyList<List<Offset>>(), checkNotNull(outline("barn")).openings)
    }

    private fun outline(promptId: String): PromptOutline? {
        val example = ImageIO.read(File("src/main/assets/references/$promptId.png"))
        return traceExample(promptId = promptId, side = example.width) { x, y ->
            example.raster.getSample(x, y, 0) < 128
        }
    }

    private fun mask(isFilled: (Int, Int) -> Boolean) =
        CampaignShapeMask(side = 100).filledWhere { isFilled(it.x, it.y) }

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
    }
}
