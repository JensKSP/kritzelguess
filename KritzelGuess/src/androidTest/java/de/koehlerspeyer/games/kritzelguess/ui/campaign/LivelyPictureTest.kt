/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.graphics.Bitmap
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LivelyPictureTest {
    @get:Rule val compose = createComposeRule()

    private var shown by mutableStateOf(CampaignRoute.stops.first())
    private var isPlaying by mutableStateOf(true)

    @Test
    fun everySceneMovesWhilePlaying() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            KritzelGuessTheme {
                SceneWithPlaces(
                    stop = shown,
                    contents = emptyList(),
                    modifier = Modifier.size(width = 200.dp, height = 380.dp).testTag("scene"),
                    play = if (isPlaying) ScenePlay(insets = WindowInsets(), robotWords = "", onPlace = {}) else null,
                )
            }
        }
        CampaignRoute.stops.forEach { stop ->
            shown = stop
            isPlaying = true
            assertFalse("Nothing moves: ${stop.id}", picture().sameAs(picture()))
            isPlaying = false
            assertTrue("The small picture on Home moves: ${stop.id}", picture().sameAs(picture()))
        }
    }

    @Test
    fun everyPartKeepsItsPlace() {
        pictures().forEach { (name, size, parts) ->
            val sheets = parts.sheets()
            val place = sheets.flatMapIndexed { level, sheet -> sheet.map { it to level } }.toMap()
            assertEquals("$name: every part once", parts.size, sheets.sumOf { it.size })
            sheets.forEachIndexed { level, sheet ->
                assertTrue("$name: sheet $level", sheet.all { it.isLively == (level % 2 == 1) })
                assertEquals("$name: order on sheet $level", sheet.sortedBy(parts::indexOf), sheet)
            }
            parts.forEachIndexed { index, part ->
                val hidden = parts.take(index).filter { it.touches(part) }
                assertTrue("$name: part $index", hidden.all { place.getValue(it) <= place.getValue(part) })
            }
            // Each sheet that stands still needs memory of its own.
            val still = sheets.indices.step(2).map { sheets[it].area(size) }.filterNot { it.isEmpty }
            val pixels = still.sumOf { it.width * it.height }
            assertTrue("$name needs $pixels pixels", pixels <= MOST_SCREENS * size.width * size.height)
        }
    }

    @Test
    fun lockedPlacesStandStill() {
        val layout = Density(DENSITY).mapLayout(PHONE_SIZE, Rect(offset = Offset.Zero, size = PHONE_SIZE))
        val castle = layout.area(layout.land.stops.getValue(CASTLE).area)
        fun moving(open: Set<String>) =
            layout.parts(LandState(openStops = open, furthestStop = FARM)).filter { part ->
                part.isLively && part.areas.any { castle.contains(it.center) }
            }
        assertTrue(moving(open = CampaignRoute.stops.map { it.id }.toSet()).size > moving(open = setOf(FARM)).size)
    }

    @Test
    fun nothingLeavesItsRoom() {
        val paintings =
            CampaignRoute.stops.flatMap { stop ->
                SIZES.flatMap { sceneDesign(stop.id).arrangementFor(it).items.map(SceneItem::painting) }
            } + listOf(TallMap, WideMap).flatMap { it.layers.filterIsInstance<LandItem>().map(LandItem::painting) }
        val lively = paintings.flatMap { it.lively }.toSet().toList()
        assertTrue(lively.size > FEWEST_KINDS)
        lively.forEachIndexed { index, part ->
            val unit = CANVAS / maxOf(a = part.room.width, b = part.room.height)
            val edge = -part.room.topLeft * unit + Offset(x = MARGIN, y = MARGIN)
            repeat(MOMENTS) { moment ->
                val bitmap = drawn(part = part, edge = edge, unit = unit, moment = moment)
                val room = Rect(offset = Offset(x = MARGIN, y = MARGIN), size = part.room.size * unit).inflate(1.5f)
                assertTrue("Part $index at $moment", bitmap.isEmptyOutside(room))
            }
        }
    }

    private fun picture(): Bitmap {
        compose.mainClock.advanceTimeBy(LATER_MS)
        return compose.onNodeWithTag("scene").captureToImage().asAndroidBitmap()
    }

    private fun drawn(part: LivelyPart, edge: Offset, unit: Float, moment: Int): Bitmap {
        val bitmap = ImageBitmap(width = FULL, height = FULL)
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(bitmap),
            size = Size(width = FULL.toFloat(), height = FULL.toFloat()),
        ) {
            inPainting(PlacedPainting(painting = NOTHING, ground = edge, size = unit * PAINTING_UNITS)) {
                part.draw(this, moment * MOMENT_SECONDS)
            }
        }
        return bitmap.asAndroidBitmap()
    }

    private fun Bitmap.isEmptyOutside(room: Rect): Boolean {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        return pixels.indices.all {
            pixels[it] == 0 || room.contains(Offset(x = it % width + .5f, y = it / width + .5f))
        }
    }

    private fun pictures(): List<Triple<String, Size, List<PicturePart>>> {
        val scenes =
            CampaignRoute.stops.flatMap { stop ->
                SIZES.map { size ->
                    Triple(
                        "${stop.id} $size",
                        size,
                        SceneLayout(sceneDesign(stop.id).arrangementFor(size), size).parts(),
                    )
                }
            }
        val stops = CampaignRoute.stops.map { it.id }
        val maps = SIZES.flatMap { size ->
            val layout = Density(DENSITY).mapLayout(size, Rect(offset = Offset.Zero, size = size))
            stops.indices.map { last ->
                val open = LandState(openStops = stops.take(last + 1).toSet(), furthestStop = stops[last])
                Triple("map $size to ${stops[last]}", layout.size, layout.parts(open))
            }
        }
        return scenes + maps
    }

    private companion object {
        const val DENSITY = 3f
        val PHONE_SIZE = Size(width = 1080f, height = 2340f)
        val SIZES = listOf(PHONE_SIZE, Size(width = 2340f, height = 1080f), Size(width = 2560f, height = 1600f))
        val NOTHING = CampaignPainting(emptyList())
        const val LATER_MS = 900L
        const val MOST_SCREENS = 2.2f
        const val FEWEST_KINDS = 15
        const val FULL = 200
        const val MARGIN = 20f
        const val CANVAS = 160f
        const val MOMENTS = 14
        const val MOMENT_SECONDS = 1.7f
    }
}
