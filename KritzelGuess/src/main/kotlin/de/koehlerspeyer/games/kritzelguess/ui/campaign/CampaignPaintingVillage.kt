/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// What stands in the village. The nest, the counters and the hill wait for the drawings of the player.

/** The top of the hill, in painting units. */
internal const val VILLAGE_HILL_TOP = 31f

/** The height of the nest on the chimney, in painting units. */
internal const val NEST = 129f

/** The height of the counter of a stall, in painting units. */
internal const val STALL_COUNTER = 26f

/** The middle of the square, in painting units. */
internal const val SQUARE_MIDDLE = 6f

/** The height of the seat, in painting units. */
internal const val BENCH_SEAT = 25f

/** A green hill with a path up to its empty top. */
internal val VillageHill by lazy {
    CampaignPainting(
        listOf(
            area("M-78,0 Q-70,-26 -30,-32 H36 Q74,-26 82,0 Z", SunnyHill),
            area("M-6,-32 H6 Q12,-14 26,0 H-2 Q-2,-16 -6,-32 Z", Sand),
        ),
    )
}

/** A house with an empty nest on its chimney. */
internal val NestHouse by lazy {
    CampaignPainting(
        villageHouse(wall = YellowWall, roof = RoofRed).layers +
            listOf(
                box(x = -9f, y = -124f, width = 18f, height = 16f, color = Chimney),
                oval(x = 0f, y = -126f, radiusX = 30f, radiusY = 6f, color = Holzbraun),
                line(
                    "M-28,-128 L-14,-124 M-20,-130 L4,-125 M-4,-130 L18,-125 M10,-130 L29,-127",
                    width = 2.4f,
                    color = WoodJoint,
                ),
            ),
    )
}

/** A market stall with an empty counter. Its awning has stripes in this [color]. */
internal fun marketStall(color: Color) =
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 58f, radiusY = 5f, color = Trampled),
            box(x = -44f, y = -98f, width = 88f, height = 76f, color = InsideLight),
            line("M-44,-46 H44 M-44,-70 H44", width = 1f, color = InsideJoint),
            box(x = -48f, y = -100f, width = 5f, height = 100f, color = Wood),
            box(x = 43f, y = -100f, width = 5f, height = 100f, color = Wood),
            box(x = -50f, y = -22f, width = 100f, height = 22f, color = Wood),
            line("M-30,-21 V-1 M-10,-21 V-1 M10,-21 V-1 M30,-21 V-1", width = 1f, color = WoodJoint),
            box(x = -54f, y = -26f, width = 108f, height = 5f, color = Holzbraun),
        ) +
            stripes(AwningStripes(left = -56f, top = -106f, width = 112f), color) +
            area("M-56,-106 L-46,-121 H46 L56,-106 Z", color),
    )

internal val RedStall by lazy { marketStall(Geranienrot) }

internal val BlueStall by lazy { marketStall(Himmelblau) }

/** Where the scallops of an awning hang. */
internal data class AwningStripes(val left: Float, val top: Float, val width: Float)

/** The scallops of an awning, in turns [color] and white. */
internal fun stripes(awning: AwningStripes, color: Color) =
    List(AWNING_STRIPES) { stripe ->
        val width = awning.width / AWNING_STRIPES
        area(
            "M${awning.left + stripe * width},${awning.top} h$width v10 a${width / 2},7 0 0,1 ${-width},0 Z",
            if (stripe % 2 == 0) color else Paper,
        )
    }

/** The paved square in the middle of the village. */
internal val VillageSquare by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -9f, radiusX = 86f, radiusY = 15f, color = Stone),
            line(
                "M-60,-9 H60 M-44,-16 H44 M-44,-2 H44 M-24,-23 V5 M24,-23 V5 M0,-23 V5",
                width = 1.4f,
                color = StoneShade,
            ),
        ),
    )
}

/** A long bench. */
internal val Bench by lazy {
    CampaignPainting(
        listOf(
            line("M-60,-18 V0 M46,-18 V0", width = 6f, color = Holzbraun),
            box(x = -74f, y = -25f, width = 132f, height = 8f, color = Wood),
            line("M-74,-21 H58", width = 1.2f, color = WoodJoint),
        ),
    )
}

/** A tub full of geraniums. */
internal val FlowerTub by lazy {
    CampaignPainting(
        listOf(
            area("M-30,-22 H30 L24,0 H-24 Z", Wood),
            line("M-28,-15 H28 M-26,-7 H26", width = 2.2f, color = WoodJoint),
            oval(x = 0f, y = -26f, radiusX = 30f, radiusY = 9f, color = Reed),
        ) +
            listOf(Offset(x = -22f, y = -28f), Offset(x = 0f, y = -30f), Offset(x = 22f, y = -28f)).map {
                disc(x = it.x, y = it.y, radius = 4.4f, color = Geranienrot)
            } +
            listOf(Offset(x = -11f, y = -33f), Offset(x = 11f, y = -34f)).map {
                disc(x = it.x, y = it.y, radius = 4.4f, color = Blossom)
            },
    )
}

/** A house of the village in pale red. */
internal val RedHouse by lazy { warmHouse(wall = Color(0xFFF0C9B4), roof = Holzbraun) }

/** A house of the village in pale green. */
internal val GreenHouse by lazy { warmHouse(wall = Color(0xFFD6E4C9), roof = Holzbraun) }

internal val Trampled = Color(0xFFC9B88C)
internal val SunnyHill = Color(0xFF9DBB72)
private const val AWNING_STRIPES = 6
