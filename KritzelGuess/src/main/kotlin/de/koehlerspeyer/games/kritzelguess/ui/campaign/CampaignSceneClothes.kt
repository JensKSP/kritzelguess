/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size

/**
 * The tailor's shop from the inside: a shelf, a wardrobe, a stand, a line, a table and a rug, all of them still empty.
 */
internal val ClothesScene by lazy { SceneDesign(wide = WideClothes.arrangement(), tall = TallClothes.arrangement()) }

/** For a phone held upright: the shelf and the wardrobe on the wall, and the table and the rug in front. */
private object TallClothes {
    private val shelf = SceneItem(painting = HatShelf, x = .239f, ground = .374f, size = 96f)
    private val wardrobe = SceneItem(painting = Wardrobe, x = .756f, ground = .429f, size = 98f)
    private val rail = SceneItem(painting = DressRail, x = .239f, ground = .689f, size = 96f)
    private val clothesLine = SceneItem(painting = ClothesLine, x = .756f, ground = .669f, size = 98f)
    private val table = SceneItem(painting = SewingTable, x = .244f, ground = .923f, size = 96f)
    private val rug = SceneItem(painting = ShoeMat, x = .794f, ground = .929f, size = 100f)
    private val onShelf = shelf.home(width = 102f, height = 76f, floor = SHELF_TOP)
    private val inWardrobe = wardrobe.home(width = 104f, height = 102f, floor = WARDROBE_FLOOR)
    private val onRail = rail.home(width = 98f, height = 108f, floor = RAIL_FOOT)
    private val onLine = clothesLine.home(width = 96f, height = 82f, floor = LINE_FOOT)
    private val onTable = table.home(width = 98f, height = 68f, floor = TABLE_TOP)
    private val onRug = rug.home(width = 104f, height = 92f, floor = RUG_MIDDLE)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 700f),
            land = null,
            items = items(),
            homes = homesOnTheWall() + homesInTheMiddle() + homesInFront(),
            rest = SceneSpot(x = .572f, ground = .809f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun secret() =
        SceneSecret(
            placeId = "clothes_drawer",
            room = table.hideout(x = 4f, y = -26f, size = Size(width = 56f, height = 48f)),
            clue = table.copy(painting = LooseThread),
            found = table.copy(painting = DrawerOpen),
        )

    private fun items() =
        listOf(
            SceneItem(painting = ShopWall, x = .5f, ground = .671f, size = 100f),
            SceneItem(painting = ShopFloor, x = .5f, ground = .671f, size = 100f),
            SceneItem(painting = Bunting, x = .5f, ground = .169f, size = 94f),
            shelf,
            wardrobe,
            rail,
            clothesLine,
            table,
            SceneItem(painting = Spools, x = .083f, ground = .454f, size = 44f),
            rug,
        )

    private fun homesOnTheWall() =
        mapOf(
            "clothes_shelf" to
                SceneHome(
                    drawing = onShelf,
                    sign = onShelf.below(shift = 0f, drop = 26f),
                    guide = onShelf.below(shift = 72f, drop = 0f),
                ),
            "clothes_wardrobe" to
                SceneHome(
                    drawing = inWardrobe,
                    sign = inWardrobe.below(shift = 0f, drop = 30f),
                    guide = inWardrobe.below(shift = 70f, drop = 20f),
                ),
        )

    private fun homesInTheMiddle() =
        mapOf(
            "clothes_stand" to
                SceneHome(
                    drawing = onRail,
                    sign = onRail.below(shift = 0f, drop = 26f),
                    guide = onRail.below(shift = -60f, drop = 24f),
                ),
            "clothes_line" to
                SceneHome(
                    drawing = onLine,
                    sign = onLine.below(shift = 0f, drop = 30f),
                    guide = onLine.below(shift = 68f, drop = 38f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "clothes_table" to
                SceneHome(
                    drawing = onTable,
                    sign = onTable.below(shift = 0f, drop = 70f),
                    guide = onTable.below(shift = 66f, drop = 86f),
                ),
            "clothes_rug" to
                SceneHome(
                    drawing = onRug,
                    sign = onRug.below(shift = 0f, drop = 26f),
                    guide = onRug.below(shift = -72f, drop = 38f),
                ),
        )
}

/** For a tablet or a phone on its side: the wardrobe hangs in the middle, above the table. */
private object WideClothes {
    private val shelf = SceneItem(painting = HatShelf, x = .147f, ground = .43f, size = 104f)
    private val wardrobe = SceneItem(painting = Wardrobe, x = .5f, ground = .54f, size = 100f)
    private val clothesLine = SceneItem(painting = ClothesLine, x = .835f, ground = .535f, size = 112f)
    private val rail = SceneItem(painting = DressRail, x = .152f, ground = .89f, size = 108f)
    private val table = SceneItem(painting = SewingTable, x = .49f, ground = .925f, size = 108f)
    private val rug = SceneItem(painting = ShoeMat, x = .83f, ground = .915f, size = 112f)
    private val onShelf = shelf.home(width = 108f, height = 80f, floor = SHELF_TOP)
    private val inWardrobe = wardrobe.home(width = 108f, height = 102f, floor = WARDROBE_FLOOR)
    private val onRail = rail.home(width = 104f, height = 120f, floor = RAIL_FOOT)
    private val onLine = clothesLine.home(width = 104f, height = 92f, floor = LINE_FOOT)
    private val onTable = table.home(width = 104f, height = 74f, floor = TABLE_TOP)
    private val onRug = rug.home(width = 110f, height = 98f, floor = RUG_MIDDLE)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = null,
            items = items(),
            homes = homesOnTheWall() + homesOnTheFloor(),
            rest = SceneSpot(x = .65f, ground = .75f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun secret() =
        SceneSecret(
            placeId = "clothes_drawer",
            room = table.hideout(x = 4f, y = -26f, size = Size(width = 56f, height = 48f)),
            clue = table.copy(painting = LooseThread),
            found = table.copy(painting = DrawerOpen),
        )

    private fun items() =
        listOf(
            SceneItem(painting = ShopWall, x = .5f, ground = .635f, size = 100f),
            SceneItem(painting = ShopFloor, x = .5f, ground = .635f, size = 100f),
            SceneItem(painting = Bunting, x = .5f, ground = .05f, size = 104f),
            shelf,
            wardrobe,
            SceneItem(painting = ShopWindow, x = .681f, ground = .49f, size = 92f),
            clothesLine,
            rail,
            table,
            rug,
            SceneItem(painting = ClothBolts, x = .96f, ground = .75f, size = 70f),
            SceneItem(painting = Spools, x = .312f, ground = .49f, size = 70f),
        )

    private fun homesOnTheWall() =
        mapOf(
            "clothes_shelf" to
                SceneHome(
                    drawing = onShelf,
                    sign = onShelf.below(shift = 0f, drop = 26f),
                    guide = onShelf.below(shift = -72f, drop = 0f),
                ),
            "clothes_wardrobe" to
                SceneHome(
                    drawing = inWardrobe,
                    sign = inWardrobe.below(shift = 0f, drop = 24f),
                    guide = inWardrobe.below(shift = 72f, drop = 12f),
                ),
            "clothes_line" to
                SceneHome(
                    drawing = onLine,
                    sign = onLine.below(shift = 0f, drop = 26f),
                    guide = onLine.below(shift = 70f, drop = 46f),
                ),
        )

    private fun homesOnTheFloor() =
        mapOf(
            "clothes_stand" to
                SceneHome(
                    drawing = onRail,
                    sign = onRail.below(shift = 0f, drop = 24f),
                    guide = onRail.below(shift = -66f, drop = 22f),
                ),
            "clothes_table" to
                SceneHome(
                    drawing = onTable,
                    sign = onTable.below(shift = 0f, drop = 68f),
                    guide = onTable.below(shift = -84f, drop = 78f),
                ),
            "clothes_rug" to
                SceneHome(
                    drawing = onRug,
                    sign = onRug.below(shift = 0f, drop = 20f),
                    guide = onRug.below(shift = 74f, drop = 24f),
                ),
        )
}
