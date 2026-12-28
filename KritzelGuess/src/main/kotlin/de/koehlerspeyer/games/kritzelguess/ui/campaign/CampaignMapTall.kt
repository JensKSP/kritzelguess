/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun

/**
 * The map for a phone or a tablet that stands upright. The road comes from below to the farm and winds past every stop
 * up to the castle.
 */
internal val TallMap by lazy {
    JourneyLand(
        window = Rect(left = 0f, top = 56f, right = 360f, bottom = 808f),
        left = -160f,
        right = 520f,
        horizon = 384f,
        layers =
            sky() +
                castleHill() +
                lake() +
                forest() +
                castle() +
                meadow() +
                road +
                village() +
                clothes() +
                farm() +
                clouds +
                front(),
        stops = stops,
        drawings = drawings,
        robotSize = 46f,
        letters = 13.5f,
    )
}

private fun sky() =
    stand(Cloud, "44,168,42 318,138,54 292,194,32 -70,144,60 430,174,50") +
        ground(
            FarMountains to
                "M-160,324 V204 L-110,239 L-50,194 L0,239 L34,206 L70,234 L120,194 L170,239 " +
                    "L225,192 L262,224 L312,184 L360,224 L410,194 L460,234 L520,199 V324 Z",
        ) +
        mountains(
            "22,200,80 262,184,88 338,204,74 90,216,64 -70,184,90 430,189,86 500,206,74 -140,204,74",
            foot = 324f,
        ) +
        stand(Balloon, "312,238,26") +
        ground(
            FarGrass to "M-160,300 H0 Q60,280 130,292 T360,284 H520 V964 H-160 Z",
            FarGrassEdge to "M-160,300 H0 Q60,280 130,292 T360,284 H520 V291 H360 Q240,302 130,299 T0,307 H-160 Z",
        ) +
        stand(
            HazyFir,
            "14,298,16 26,297,20 330,288,18 343,287,22 354,288,17 -40,302,24 -56,302,18 420,288,22 436,288,17",
        )

private fun castleHill() =
    listOf(
        ground(
            CastleHill to
                "M42,364 Q92,342 112,296 Q124,266 142,258 L156,253 H206 L218,260 " +
                    "Q240,282 250,310 Q264,340 316,360 V406 H42 Z",
            CastleHillShade to
                "M206,253 L218,260 Q240,282 250,310 Q264,340 316,360 V406 H250 Q246,350 226,314 Q208,286 206,253 Z",
        ),
    ) +
        stand(Crag, "134,300,42 233,306,-38") +
        stand(MeadowFir, "110,330,26 98,334,21 262,332,24 274,336,18") +
        ground(
            MiddleGrass to "M-160,352 H0 Q70,322 150,338 T360,322 H520 V964 H-160 Z",
            MiddleGrassEdge to "M-160,352 H0 Q70,322 150,338 T360,322 H520 V329 H360 Q250,346 150,345 T0,359 H-160 Z",
        )

private fun lake() =
    placeOf(
        LAKE,
        listOf(
            ground(
                Sand to "M-160,366 Q-60,342 78,352 T158,376 Q172,392 146,404 Q104,420 48,416 T-160,424 Z",
                Water to "M-160,372 Q-60,349 78,358 T150,379 Q162,391 140,399 Q102,412 48,409 T-160,417 Z",
                LightWater to "M34,366 Q72,360 112,368 Q128,374 106,378 Q66,382 36,376 Q22,371 34,366 Z",
            ),
            ripples(
                "M20,392 q4,-3 8,0 t8,0 M98,396 q4,-3 8,0 t8,0 M60,402 q4,-3 8,0 t8,0 M122,386 q4,-3 8,0 t8,0 " +
                    "M-60,388 q4,-3 8,0 t8,0 M-110,400 q4,-3 8,0 t8,0",
                width = 1.4f,
            ),
        ),
        stand(BoatHouse, "128,364,34"),
        stand(Reeds, "12,414,22 -84,420,26"),
        stand(Bush, "152,372,18"),
    )

// From the back to the front, so the trees stand in rows behind the hide.
private fun forest() =
    placeOf(
        FOREST,
        stand(
            MeadowFir,
            "214,374,38 236,368,42 258,366,44 282,364,42 304,362,46 328,360,44 350,358,46 374,358,44 398,356,48 " +
                "422,358,44 446,356,48 470,358,46 494,356,48",
        ),
        stand(
            Fir,
            "206,392,40 226,390,44 248,386,46 270,388,42 312,386,46 334,382,50 354,384,48 380,384,46 404,382,50 " +
                "430,384,48 456,382,50 482,384,48",
        ),
        stand(Fir, "216,410,42 238,410,40 338,406,48 358,410,50 386,408,48 414,412,50 444,410,48", shadow = .3f),
        stand(RaisedHide, "286,410,38"),
    )

private fun castle() = placeOf(CASTLE, stand(GreatCastle, "181,256,100")) + stand(Bush, "143,259,15 216,259,17")

