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
 * The map for a tablet or a phone on its side. The road comes from the left and passes the farm. It crosses the river,
 * turns at the forest and leads back over the lake to the castle.
 */
internal val WideMap by lazy {
    JourneyLand(
        window = Rect(left = 0f, top = 48f, right = 1280f, bottom = 800f),
        left = -240f,
        right = 1520f,
        horizon = 420f,
        layers =
            sky() +
                castleHill() +
                lake() +
                forest() +
                castle() +
                meadow() +
                road +
                bridges +
                farm() +
                village() +
                clothes() +
                clouds +
                front(),
        stops = stops,
        drawings = drawings,
        robotSize = 86f,
        letters = 19f,
    )
}

private fun sky() =
    stand(Cloud, "235,120,80 640,75,110 905,120,80 1130,75,120") +
        ground(
            FarMountains to
                "M-240,420 V240 L-170,290 L-90,215 L0,300 L70,235 L150,285 L230,205 L330,290 L420,215 L520,280 " +
                    "L610,190 L700,262 L790,180 L880,255 L980,170 L1080,250 L1180,190 L1280,260 L1370,200 L1450,250 " +
                    "L1520,190 V420 Z",
        ) +
        mountains(
            "560,195,150 735,150,190 935,185,160 1120,140,190 60,190,170 -120,170,170 1290,180,170 1430,150,180",
            foot = 420f,
        ) +
        stand(Balloon, "1010,262,46") +
        ground(
            FarGrass to "M-240,372 H0 Q160,330 330,368 T700,356 T1010,352 T1280,340 H1520 V960 H-240 Z",
            FarGrassEdge to
                "M-240,372 H0 Q160,330 330,368 T700,356 T1010,352 T1280,340 H1520 V352 H1280 Q1130,352 1010,364 " +
                    "T700,368 T330,380 T0,384 H-240 Z",
        ) +
        stand(HazyFir, "615,372,30 640,376,36 668,372,28 880,368,26 904,366,34 40,372,28 64,370,36 92,366,28")

private fun castleHill() =
    listOf(
        ground(
            CastleHill to
                "M118,520 Q190,470 232,392 Q262,318 300,300 L330,290 H432 L458,306 Q500,352 520,410 " +
                    "Q548,470 640,510 V560 H118 Z",
            CastleHillShade to
                "M432,290 L458,306 Q500,352 520,410 Q548,470 640,510 V560 H500 Q505,470 462,400 " +
                    "Q430,350 432,290 Z",
        ),
    ) +
        stand(Crag, "290,392,92 482,404,-84 222,474,56") +
        stand(Bush, "330,452,40") +
        stand(MeadowFir, "262,452,44 246,462,36 530,470,42") +
        ground(
            MiddleGrass to "M-240,470 H0 Q140,420 300,470 T640,476 T980,440 T1280,430 H1520 V960 H-240 Z",
            MiddleGrassEdge to
                "M-240,470 H0 Q140,420 300,470 T640,476 T980,440 T1280,430 H1520 V442 H1280 Q1130,436 980,452 " +
                    "T640,488 T300,482 T0,482 H-240 Z",
            WheatField to "M-240,520 H0 Q110,482 214,497 L258,552 Q120,542 0,574 L-240,600 Z",
        ) +
        LandItem(
            CampaignPainting(
                listOf(
                    line(
                        "M-150,528 L-190,590 M-90,516 L-124,582 M-30,508 L-54,574 M36,504 L12,568 M84,499 L72,556 " +
                            "M130,494 L130,549 M172,493 L190,546",
                        width = 2.4f,
                        color = WheatRows,
                    ),
                ),
            ),
        )

private fun lake() =
    placeOf(
        LAKE,
        listOf(
            river("822,470,20 858,512,24 842,556,28 846,610,34"),
            ground(
                Sand to
                    "M560,446 Q600,406 700,402 T860,424 Q900,446 868,472 Q820,500 720,500 T572,480 Q546,466 560,446 Z",
                Water to
                    "M572,448 Q610,414 702,410 T852,430 Q884,448 856,468 Q812,492 720,492 T584,476 Q560,464 572,448 Z",
                LightWater to "M640,424 Q700,414 780,422 Q820,428 800,436 Q720,446 650,438 Q620,432 640,424 Z",
                Water to "M812,462 L836,456 L862,486 L842,496 Z",
            ),
            ripples("M606,458 q6,-4 12,0 t12,0 M780,446 q6,-4 12,0 t12,0 M650,478 q6,-4 12,0 t12,0", width = 2f),
        ),
        stand(BoatHouse, "812,422,60"),
        stand(Reeds, "592,474,34"),
    )

// From the back to the front, so the trees stand in rows behind the hide.
private fun forest() =
    placeOf(
        FOREST,
        stand(
            MeadowFir,
            "956,440,64 992,432,70 1030,428,74 1070,430,70 1108,424,78 1148,428,72 1190,422,80 1230,424,74 " +
                "1268,420,80 1310,424,76 1350,418,82 1392,424,78 1436,420,84 1480,422,80",
        ),
        stand(
            Fir,
            "940,466,66 974,462,78 1012,456,84 1052,462,76 1092,456,86 1130,460,82 1172,454,92 1216,458,86 " +
                "1256,452,94 1300,456,90 1344,452,96 1390,458,90 1434,452,98 1480,456,92",
        ),
        stand(Fir, "948,500,74 984,494,70 1078,494,80 1118,498,72", shadow = .3f),
        stand(RaisedHide, "1036,496,62"),
    )

