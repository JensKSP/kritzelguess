/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size

/**
 * The farm: a farmhouse, a barn, a sty, a coop, a vegetable bed and a pasture below the mountains. Every drawing has
 * its home here, whichever one the player chooses, and the scenery never shows a painted version of any of them.
 */
internal val FarmScene by lazy { SceneDesign(wide = WideFarm.arrangement(), tall = TallFarm.arrangement()) }

/** For a phone held upright: the barn behind the house, then the sty and the coop, and three drawings in front. */
private object TallFarm {
    private val barn = SceneItem(painting = Barn, x = .71f, ground = .477f, size = 150f)
    private val sty = SceneItem(painting = PigSty, x = .225f, ground = .685f, size = 142f)
    private val coop = SceneItem(painting = ChickenCoop, x = .79f, ground = .68f, size = 126f)
    private val bed = SceneItem(painting = VegetableBed, x = .18f, ground = .905f, size = 104f)
    private val onBed = bed.home(width = 98f, height = 106f)
    private val inSty = sty.home(width = 108f, height = 78f, floor = STY_FLOOR)
    private val onRoof = barn.home(width = 100f, height = 90f, floor = BARN_RIDGE)
    private val onPasture = SceneSpot(x = .84f, ground = .905f, width = 112f, height = 90f)
    private val inCoop = coop.home(width = 78f, height = 70f, floor = COOP_FLOOR)
    private val onTrack = SceneSpot(x = .515f, ground = .905f, width = 100f, height = 86f)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 700f),
            land = land(),
            items = items(),
            homes = homesInFront() + homesBehind(),
            rest = SceneSpot(x = .35f, ground = .52f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = TallPeaks,
            hill = "M-300,385H0Q240,342 500,382T1000,370H1300V1300H-300Z",
            meadow = "M-300,488H0Q250,452 550,484T1000,470H1300V1300H-300Z",
            road = "183,434,14 266,477,18 416,520,24 494,585,32 489,692,44 510,820,66 500,1100,104",
        )

    private fun secret() =
        SceneSecret(
            placeId = "farm_barn_door",
            room = barn.hideout(x = 0f, y = -16f, size = Size(width = 56f, height = 50f)),
            clue = barn.copy(painting = BarnDoorAjar),
            found = barn.copy(painting = BarnDoorOpen),
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .45f, ground = .13f, size = 48f),
            SceneItem(painting = Cloud, x = .13f, ground = .155f, size = 42f),
            SceneItem(painting = Fir, x = .04f, ground = .413f, size = 40f),
            SceneItem(painting = LeafyTree, x = .4f, ground = .423f, size = 54f),
            SceneItem(painting = Fir, x = .955f, ground = .423f, size = 44f),
            SceneItem(painting = Farmhouse, x = .19f, ground = .431f, size = 96f),
            barn,
            SceneItem(painting = HayBale, x = .955f, ground = .493f, size = 32f),
            sty,
            coop,
            SceneItem(painting = Flowers, x = .06f, ground = .975f, size = 95f),
            bed,
        ) +
            scatter(
                GrassTuft,
                "55,535 600,560 430,770 960,740 600,745 330,985 700,985 965,985 30,765 455,640",
                size = 95f,
            )

    private fun homesInFront() =
        mapOf(
            "farm_vegetable_bed" to
                SceneHome(
                    drawing = onBed,
                    sign = onBed.below(shift = 0f, drop = 30f),
                    guide = onBed.below(shift = 62f, drop = 46f),
                ),
            "farm_track" to
                SceneHome(
                    drawing = onTrack,
                    sign = onTrack.below(shift = 0f, drop = 24f),
                    guide = onTrack.below(shift = 56f, drop = 46f),
                ),
            "farm_pasture" to
                SceneHome(
                    drawing = onPasture,
                    sign = onPasture.below(shift = 0f, drop = 24f),
                    guide = onPasture.below(shift = -56f, drop = 46f),
                ),
        )

    private fun homesBehind() =
        mapOf(
            "farm_sty" to
                SceneHome(
                    drawing = inSty,
                    sign = inSty.below(shift = 0f, drop = 26f),
                    guide = inSty.below(shift = 66f, drop = 38f),
                ),
            "farm_coop" to
                SceneHome(
                    drawing = inCoop,
                    sign = inCoop.below(shift = 0f, drop = 38f),
                    guide = inCoop.below(shift = -58f, drop = 50f),
                ),
            "farm_barn_roof" to
                SceneHome(
                    drawing = onRoof,
                    sign = onRoof.below(shift = 0f, drop = 19f),
                    guide = onRoof.below(shift = -62f, drop = 108f),
                ),
        )
}

