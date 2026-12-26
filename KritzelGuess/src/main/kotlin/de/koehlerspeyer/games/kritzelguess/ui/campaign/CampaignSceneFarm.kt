/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size

/**
 * The farm: a farmhouse, apple trees, firs, sheep, hay, a fence, a path and a puddle below the mountains. It never
 * shows a painted version of what the player still has to draw. The path leads past all nine places.
 */
internal val FarmScene by lazy { SceneDesign(wide = WideFarm.arrangement(), tall = TallFarm.arrangement()) }

/** For a phone held upright: three rows of drawings below the house. */
private object TallFarm {
    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 560f),
            land = land(),
            items = items(),
            spots = spots(),
        )

    private fun land() =
        SceneLand(
            sun = SceneItem(painting = Sun, x = .87f, ground = .075f, size = 40f),
            peaks =
                listOf(
                    ScenePeak(x = .09f, top = .2f, width = .24f),
                    ScenePeak(x = .35f, top = .15f, width = .3f),
                    ScenePeak(x = .6f, top = .195f, width = .24f),
                    ScenePeak(x = .84f, top = .165f, width = .3f),
                ),
            hill = "M0,305Q240,262 500,300Q760,330 1000,290V1000H0Z",
            meadow = "M0,520Q250,470 560,512T1000,500V1000H0Z",
            path =
                "M397,340 C395,355 391,400 383,430 C375,460 356,488 347,520 C338,552 330,587 332,620 " +
                    "C334,653 347,687 357,720 C367,753 388,788 392,820 C396,852 390,878 380,910 " +
                    "C370,942 338,993 330,1010 L660,1010 C655,993 645,942 630,910 C615,878 594,852 568,820 " +
                    "C542,788 500,753 473,720 C446,687 420,653 408,620 C396,587 400,552 403,520 " +
                    "C406,488 422,460 427,430 C432,400 432,355 433,340 Z",
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .2f, ground = .085f, size = 62f),
            SceneItem(painting = Cloud, x = .6f, ground = .05f, size = 48f),
            SceneItem(painting = Fir, x = .045f, ground = .33f, size = 42f),
            SceneItem(painting = AppleTree, x = .165f, ground = .333f, size = 52f),
            SceneItem(painting = Fence, x = .7f, ground = .333f, size = 40f),
            SceneItem(painting = Fence, x = .838f, ground = .333f, size = 40f),
            SceneItem(painting = Fir, x = .6f, ground = .334f, size = 40f),
            SceneItem(painting = AppleTree, x = .755f, ground = .33f, size = 54f),
            SceneItem(painting = Fir, x = .955f, ground = .326f, size = 46f),
            SceneItem(painting = Farmhouse, x = .415f, ground = .345f, size = 94f),
            SceneItem(painting = Sheep, x = .26f, ground = .732f, size = 38f),
            SceneItem(painting = Sheep, x = .7f, ground = .734f, size = 34f, isMirrored = true),
            SceneItem(painting = HayBale, x = .865f, ground = .768f, size = 46f),
            SceneItem(painting = FeedPatch, x = .545f, ground = .646f, size = 62f),
            SceneItem(painting = Puddle, x = .828f, ground = .972f, size = 110f),
        ) +
            scatter(GrassTuft, "75,728 640,700 960,745 330,860 310,975 20,985 675,518 522,680 165,980 322,715") +
            scatter(Flowers, "335,387 40,700 680,767")

    private fun spots() =
        mapOf(
            "farm_front_left" to SceneSpot(x = .165f, ground = .95f, width = 100f, height = 118f),
            "farm_front_right" to SceneSpot(x = .828f, ground = .96f, width = 114f, height = 102f),
            "farm_front_center" to SceneSpot(x = .5f, ground = .92f, width = 106f, height = 106f),
            "farm_left_pasture" to SceneSpot(x = .172f, ground = .68f, width = 108f, height = 84f),
            "farm_feed_patch" to SceneSpot(x = .545f, ground = .64f, width = 78f, height = 76f),
            "farm_track" to SceneSpot(x = .83f, ground = .694f, width = 112f, height = 92f),
            "farm_back_left" to SceneSpot(x = .165f, ground = .512f, width = 100f, height = 90f),
            "farm_back_center" to SceneSpot(x = .585f, ground = .495f, width = 102f, height = 84f),
            "farm_back_right" to SceneSpot(x = .868f, ground = .512f, width = 78f, height = 98f),
        )
}

