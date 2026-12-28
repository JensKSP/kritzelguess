/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size

/** The village: a hill, a house with a nest, two stalls, the square and a bench. */
internal val VillageScene by lazy { SceneDesign(wide = WideVillage.arrangement(), tall = TallVillage.arrangement()) }

/** For a phone held upright: the hill and the nest behind, then the stalls, then the square and the bench. */
private object TallVillage {
    private val hill = SceneItem(painting = VillageHill, x = .217f, ground = .466f, size = 86f)
    private val nestHouse = SceneItem(painting = NestHouse, x = .794f, ground = .471f, size = 92f)
    private val redStall = SceneItem(painting = RedStall, x = .233f, ground = .686f, size = 106f)
    private val blueStall = SceneItem(painting = BlueStall, x = .778f, ground = .686f, size = 106f)
    private val square = SceneItem(painting = VillageSquare, x = .311f, ground = .926f, size = 92f)
    private val bench = SceneItem(painting = Bench, x = .744f, ground = .926f, size = 96f)
    private val onHill = hill.home(width = 96f, height = 98f, floor = VILLAGE_HILL_TOP)
    private val inNest = nestHouse.home(width = 84f, height = 86f, floor = NEST)
    private val atRedStall = redStall.home(width = 84f, height = 72f, floor = STALL_COUNTER)
    private val atBlueStall = blueStall.home(width = 80f, height = 74f, floor = STALL_COUNTER)
    private val onSquare = square.home(width = 112f, height = 128f, floor = SQUARE_MIDDLE)
    private val onBench = bench.home(width = 98f, height = 86f, floor = BENCH_SEAT)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 700f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInTheMiddle() + homesInFront(),
            rest = SceneSpot(x = .53f, ground = .811f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = TallPeaks,
            hill = "M-300,385H0Q240,342 500,382T1000,370H1300V1300H-300Z",
            meadow = "M-300,488H0Q250,452 550,484T1000,470H1300V1300H-300Z",
            road = "310,440,12 380,480,20 470,540,30 480,640,44 460,760,60 440,870,70 470,1100,110",
        )