private fun castle() = placeOf(CASTLE, stand(GreatCastle, "381,296,172"))

private fun meadow() =
    listOf(
        ground(
            NearGrass to "M-240,585 H0 Q180,535 400,572 T820,570 T1280,548 H1520 V960 H-240 Z",
            NearGrassEdge to
                "M-240,585 H0 Q180,535 400,572 T820,570 T1280,548 H1520 V562 H1280 Q1080,556 820,584 T400,586 " +
                    "T0,598 H-240 Z",
        ),
        // Under the houses, so each path ends at a door.
        trail("150,690,20 138,668,15 128,640,13"),
        trail("268,686,22 280,664,19 284,640,17"),
        trail("410,690,16 400,674,12 396,654,10"),
    ) +
        placeOf(
            VILLAGE,
            listOf(
                trail("604,684,22 616,664,17 610,620,12"),
                trail("560,684,14 556,668,11 556,650,9"),
                trail("708,682,14 714,666,11 714,650,9"),
            ),
        ) +
        placeOf(LAKE, listOf(river("846,540,27 846,610,34 862,680,42 838,745,54 850,830,64 846,980,80"))) +
        placeOf(CLOTHES, listOf(trail("1026,676,20 1022,660,15 1026,640,13"))) +
        placeOf(FOREST, listOf(trail("1030,512,14 1040,502,10 1036,494,8")))

private val road =
    LandRoad(
        points =
            "-260,752,50 -120,740,48 90,692,44 235,680,42 420,692,41 590,678,40 740,678,39 862,682,38 1000,676,37 " +
                "1130,658,35 1206,608,31 1196,552,27 1124,522,24 1040,514,22 940,522,21 850,526,20 740,520,20 " +
                "620,512,19 540,478,17 486,442,15 430,424,13 372,408,12 338,382,11 356,354,10 404,340,9 416,318,8 " +
                "384,298,8",
        reach = mapOf(FARM to 5, VILLAGE to 7, CLOTHES to 10, FOREST to 14, LAKE to 17, CASTLE to 27),
    )

private val bridges = placeOf(LAKE, stand(Bridge, "862,682,80"), stand(Bridge, "850,526,46"))

private fun farm() =
    stand(LeafyTree, "30,632,74", shadow = .4f) +
        stand(Farmhouse, "128,634,150", shadow = .55f) +
        stand(Barn, "284,642,166", shadow = .52f) +
        stand(ChickenCoop, "396,652,74", shadow = .5f) +
        stand(PigSty, "56,678,82") +
        stand(Fence, "200,662,36 222,662,36") +
        stand(HayBale, "352,664,32", shadow = .35f) +
        stand(Bush, "200,640,26 108,638,22 212,646,40 360,650,34")

private fun village() =
    placeOf(
        VILLAGE,
        stand(LeafyTree, "470,626,58", shadow = .4f),
        stand(warmHouse(wall = Plaster, roof = Holzbraun), "520,614,84", shadow = .45f),
        stand(villageHouse(wall = YellowWall, roof = RoofRed), "744,612,82", shadow = .45f),
        stand(RoseCottage, "556,650,86", shadow = .5f),
        stand(BlueCottage, "714,650,82", shadow = .5f),
        stand(Fountain, "636,656,44"),
        stand(BlossomBush, "778,652,40 600,650,26"),
        stand(Bush, "480,622,34 664,626,36"),
    )

private fun clothes() =
    placeOf(
        CLOTHES,
        stand(LeafyTree, "936,626,62", shadow = .4f),
        stand(TailorShop, "1000,642,116", shadow = .5f),
        stand(BlossomBush, "1062,648,38"),
        stand(Bush, "942,650,36"),
        // The edge of the forest above the bend of the road.
        stand(Fir, "1276,556,96 1330,570,104 1396,572,100 1462,566,104"),
    )

private val clouds =
    veils(
        VILLAGE to "632,656,320",
        CLOTHES to "1046,650,280",
        FOREST to "1064,500,300",
        LAKE to "690,488,270",
        CASTLE to "384,302,250",
    )

private fun front() =
    listOf(ground(FrontGrass to "M-240,776 H0 Q150,742 330,774 T760,784 T1280,748 H1520 V960 H-240 Z")) +
        stand(
            GrassTuft,
            "30,775,120 452,745,120 560,735,120 960,738,120 700,745,120 190,790,120 760,770,120 145,735,120",
        ) +
        stand(Flowers, "480,770,130 760,740,130 900,770,130 20,745,130 1262,700,130") +
        stand(Bush, "4,806,84") +
        stand(BlossomBush, "1262,806,96")