/** For a tablet or a phone on its side: the rows interlock, which leaves the drawings more height. */
private object WideFarm {
    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = land(),
            items = items(),
            spots = spots(),
        )

    private fun land() =
        SceneLand(
            sun = SceneItem(painting = Sun, x = .93f, ground = .11f, size = 48f),
            peaks =
                listOf(
                    ScenePeak(x = .09f, top = .15f, width = .13f),
                    ScenePeak(x = .27f, top = .07f, width = .17f),
                    ScenePeak(x = .45f, top = .14f, width = .13f),
                    ScenePeak(x = .63f, top = .09f, width = .16f),
                    ScenePeak(x = .86f, top = .12f, width = .17f),
                ),
            hill = "M0,400Q200,320 460,400T1000,370V1000H0Z",
            meadow = "M0,560Q250,480 560,545T1000,520V1000H0Z",
            path =
                "M287,475 C288,488 290,522 294,550 C298,578 301,610 310,640 C319,670 334,702 349,730 " +
                    "C364,758 388,782 403,810 C418,838 436,867 442,900 C448,933 439,992 438,1010 L662,1010 " +
                    "C655,992 640,933 618,900 C596,867 560,838 527,810 C494,782 450,758 421,730 " +
                    "C392,702 367,670 350,640 C333,610 325,578 318,550 C311,522 309,488 307,475 Z",
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .17f, ground = .13f, size = 80f),
            SceneItem(painting = Cloud, x = .55f, ground = .08f, size = 64f),
            SceneItem(painting = Cloud, x = .76f, ground = .2f, size = 50f),
            SceneItem(painting = Fir, x = .013f, ground = .475f, size = 64f),
            SceneItem(painting = Fir, x = .214f, ground = .465f, size = 44f),
            SceneItem(painting = Farmhouse, x = .297f, ground = .482f, size = 124f),
            SceneItem(painting = AppleTree, x = .415f, ground = .47f, size = 72f),
            SceneItem(painting = Fence, x = .675f, ground = .487f, size = 62f),
            SceneItem(painting = Fence, x = .94f, ground = .487f, size = 74f),
            SceneItem(painting = Fir, x = .655f, ground = .482f, size = 58f),
            SceneItem(painting = Fir, x = .7f, ground = .487f, size = 44f),
            SceneItem(painting = AppleTree, x = .9f, ground = .47f, size = 72f),
            SceneItem(painting = Fir, x = .977f, ground = .48f, size = 68f),
            SceneItem(painting = Sheep, x = .655f, ground = .66f, size = 50f),
            SceneItem(painting = Sheep, x = .735f, ground = .625f, size = 44f, isMirrored = true),
            SceneItem(painting = HayBale, x = .215f, ground = .655f, size = 60f),
            SceneItem(painting = FeedPatch, x = .415f, ground = .715f, size = 74f),
            SceneItem(painting = Puddle, x = .735f, ground = .988f, size = 130f),
        ) +
            scatter(
                GrassTuft,
                "190,580 250,690 580,640 620,560 800,690 960,820 860,860 980,950 150,850 50,830 90,950 " +
                    "170,970 360,900 640,740 825,930",
            ) +
            scatter(Flowers, "30,900 390,955 800,620 930,885 490,585")

    private fun spots() =
        mapOf(
            "farm_front_left" to SceneSpot(x = .262f, ground = .975f, width = 104f, height = 110f),
            "farm_front_right" to SceneSpot(x = .735f, ground = .975f, width = 124f, height = 102f),
            "farm_front_center" to SceneSpot(x = .545f, ground = .955f, width = 112f, height = 108f),
            "farm_left_pasture" to SceneSpot(x = .1f, ground = .765f, width = 120f, height = 94f),
            "farm_feed_patch" to SceneSpot(x = .415f, ground = .705f, width = 84f, height = 80f),
            "farm_track" to SceneSpot(x = .895f, ground = .78f, width = 126f, height = 98f),
            "farm_back_left" to SceneSpot(x = .118f, ground = .515f, width = 112f, height = 102f),
            "farm_back_center" to SceneSpot(x = .545f, ground = .505f, width = 112f, height = 94f),
            "farm_back_right" to SceneSpot(x = .8f, ground = .515f, width = 84f, height = 108f),
        )
}

// Small plants at points of the same 1000 by 1000 picture that describes the land.
private fun scatter(plant: CampaignPainting, points: String) =
    points.split(" ").map { point ->
        val (x, ground) = point.split(",").map { it.toFloat() / LAND_UNITS }
        SceneItem(painting = plant, x = x, ground = ground, size = PAINTING_UNITS)
    }