    private fun secret() =
        SceneSecret(
            placeId = "village_window",
            room = nestHouse.hideout(x = 17f, y = -25f, size = Size(width = 48f, height = 48f)),
            clue = nestHouse.copy(painting = RedShutters),
            found = nestHouse.copy(painting = RedShutters),
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .128f, ground = .174f, size = 38f),
            SceneItem(painting = Cloud, x = .597f, ground = .131f, size = 34f),
            SceneItem(painting = GreenHouse, x = .528f, ground = .429f, size = 46f),
            SceneItem(painting = RedHouse, x = .417f, ground = .423f, size = 42f),
            SceneItem(painting = Fir, x = .958f, ground = .429f, size = 46f),
            SceneItem(painting = LeafyTree, x = .017f, ground = .437f, size = 40f),
            hill,
            nestHouse,
            SceneItem(painting = LeafyTree, x = .617f, ground = .493f, size = 44f),
            redStall,
            blueStall,
            square,
            bench,
            SceneItem(painting = BlossomBush, x = .061f, ground = .8f, size = 30f),
            SceneItem(painting = FlowerTub, x = .944f, ground = .8f, size = 30f),
        ) + scatter(GrassTuft, "40,540 600,560 960,700 30,820 520,985 960,975 330,985 610,745", size = 95f)

    private fun homesBehind() =
        mapOf(
            "village_hill" to
                SceneHome(
                    drawing = onHill,
                    sign = onHill.below(shift = 0f, drop = 24f),
                    guide = onHill.below(shift = 108f, drop = 40f),
                ),
            "village_nest" to
                SceneHome(
                    drawing = inNest,
                    sign = inNest.below(shift = 0f, drop = 24f),
                    guide = inNest.below(shift = -66f, drop = 128f),
                ),
        )

    private fun homesInTheMiddle() =
        mapOf(
            "village_red_stall" to
                SceneHome(
                    drawing = atRedStall,
                    sign = atRedStall.below(shift = 0f, drop = 40f),
                    guide = atRedStall.below(shift = -64f, drop = 42f),
                ),
            "village_blue_stall" to
                SceneHome(
                    drawing = atBlueStall,
                    sign = atBlueStall.below(shift = 0f, drop = 40f),
                    guide = atBlueStall.below(shift = 60f, drop = 42f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "village_square" to
                SceneHome(
                    drawing = onSquare,
                    sign = onSquare.below(shift = 0f, drop = 28f),
                    guide = onSquare.below(shift = -62f, drop = 44f),
                ),
            "village_bench" to
                SceneHome(
                    drawing = onBench,
                    sign = onBench.below(shift = 0f, drop = 44f),
                    guide = onBench.below(shift = 62f, drop = 60f),
                ),
        )
}

/** For a tablet or a phone on its side: the square lies in the middle and the stalls frame the village. */
private object WideVillage {
    private val hill = SceneItem(painting = VillageHill, x = .15f, ground = .565f, size = 104f)
    private val nestHouse = SceneItem(painting = NestHouse, x = .525f, ground = .58f, size = 94f)
    private val redStall = SceneItem(painting = RedStall, x = .84f, ground = .57f, size = 104f)
    private val blueStall = SceneItem(painting = BlueStall, x = .16f, ground = .905f, size = 104f)
    private val square = SceneItem(painting = VillageSquare, x = .51f, ground = .915f, size = 96f)
    private val bench = SceneItem(painting = Bench, x = .812f, ground = .915f, size = 108f)
    private val onHill = hill.home(width = 102f, height = 102f, floor = VILLAGE_HILL_TOP)
    private val inNest = nestHouse.home(width = 80f, height = 80f, floor = NEST)
    private val atRedStall = redStall.home(width = 84f, height = 72f, floor = STALL_COUNTER)
    private val atBlueStall = blueStall.home(width = 80f, height = 74f, floor = STALL_COUNTER)
    private val onSquare = square.home(width = 108f, height = 116f, floor = SQUARE_MIDDLE)
    private val onBench = bench.home(width = 100f, height = 82f, floor = BENCH_SEAT)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInFront(),
            rest = SceneSpot(x = .65f, ground = .655f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = WidePeaks,
            hill = "M-300,410H0Q200,365 460,410T1000,390H1300V1300H-300Z",
            meadow = "M-300,535H0Q250,495 560,530T1000,515H1300V1300H-300Z",
            road = "520,535,14 500,600,22 440,680,32 420,780,46 480,900,62 520,1100,90",
        )

    private fun secret() =
        SceneSecret(
            placeId = "village_window",
            room = nestHouse.hideout(x = 17f, y = -25f, size = Size(width = 48f, height = 48f)),
            clue = nestHouse.copy(painting = RedShutters),
            found = nestHouse.copy(painting = RedShutters),
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .375f, ground = .145f, size = 46f),
            SceneItem(painting = Cloud, x = .762f, ground = .15f, size = 44f),
            SceneItem(painting = GreenHouse, x = .412f, ground = .515f, size = 52f),
            SceneItem(painting = RedHouse, x = .635f, ground = .515f, size = 56f),
            SceneItem(painting = Fir, x = .025f, ground = .49f, size = 56f),
            SceneItem(painting = LeafyTree, x = .3f, ground = .515f, size = 56f),
            SceneItem(painting = Fir, x = .969f, ground = .5f, size = 58f),
            SceneItem(painting = LeafyTree, x = .75f, ground = .515f, size = 54f),
            hill,
            nestHouse,
            redStall,
            blueStall,
            square,
            bench,
            SceneItem(painting = FlowerTub, x = .975f, ground = .93f, size = 44f),
            SceneItem(painting = BlossomBush, x = .015f, ground = .94f, size = 40f),
        ) + scatter(GrassTuft, "225,640 330,700 612,690 700,680 20,790 270,960 960,790 575,985 985,985", size = 100f)

    private fun homesBehind() =
        mapOf(
            "village_hill" to
                SceneHome(
                    drawing = onHill,
                    sign = onHill.below(shift = 0f, drop = 24f),
                    guide = onHill.below(shift = -66f, drop = 34f),
                ),
            "village_nest" to
                SceneHome(
                    drawing = inNest,
                    sign = inNest.below(shift = 0f, drop = 24f),
                    guide = inNest.below(shift = -66f, drop = 130f),
                ),
            "village_red_stall" to
                SceneHome(
                    drawing = atRedStall,
                    sign = atRedStall.below(shift = 0f, drop = 40f),
                    guide = atRedStall.below(shift = -72f, drop = 36f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "village_blue_stall" to
                SceneHome(
                    drawing = atBlueStall,
                    sign = atBlueStall.below(shift = 0f, drop = 38f),
                    guide = atBlueStall.below(shift = -76f, drop = 34f),
                ),
            "village_square" to
                SceneHome(
                    drawing = onSquare,
                    sign = onSquare.below(shift = 0f, drop = 20f),
                    guide = onSquare.below(shift = -68f, drop = 28f),
                ),
            "village_bench" to
                SceneHome(
                    drawing = onBench,
                    sign = onBench.below(shift = 0f, drop = 40f),
                    guide = onBench.below(shift = 76f, drop = 48f),
                ),
        )
}
