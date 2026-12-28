/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size
import de.koehlerspeyer.games.kritzelguess.drawing.InkAnchor

/** The forest: two trees, a thicket, a den, a trunk, moss and a clearing. */
internal val ForestScene by lazy { SceneDesign(wide = WideForest.arrangement(), tall = TallForest.arrangement()) }

/**
 * For a phone held upright: the trees and the thicket behind, then the den and the trunk, then the moss and the
 * clearing.
 */
private object TallForest {
    private val trees = SceneItem(painting = WebTrees, x = .222f, ground = .48f, size = 96f)
    private val thicket = SceneItem(painting = Thicket, x = .789f, ground = .48f, size = 104f)
    private val den = SceneItem(painting = FoxDen, x = .256f, ground = .703f, size = 98f)
    private val log = SceneItem(painting = Log, x = .767f, ground = .697f, size = 96f)
    private val moss = SceneItem(painting = Moss, x = .233f, ground = .926f, size = 92f)
    private val flowers = SceneItem(painting = SunnyFlowers, x = .767f, ground = .934f, size = 92f)
    private val betweenTrees = trees.home(width = 82f, height = 82f, floor = BRANCHES_FOOT)
    private val inThicket = thicket.home(width = 100f, height = 104f, floor = THICKET_MIDDLE)
    private val inDen = den.home(width = 86f, height = 86f, floor = DEN_FLOOR)
    private val onLog = log.home(width = 104f, height = 76f, floor = LOG_TOP)
    private val onMoss = moss.home(width = 96f, height = 88f, floor = MOSS_MIDDLE)
    private val overFlowers =
        flowers.home(width = 96f, height = 84f, floor = ABOVE_FLOWERS).copy(anchor = InkAnchor.Center)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 700f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInTheMiddle() + homesInFront(),
            rest = SceneSpot(x = .5f, ground = .826f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = TallPeaks,
            hill = "M-300,385H0Q240,342 500,382T1000,370H1300V1300H-300Z",
            meadow = "M-300,488H0Q250,452 550,484T1000,470H1300V1300H-300Z",
            road = "560,440,12 520,480,18 500,560,28 520,660,40 500,780,56 480,900,74 500,1100,110",
        )