private fun meadow() =
    listOf(
        ground(
            GreenGrass to "M-160,456 H0 Q90,426 190,444 T360,432 H520 V964 H-160 Z",
            GreenGrassEdge to "M-160,456 H0 Q90,426 190,444 T360,432 H520 V439 H360 Q270,460 190,451 T0,463 H-160 Z",
        ),
    ) +
        placeOf(LAKE, listOf(river("40,404,12 24,436,14 30,466,16 8,500,18 -40,530,22 -110,560,28 -190,580,34"))) +
        ground(
            NearGrass to "M-160,606 H0 Q80,572 180,590 T360,574 H520 V964 H-160 Z",
            NearGrassEdge to "M-160,606 H0 Q80,572 180,590 T360,574 H520 V581 H360 Q270,604 180,597 T0,613 H-160 Z",
            WheatField to "M-160,628 H0 Q50,606 96,612 L122,640 Q60,634 0,652 L-160,668 Z",
        ) +
        LandItem(
            CampaignPainting(
                listOf(
                    line(
                        "M-120,630 L-142,662 M-74,630 L-92,658 M-28,630 L-42,654 M16,618 L4,650 M42,611 L34,642 " +
                            "M68,609 L68,637",
                        width = 1.6f,
                        color = WheatRows,
                    ),
                ),
            ),
        ) +
        // Under the houses, so each path ends at a door.
        listOf(
            trail("196,738,14 110,728,11 66,712,9 54,692,8"),
            trail("206,728,13 162,714,11 150,692,10"),
            trail("236,714,10 228,704,8 226,692,7"),
        ) +
        placeOf(VILLAGE, listOf(trail("112,552,11 98,545,9 94,528,7"))) +
        placeOf(CLOTHES, listOf(trail("254,560,11 262,548,9 261,532,7"))) +
        placeOf(FOREST, listOf(trail("278,464,9 284,440,7 284,412,6")))

private val road =
    LandRoad(
        points =
            "110,980,60 150,850,44 168,780,40 192,740,35 246,718,32 316,700,29 342,664,26 306,634,24 230,616,23 " +
                "140,600,22 62,584,21 48,564,20 100,552,19 190,556,19 286,560,18 338,536,17 334,498,16 292,468,15 " +
                "244,446,14 190,434,13 130,436,12.4 100,428,12 118,414,11.4 164,406,10.8 194,386,10 196,362,9.4 " +
                "170,338,8.4 156,318,7.4 176,300,6.8 202,286,6.2 198,270,5.6 181,257,5",
        reach = mapOf(FARM to 6, VILLAGE to 13, CLOTHES to 15, FOREST to 18, LAKE to 22, CASTLE to 32),
    )

private fun village() =
    placeOf(
        VILLAGE,
        stand(LeafyTree, "14,546,36", shadow = .4f),
        stand(warmHouse(wall = Plaster, roof = Holzbraun), "44,528,48", shadow = .45f),
        stand(villageHouse(wall = YellowWall, roof = RoofRed), "162,526,44", shadow = .45f),
        stand(RoseCottage, "58,550,44", shadow = .5f),
        stand(BlueCottage, "150,547,44", shadow = .5f),
        stand(Fountain, "106,551,24"),
        stand(Bush, "22,530,20 80,552,14"),
        stand(BlossomBush, "126,536,18 182,530,20"),
    ) + stand(LeafyTree, "-40,560,46 -96,590,52", shadow = .4f) + stand(Bush, "-66,566,30")

private fun clothes() =
    placeOf(
        CLOTHES,
        stand(TailorShop, "248,536,62", shadow = .5f),
        stand(Bush, "214,538,20"),
        stand(BlossomBush, "282,540,20"),
    ) + stand(MeadowFir, "404,540,50 430,548,58 466,540,52 492,552,60")

private fun farm() =
    stand(LeafyTree, "8,702,44 -34,700,52 -110,712,58", shadow = .3f) +
        stand(Farmhouse, "54,690,86", shadow = .55f) +
        stand(Barn, "150,692,96", shadow = .5f) +
        stand(ChickenCoop, "226,694,44", shadow = .5f) +
        stand(PigSty, "286,692,46", shadow = .4f) +
        stand(Fence, "102,700,22 -70,704,30 -52,704,30") +
        stand(Bush, "26,694,20 84,694,18 108,692,20 196,692,18 -84,706,30") +
        stand(LeafyTree, "410,680,56 480,692,60", shadow = .3f) +
        stand(HayBale, "440,712,34 410,740,30", shadow = .35f)

private val clouds =
    veils(
        VILLAGE to "104,556,184",
        CLOTHES to "262,543,120",
        FOREST to "280,414,166",
        LAKE to "76,412,160",
        CASTLE to "182,294,136",
    )

