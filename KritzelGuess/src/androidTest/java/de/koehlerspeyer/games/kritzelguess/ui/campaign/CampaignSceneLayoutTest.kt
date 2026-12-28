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
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The layout of every scene at sizes from a small phone to a tablet, one unit per dp. It needs the device's real paths.
 */
class CampaignSceneLayoutTest {
    @Test
    fun everyDrawingHasItsOwnRoom() {
        eachScene { stop, layout ->
            val rooms =
                stop.everyPlace
                    .map { it.id }
                    .associateWith { checkNotNull(layout.room(it)) { "$it at ${layout.size}" } }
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
    fun signsHaveTheirOwnRoom() {
        eachScene(smallestUnit = SMALLEST_SIGNS) { stop, layout ->
            val places = stop.places.map { it.id }
            val rooms = stop.everyPlace.map { it.id }.associateWith { checkNotNull(layout.room(it)).deflate(1f) }
            val signs = places.associateWith { signRoom(layout, it) }
            signs.forEach { (id, sign) ->
                val name = "$id at ${layout.size}"
                assertTrue("$name: the sign $sign leaves the picture", layout.free.inflate(1f).contains(sign))
                val other = signs.filterKeys { it != id }.filterValues { it.overlaps(sign) }.keys
                val covered = rooms.filterKeys { it != id }.filterValues { it.overlaps(sign) }.keys
                assertTrue("$name: the sign covers $covered or the signs of $other", (other + covered).isEmpty())
                // The robot stands beside the sign and in front of nobody's stars.
                val robot = robotRoom(layout, id)
                val hidden = signs.filterValues { it.overlaps(robot) }.keys
                assertTrue("$name: the robot hides the sign of $hidden", hidden.isEmpty())
                assertTrue("$name: the robot $robot leaves the picture", layout.free.contains(robot))
            }
        }
    }

    // Whoever touches the robot wants the robot, and whoever touches a drawing the drawing.
    @Test
    fun robotTakesNoTouch() = eachScene { stop, layout ->
        (stop.places.map { it.id } + null).forEach { id ->
            val robot = robotRoom(layout, id)
            val taken = stop.everyPlace.associate { it.id to checkNotNull(layout.room(it.id)).coveredBy(robot) }
            val lost = taken.filterValues { it > MOST_COVERED }
            assertTrue(
                "${stop.id} ${layout.size} at ${id ?: "rest"}: the robot stands in front of $lost",
                lost.isEmpty(),
            )
        }
    }

    private fun Rect.coveredBy(other: Rect): Float {
        if (!overlaps(other)) return 0f
        val shared = intersect(other)
        return shared.width * shared.height / (width * height)
    }

    @Test
    fun restingRobotHidesNothing() {
        eachScene(smallestUnit = SMALLEST_SIGNS) { stop, layout ->
            val robot = robotRoom(layout, id = null).deflate(1f)
            val drawings = stop.places.filter { checkNotNull(layout.room(it.id)).overlaps(robot) }.map { it.id }
            val signs = stop.places.filter { signRoom(layout, it.id).overlaps(robot) }.map { it.id }
            assertTrue("${stop.id} at ${layout.size}: $drawings, signs of $signs", (drawings + signs).isEmpty())
        }
    }

    // Three stars, or a pencil that is as wide as it is high.
    private fun signRoom(layout: SceneLayout, id: String): Rect {
        val star = (layout.unit * 16).coerceIn(minimumValue = 14f, maximumValue = 24f)
        val size = Size(width = star * 3 + 8, height = star + 3)
        return Rect(
            offset = checkNotNull(layout.sign(id)) - Offset(x = size.width / 2, y = size.height / 2),
            size = size,
        )
    }

    private fun robotRoom(layout: SceneLayout, id: String?): Rect {
        val size = Size(width = 34f, height = 54f) * layout.unit
        return Rect(offset = layout.guide(id) - Offset(x = size.width / 2, y = size.height), size = size)
    }

    private fun Rect.contains(other: Rect) =
        left <= other.left && top <= other.top && right >= other.right && bottom >= other.bottom

    @Test
    fun cameraLeavesThePictureWhole() {
        // The land fills the screen, and all the rest moves into the free part.
        val screen = Size(width = 360f, height = 780f)
        val free = Rect(left = 0f, top = 40f, right = 360f, bottom = 760f)
        CampaignRoute.stops.forEach { stop ->
            val layout = SceneLayout(sceneDesign(stop.id).arrangementFor(free.size), size = screen, free = free)
            stop.places.forEach { assertTrue(it.id, free.contains(checkNotNull(layout.room(it.id)))) }
        }
    }

    @Test
    fun sceneryStaysClearOfDrawings() {
        // Drawings stand on the flat ground and on hills. Any other painting is the home of its own drawing only.
        val covered = mutableListOf<String>()
        eachScene { stop, layout ->
            layout.arrangement.items
                .filter { it.painting !in GROUND }
                .forEach { item ->
                    val painted = painted(item, layout)
                    layout.arrangement.spots
                        .filterValues { it.x != item.x || it.ground != item.ground }
                        .keys
                        .filter { painted.overlaps(checkNotNull(layout.room(it)).deflate(1f)) }
                        .forEach { covered += "${stop.id} ${item.x}, ${item.ground} reaches $it at ${layout.size}" }
                }
        }
        assertTrue(covered.joinToString("\n"), covered.isEmpty())
    }

    @Test
    fun drawingsStayInTheirHomes() {
        eachScene { stop, layout ->
            HOMES.filterKeys { id -> stop.places.any { it.id == id } }
                .forEach { (id, painting) ->
                    val home = painted(layout.arrangement.items.single { it.painting == painting }, layout)
                    val room = checkNotNull(layout.room(id))
                    val name = "$id at ${layout.size}"
                    assertTrue(name, room.left >= home.left && room.right <= home.right)
                    if (painting == Barn) {
                        assertEquals("$name on the ridge", home.top, room.bottom, layout.unit)
                    } else {
                        assertTrue("$name inside", room.top > home.top && room.bottom < home.bottom)
                    }
                }
        }
    }

    @Test
    fun pictureRatioPicksArrangement() {
        CampaignRoute.stops.forEach { stop ->
            val scene = sceneDesign(stop.id)
            val tall = scene.arrangementFor(Size(width = 360f, height = 560f))
            val wide = scene.arrangementFor(Size(width = 800f, height = 360f))
            assertNotEquals(tall, wide)
            assertEquals(tall, scene.arrangementFor(Size(width = 600f, height = 600f)))
            assertEquals(wide, scene.arrangementFor(Size(width = 1200f, height = 800f)))
            listOf(tall, wide).forEach { arrangement ->
                assertEquals(stop.places.map { it.id }.toSet(), arrangement.homes.keys)
                assertEquals(stop.hidden?.id, arrangement.secret?.placeId)
            }
        }
    }

    private fun eachScene(smallestUnit: Float = 0f, check: (CampaignStop, SceneLayout) -> Unit) =
        CampaignRoute.stops.forEach { stop ->
            SIZES.map { SceneLayout(sceneDesign(stop.id).arrangementFor(it), it) }
                .filter { it.unit >= smallestUnit }
                .forEach { check(stop, it) }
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
        val GROUND =
            setOf(
                VegetableBed,
                VillageSquare,
                VillageHill,
                ShopWall,
                ShopFloor,
                Bunting,
                ShoeMat,
                Moss,
                Lake,
                LakeShore,
                Ripples,
                GravelYard,
                Cushion,
                RainbowHill,
            )
        val HOMES =
            mapOf(
                "farm_sty" to PigSty,
                "farm_coop" to ChickenCoop,
                "farm_barn_roof" to Barn,
                "village_red_stall" to RedStall,
                "village_blue_stall" to BlueStall,
                "clothes_wardrobe" to Wardrobe,
                "forest_den" to FoxDen,
                "forest_trees" to WebTrees,
                "lake_ice_stand" to IceStand,
                "castle_guard" to SentryBox,
                "castle_gate" to KeyPost,
            )
        val SIZES =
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
    }
}

// The share of a drawing that the robot may stand in front of.
private const val MOST_COVERED = .1f