    private fun secret() =
        SceneSecret(
            placeId = "forest_knot",
            room = trees.hideout(x = 49f, y = -19f, size = Size(width = 38f, height = 34f)),
            clue = trees.copy(painting = HeartKnot),
            found = null,
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .167f, ground = .177f, size = 40f),
            SceneItem(painting = Fir, x = .494f, ground = .429f, size = 46f),
            SceneItem(painting = Fir, x = .992f, ground = .443f, size = 56f),
            SceneItem(painting = Fir, x = .544f, ground = .437f, size = 50f),
            trees,
            thicket,
            den,
            log,
            moss,
            flowers,
            SceneItem(painting = Fir, x = .978f, ground = .629f, size = 54f),
            SceneItem(painting = Bush, x = .517f, ground = .589f, size = 30f),
            SceneItem(painting = Crag, x = .039f, ground = .8f, size = 22f),
        ) + scatter(GrassTuft, "40,545 588,552 960,560 960,770 30,985 390,985 610,980", size = 95f)

    private fun homesBehind() =
        mapOf(
            "forest_trees" to
                SceneHome(
                    drawing = betweenTrees,
                    sign = betweenTrees.below(shift = 0f, drop = 56f),
                    guide = betweenTrees.below(shift = -60f, drop = 56f),
                ),
            "forest_thicket" to
                SceneHome(
                    drawing = inThicket,
                    sign = inThicket.below(shift = 0f, drop = 40f),
                    guide = inThicket.below(shift = 58f, drop = 62f),
                ),
        )

    private fun homesInTheMiddle() =
        mapOf(
            "forest_den" to
                SceneHome(
                    drawing = inDen,
                    sign = inDen.below(shift = 0f, drop = 26f),
                    guide = inDen.below(shift = -66f, drop = 34f),
                ),
            "forest_log" to
                SceneHome(
                    drawing = onLog,
                    sign = onLog.below(shift = 0f, drop = 44f),
                    guide = onLog.below(shift = 62f, drop = 62f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "forest_moss" to
                SceneHome(
                    drawing = onMoss,
                    sign = onMoss.below(shift = 0f, drop = 28f),
                    guide = onMoss.below(shift = -62f, drop = 46f),
                ),
            "forest_clearing" to
                SceneHome(
                    drawing = overFlowers,
                    sign = overFlowers.below(shift = 0f, drop = 56f),
                    guide = overFlowers.below(shift = 62f, drop = 72f),
                ),
        )
}

/** For a tablet or a phone on its side: the trees, the thicket and the den stand in a row behind the rest. */
private object WideForest {
    private val trees = SceneItem(painting = WebTrees, x = .152f, ground = .57f, size = 90f)
    private val thicket = SceneItem(painting = Thicket, x = .49f, ground = .595f, size = 116f)
    private val den = SceneItem(painting = FoxDen, x = .835f, ground = .56f, size = 100f)
    private val log = SceneItem(painting = Log, x = .16f, ground = .925f, size = 108f)
    private val moss = SceneItem(painting = Moss, x = .502f, ground = .915f, size = 104f)
    private val flowers = SceneItem(painting = SunnyFlowers, x = .825f, ground = .925f, size = 108f)
    private val betweenTrees = trees.home(width = 78f, height = 80f, floor = BRANCHES_FOOT)
    private val inThicket = thicket.home(width = 108f, height = 108f, floor = THICKET_MIDDLE)
    private val inDen = den.home(width = 92f, height = 88f, floor = DEN_FLOOR)
    private val onLog = log.home(width = 108f, height = 76f, floor = LOG_TOP)
    private val onMoss = moss.home(width = 104f, height = 88f, floor = MOSS_MIDDLE)
    private val overFlowers =
        flowers.home(width = 96f, height = 72f, floor = ABOVE_FLOWERS).copy(anchor = InkAnchor.Center)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInFront(),
            rest = SceneSpot(x = .338f, ground = .67f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = WidePeaks,
            hill = "M-300,410H0Q200,365 460,410T1000,390H1300V1300H-300Z",
            meadow = "M-300,535H0Q250,495 560,530T1000,515H1300V1300H-300Z",
            road = "470,520,14 520,590,20 560,680,28 520,780,44 530,900,62 550,1100,90",
        )

    private fun secret() =
        SceneSecret(
            placeId = "forest_knot",
            room = trees.hideout(x = 49f, y = -19f, size = Size(width = 38f, height = 34f)),
            clue = trees.copy(painting = HeartKnot),
            found = null,
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .775f, ground = .145f, size = 46f),
            SceneItem(painting = Fir, x = .022f, ground = .5f, size = 66f),
            SceneItem(painting = Fir, x = .312f, ground = .51f, size = 66f),
            SceneItem(painting = Fir, x = .362f, ground = .49f, size = 52f),
            SceneItem(painting = Fir, x = .615f, ground = .51f, size = 66f),
            SceneItem(painting = Fir, x = .662f, ground = .495f, size = 54f),
            SceneItem(painting = Fir, x = .978f, ground = .51f, size = 72f),
            trees,
            thicket,
            den,
            log,
            moss,
            flowers,
            SceneItem(painting = Bush, x = .978f, ground = .865f, size = 44f),
            SceneItem(painting = Crag, x = .025f, ground = .75f, size = 30f),
        ) + scatter(GrassTuft, "225,640 330,680 780,640 40,800 270,985 600,985 960,985 720,700", size = 100f)

    private fun homesBehind() =
        mapOf(
            "forest_trees" to
                SceneHome(
                    drawing = betweenTrees,
                    sign = betweenTrees.below(shift = 0f, drop = 50f),
                    guide = betweenTrees.below(shift = -68f, drop = 44f),
                ),
            "forest_thicket" to
                SceneHome(
                    drawing = inThicket,
                    sign = inThicket.below(shift = 0f, drop = 44f),
                    guide = inThicket.below(shift = 72f, drop = 56f),
                ),
            "forest_den" to
                SceneHome(
                    drawing = inDen,
                    sign = inDen.below(shift = 0f, drop = 26f),
                    guide = inDen.below(shift = -82f, drop = 26f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "forest_log" to
                SceneHome(
                    drawing = onLog,
                    sign = onLog.below(shift = 0f, drop = 36f),
                    guide = onLog.below(shift = -74f, drop = 48f),
                ),
            "forest_moss" to
                SceneHome(
                    drawing = onMoss,
                    sign = onMoss.below(shift = 0f, drop = 22f),
                    guide = onMoss.below(shift = -74f, drop = 28f),
                ),
            "forest_clearing" to
                SceneHome(
                    drawing = overFlowers,
                    sign = overFlowers.below(shift = 0f, drop = 42f),
                    guide = overFlowers.below(shift = 76f, drop = 50f),
                ),
        )
}
