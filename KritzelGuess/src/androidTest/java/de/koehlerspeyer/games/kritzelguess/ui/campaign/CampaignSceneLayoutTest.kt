/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The farm's layout at sizes from a small phone to a tablet, one unit per dp. It needs the device's real paths. */
class CampaignSceneLayoutTest {
    private val places = CampaignRoute.farm.places.map { it.id }

    @Test
    fun everyDrawingHasItsOwnRoom() {
        LAYOUTS.forEach { layout ->
            val rooms = places.associateWith { checkNotNull(layout.room(it)) { "$it at ${layout.size}" } }
            rooms.forEach { (id, room) ->
                val isInside =
                    room.left >= 0 &&
                        room.top >= 0 &&
                        room.right <= layout.size.width &&
                        room.bottom <= layout.size.height
                assertTrue("$id at ${layout.size}: $room", isInside)
                rooms
                    .filterKeys { it != id }
                    .forEach { (other, otherRoom) ->
                        assertTrue("$id covers $other at ${layout.size}", !room.overlaps(otherRoom))
                    }
            }
        }
    }

    @Test
    fun sceneryStaysClearOfDrawings() {
        // Grain and water lie flat on the ground, so animals stand on them.
        val ground = setOf(FeedPatch, Puddle)
        LAYOUTS.forEach { layout ->
            layout.arrangement.items
                .filter { it.painting !in ground }
                .forEach { item ->
                    val painted = painted(item, layout)
                    places.forEach { id ->
                        val room = checkNotNull(layout.room(id)).deflate(1f)
                        assertTrue("${item.x}, ${item.ground} reaches $id at ${layout.size}", !painted.overlaps(room))
                    }
                }
        }
    }

    @Test
    fun touchAreasAreLargeEnough() {
        (LAYOUTS + SceneLayout(FarmScene.arrangementFor(TINY), TINY)).forEach { layout ->
            places.forEach { id ->
                val room = checkNotNull(layout.room(id))
                val area = layout.touchArea(room, minimum = 48f)
                assertTrue("$id at ${layout.size}: $area", area.width >= 48f && area.height >= 48f)
                assertTrue("$id at ${layout.size}", area.contains(room.center))
                assertTrue("$id at ${layout.size}: $area", area.left >= 0 && area.top >= 0)
                assertTrue(
                    "$id at ${layout.size}: $area",
                    area.right <= layout.size.width && area.bottom <= layout.size.height,
                )
            }
        }
    }

    @Test
    fun pictureRatioPicksArrangement() {
        val tall = FarmScene.arrangementFor(Size(width = 360f, height = 560f))
        val wide = FarmScene.arrangementFor(Size(width = 800f, height = 360f))
        assertEquals(tall, FarmScene.arrangementFor(Size(width = 600f, height = 600f)))
        assertEquals(wide, FarmScene.arrangementFor(Size(width = 1200f, height = 800f)))
        assertEquals(places.toSet(), tall.spots.keys)
        assertEquals(places.toSet(), wide.spots.keys)
    }

    private fun painted(item: SceneItem, layout: SceneLayout): Rect {
        val scale = item.size * layout.unit / PAINTING_UNITS
        val ground = layout.point(x = item.x, y = item.ground)
        val bounds = item.painting.bounds
        val left = if (item.isMirrored) -bounds.right else bounds.left
        return Rect(
            offset = Offset(x = ground.x + left * scale, y = ground.y + bounds.top * scale),
            size = bounds.size * scale,
        )
    }

    private companion object {
        val TINY = Size(width = 240f, height = 200f)
        val LAYOUTS =
            listOf(
                    360f to 560f,
                    360f to 400f,
                    412f to 700f,
                    340f to 800f,
                    600f to 600f,
                    700f to 560f,
                    500f to 300f,
                    800f to 360f,
                    800f to 600f,
                    1200f to 800f,
                )
                .map { (width, height) -> Size(width = width, height = height) }
                .map { SceneLayout(FarmScene.arrangementFor(it), it) }
    }
}