private val stops =
    mapOf(
        FARM to
            LandStop(
                sign = Offset(x = 222f, y = 784f),
                flatSign = Offset(x = 238f, y = 790f),
                robot = Offset(x = 446f, y = 700f),
                area = Rect(left = 10f, top = 496f, right = 440f, bottom = 706f),
            ),
        VILLAGE to
            LandStop(
                sign = Offset(x = 618f, y = 772f),
                flatSign = Offset(x = 612f, y = 786f),
                robot = Offset(x = 575f, y = 694f),
                area = Rect(left = 470f, top = 470f, right = 800f, bottom = 660f),
            ),
        CLOTHES to
            LandStop(
                sign = Offset(x = 1218f, y = 714f),
                flatSign = Offset(x = 1300f, y = 648f),
                robot = Offset(x = 960f, y = 764f),
                area = Rect(left = 890f, top = 520f, right = 1200f, bottom = 660f),
            ),
        FOREST to
            LandStop(
                sign = Offset(x = 1172f, y = 532f),
                flatSign = Offset(x = 1290f, y = 440f),
                robot = Offset(x = 944f, y = 532f),
                area = Rect(left = 920f, top = 340f, right = 1280f, bottom = 500f),
            ),
        LAKE to
            LandStop(
                sign = Offset(x = 770f, y = 536f),
                flatSign = Offset(x = 846f, y = 376f),
                robot = Offset(x = 592f, y = 562f),
                area = Rect(left = 550f, top = 380f, right = 900f, bottom = 500f),
            ),
        CASTLE to
            LandStop(
                sign = Offset(x = 575f, y = 366f),
                flatSign = Offset(x = 602f, y = 366f),
                robot = Offset(x = 396f, y = 348f),
                area = Rect(left = 270f, top = 60f, right = 490f, bottom = 330f),
            ),
    )

// Where the drawings of each stop live on the land.
private val drawings =
    mapOf(
        "farm_barn_roof" to LandSpot(x = 286f, ground = 541f, height = 46f),
        "farm_sty" to LandSpot(x = 56f, ground = 676f, height = 40f),
        "farm_coop" to LandSpot(x = 396f, ground = 640f, height = 35f),
        "farm_pasture" to LandSpot(x = 62f, ground = 762f, height = 54f),
        "farm_vegetable_bed" to LandSpot(x = 400f, ground = 768f, height = 50f),
        "farm_track" to LandSpot(x = 380f, ground = 703f, height = 46f),
        "village_red_stall" to LandSpot(x = 474f, ground = 748f, height = 36f),
        "village_blue_stall" to LandSpot(x = 746f, ground = 752f, height = 38f),
        "village_square" to LandSpot(x = 648f, ground = 664f, height = 50f),
        "village_bench" to LandSpot(x = 797f, ground = 744f, height = 32f),
        "village_hill" to LandSpot(x = 652f, ground = 604f, height = 54f),
        "village_nest" to LandSpot(x = 520f, ground = 518f, height = 38f),
        "clothes_shelf" to LandSpot(x = 1000f, ground = 524f, height = 32f),
        "clothes_line" to LandSpot(x = 1084f, ground = 584f, height = 34f),
        "clothes_stand" to LandSpot(x = 1088f, ground = 640f, height = 50f),
        "clothes_wardrobe" to LandSpot(x = 1138f, ground = 617f, height = 36f),
        "clothes_rug" to LandSpot(x = 898f, ground = 652f, height = 36f),
        "clothes_table" to LandSpot(x = 1136f, ground = 578f, height = 34f),
        "forest_moss" to LandSpot(x = 918f, ground = 568f, height = 30f),
        "forest_log" to LandSpot(x = 890f, ground = 420f, height = 28f),
        "forest_den" to LandSpot(x = 1076f, ground = 506f, height = 38f),
        "forest_thicket" to LandSpot(x = 890f, ground = 478f, height = 42f),
        "forest_clearing" to LandSpot(x = 1262f, ground = 482f, height = 28f),
        "forest_trees" to LandSpot(x = 1120f, ground = 452f, height = 40f),
        "lake_ice_stand" to LandSpot(x = 856f, ground = 412f, height = 34f),
        "lake_sky" to LandSpot(x = 982f, ground = 342f, height = 54f),
        "lake_reeds" to LandSpot(x = 612f, ground = 476f, height = 26f),
        "lake_beach" to LandSpot(x = 664f, ground = 500f, height = 26f),
        "lake_water" to LandSpot(x = 700f, ground = 458f, height = 50f),
        "lake_rock" to LandSpot(x = 800f, ground = 462f, height = 24f),
        "castle_cushion" to LandSpot(x = 381f, ground = 249f, height = 30f),
        "castle_gate" to LandSpot(x = 462f, ground = 288f, height = 28f),
        "castle_keep" to LandSpot(x = 381f, ground = 104f, height = 44f),
        "castle_guard" to LandSpot(x = 302f, ground = 300f, height = 42f),
        "castle_hill" to LandSpot(x = 312f, ground = 448f, height = 48f),
        "castle_yard" to LandSpot(x = 430f, ground = 442f, height = 42f),
    )