/** For a tablet or a phone on its side: the sty and the coop frame the farm. */
private object WideFarm {
    private val barn = SceneItem(painting = Barn, x = .6f, ground = .57f, size = 180f)
    private val sty = SceneItem(painting = PigSty, x = .115f, ground = .74f, size = 148f)
    private val coop = SceneItem(painting = ChickenCoop, x = .875f, ground = .735f, size = 135f)
    private val bed = SceneItem(painting = VegetableBed, x = .31f, ground = .86f, size = 108f)
    private val onBed = bed.home(width = 100f, height = 106f)
    private val inSty = sty.home(width = 110f, height = 82f, floor = STY_FLOOR)
    private val onRoof = barn.home(width = 104f, height = 88f, floor = BARN_RIDGE)
    private val onPasture = SceneSpot(x = .69f, ground = .86f, width = 120f, height = 96f)
    private val inCoop = coop.home(width = 83f, height = 74f, floor = COOP_FLOOR)
    private val onTrack = SceneSpot(x = .5f, ground = .86f, width = 116f, height = 94f)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = land(),
            items = items(),
            homes = homesInFront() + homesBehind(),
            rest = SceneSpot(x = .39f, ground = .6f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = WidePeaks,
            hill = "M-300,410H0Q200,365 460,410T1000,390H1300V1300H-300Z",
            meadow = "M-300,535H0Q250,495 560,530T1000,515H1300V1300H-300Z",
            road = "300,498,16 330,565,22 400,650,32 470,770,48 500,880,64 505,1100,92",
        )

    private fun secret() =
        SceneSecret(
            placeId = "farm_barn_door",
            room = barn.hideout(x = 0f, y = -16f, size = Size(width = 56f, height = 50f)),
            clue = barn.copy(painting = BarnDoorAjar),
            found = barn.copy(painting = BarnDoorOpen),
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .37f, ground = .11f, size = 56f),
            SceneItem(painting = Cloud, x = .75f, ground = .19f, size = 44f),
            SceneItem(painting = Fir, x = .025f, ground = .475f, size = 60f),
            SceneItem(painting = Fir, x = .185f, ground = .465f, size = 46f),
            SceneItem(painting = Farmhouse, x = .3f, ground = .5f, size = 120f),
            SceneItem(painting = LeafyTree, x = .435f, ground = .49f, size = 62f),
            SceneItem(painting = Fir, x = .77f, ground = .49f, size = 60f),
            SceneItem(painting = LeafyTree, x = .965f, ground = .485f, size = 66f),
            barn,
            SceneItem(painting = Fence, x = .755f, ground = .6f, size = 50f),
            sty,
            coop,
            SceneItem(painting = HayBale, x = .82f, ground = .94f, size = 50f),
            SceneItem(painting = Flowers, x = .2f, ground = .97f, size = 110f),
            SceneItem(painting = Flowers, x = .9f, ground = .97f, size = 110f),
            bed,
        ) +
            scatter(
                GrassTuft,
                "225,610 440,600 560,620 25,830 200,850 125,975 390,960 595,960 780,975 975,985 795,800 985,640",
                size = PAINTING_UNITS,
            )

    private fun homesInFront() =
        mapOf(
            "farm_vegetable_bed" to
                SceneHome(
                    drawing = onBed,
                    sign = onBed.below(shift = 0f, drop = 29f),
                    guide = onBed.below(shift = 72f, drop = 40f),
                ),
            "farm_track" to
                SceneHome(
                    drawing = onTrack,
                    sign = onTrack.below(shift = 0f, drop = 25f),
                    guide = onTrack.below(shift = 76f, drop = 40f),
                ),
            "farm_pasture" to
                SceneHome(
                    drawing = onPasture,
                    sign = onPasture.below(shift = 0f, drop = 25f),
                    guide = onPasture.below(shift = 80f, drop = 40f),
                ),
        )

    private fun homesBehind() =
        mapOf(
            "farm_sty" to
                SceneHome(
                    drawing = inSty,
                    sign = inSty.below(shift = 0f, drop = 26f),
                    guide = inSty.below(shift = 92f, drop = 30f),
                ),
            "farm_coop" to
                SceneHome(
                    drawing = inCoop,
                    sign = inCoop.below(shift = 0f, drop = 42f),
                    guide = inCoop.below(shift = -78f, drop = 48f),
                ),
            "farm_barn_roof" to
                SceneHome(
                    drawing = onRoof,
                    sign = onRoof.below(shift = 0f, drop = 24f),
                    guide = onRoof.below(shift = -112f, drop = 126f),
                ),
        )
}