private fun front() =
    listOf(ground(FrontGrass to "M-160,796 H0 Q70,764 180,784 T360,766 H520 V964 H-160 Z")) +
        stand(GrassTuft, "20,790,70 196,768,70 300,772,70 340,786,70 150,790,70 -60,760,70 420,770,70 470,750,70") +
        stand(Flowers, "246,768,70 12,752,70 112,752,70 -90,770,70 392,762,70")

private val stops =
    mapOf(
        FARM to
            LandStop(
                sign = Offset(x = 68f, y = 796f),
                robot = Offset(x = 257f, y = 732f),
                area = Rect(left = 4f, top = 600f, right = 316f, bottom = 700f),
            ),
        VILLAGE to
            LandStop(
                sign = Offset(x = 56f, y = 618f),
                robot = Offset(x = 150f, y = 610f),
                area = Rect(left = 10f, top = 440f, right = 190f, bottom = 556f),
            ),
        CLOTHES to
            LandStop(
                sign = Offset(x = 312f, y = 592f),
                robot = Offset(x = 230f, y = 566f),
                area = Rect(left = 214f, top = 464f, right = 326f, bottom = 544f),
            ),
        FOREST to
            LandStop(
                sign = Offset(x = 316f, y = 440f),
                robot = Offset(x = 290f, y = 482f),
                area = Rect(left = 200f, top = 320f, right = 360f, bottom = 412f),
            ),
        LAKE to
            LandStop(
                sign = Offset(x = 46f, y = 457f),
                robot = Offset(x = 124f, y = 442f),
                area = Rect(left = 0f, top = 340f, right = 160f, bottom = 412f),
            ),
        CASTLE to
            LandStop(
                sign = Offset(x = 262f, y = 323f),
                robot = Offset(x = 176f, y = 308f),
                area = Rect(left = 116f, top = 116f, right = 246f, bottom = 290f),
            ),
    )

// Where the drawings of each stop live on the land.
private val drawings =
    mapOf(
        "farm_barn_roof" to LandSpot(x = 150f, ground = 635f, height = 28f),
        "farm_sty" to LandSpot(x = 286f, ground = 691f, height = 23f),
        "farm_coop" to LandSpot(x = 226f, ground = 687f, height = 21f),
        "farm_track" to LandSpot(x = 204f, ground = 731f, height = 32f),
        "farm_pasture" to LandSpot(x = 46f, ground = 736f, height = 34f),
        "farm_vegetable_bed" to LandSpot(x = 322f, ground = 729f, height = 34f),
        "village_red_stall" to LandSpot(x = 209f, ground = 590f, height = 19f),
        "village_blue_stall" to LandSpot(x = 184f, ground = 589f, height = 19f),
        "village_square" to LandSpot(x = 112f, ground = 534f, height = 36f),
        "village_bench" to LandSpot(x = 120f, ground = 618f, height = 18f),
        "village_hill" to LandSpot(x = 104f, ground = 490f, height = 38f),
        "village_nest" to LandSpot(x = 163f, ground = 460f, height = 26f),
        "clothes_shelf" to LandSpot(x = 248f, ground = 467f, height = 20f),
        "clothes_line" to LandSpot(x = 322f, ground = 520f, height = 22f),
        "clothes_stand" to LandSpot(x = 294f, ground = 520f, height = 28f),
        "clothes_wardrobe" to LandSpot(x = 199f, ground = 522f, height = 28f),
        "clothes_rug" to LandSpot(x = 212f, ground = 478f, height = 20f),
        "clothes_table" to LandSpot(x = 236f, ground = 592f, height = 20f),
        "forest_moss" to LandSpot(x = 224f, ground = 425f, height = 19f),
        "forest_log" to LandSpot(x = 345f, ground = 459f, height = 21f),
        "forest_den" to LandSpot(x = 249f, ground = 429f, height = 22f),
        "forest_thicket" to LandSpot(x = 212f, ground = 348f, height = 28f),
        "forest_clearing" to LandSpot(x = 196f, ground = 418f, height = 19f),
        "forest_trees" to LandSpot(x = 246f, ground = 397f, height = 24f),
        "lake_ice_stand" to LandSpot(x = 102f, ground = 353f, height = 20f),
        "lake_sky" to LandSpot(x = 16f, ground = 318f, height = 34f),
        "lake_reeds" to LandSpot(x = 77f, ground = 397f, height = 20f),
        "lake_beach" to LandSpot(x = 151f, ground = 398f, height = 17f),
        "lake_water" to LandSpot(x = 30f, ground = 397f, height = 32f),
        "lake_rock" to LandSpot(x = 113f, ground = 405f, height = 17f),
        "castle_cushion" to LandSpot(x = 181f, ground = 229f, height = 20f),
        "castle_gate" to LandSpot(x = 226f, ground = 247f, height = 18f),
        "castle_keep" to LandSpot(x = 181f, ground = 146f, height = 26f),
        "castle_guard" to LandSpot(x = 138f, ground = 254f, height = 24f),
        "castle_hill" to LandSpot(x = 66f, ground = 328f, height = 32f),
        "castle_yard" to LandSpot(x = 166f, ground = 344f, height = 26f),
    )
