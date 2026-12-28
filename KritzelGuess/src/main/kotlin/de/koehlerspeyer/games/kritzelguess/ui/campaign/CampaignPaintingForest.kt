/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

// The homes in the forest.

/** The room between the two trees begins here, in painting units. */
internal const val BRANCHES_FOOT = 38f

/** The middle of the bushes, in painting units. */
internal const val THICKET_MIDDLE = 26f

/** The floor of the den, in painting units. */
internal const val DEN_FLOOR = 3f

/** The top of the trunk, in painting units. */
internal const val LOG_TOP = 24f

/** The middle of the moss, in painting units. */
internal const val MOSS_MIDDLE = 8f

/** The air right above the flowers, in painting units. */
internal const val ABOVE_FLOWERS = 33f

/** Two trees whose branches reach for each other. */
internal val WebTrees by lazy {
    CampaignPainting(
        layers =
            listOf(
                area("M-60,0 Q-54,-60 -58,-150 H-44 Q-42,-60 -36,0 Z", Holzbraun),
                area("M60,0 Q54,-60 58,-150 H44 Q42,-60 36,0 Z", Holzbraun),
                line(
                    "M-48,-122 Q-20,-138 0,-132 M48,-116 Q22,-134 -2,-132 M-44,-28 Q-30,-22 -20,-14 " +
                        "M44,-34 Q30,-26 22,-16",
                    width = 5f,
                    color = Holzbraun,
                ),
            ),
        lively =
            listOf(
                bending(
                    listOf(
                        disc(x = -54f, y = -154f, radius = 26f, color = Leaves),
                        disc(x = 54f, y = -154f, radius = 26f, color = Leaves),
                        disc(x = -24f, y = -166f, radius = 22f, color = LeafLight),
                        disc(x = 24f, y = -166f, radius = 22f, color = LeafLight),
                        disc(x = 0f, y = -158f, radius = 20f, color = Leaves),
                    ),
                    lean = .09f,
                    ground = CROWNS_FOOT,
                ),
            ),
    )
}

/** Low bushes with red berries. */
internal val Thicket by lazy {
    CampaignPainting(
        listOf(
            oval(x = -34f, y = -18f, radiusX = 32f, radiusY = 20f, color = Reed),
            oval(x = 34f, y = -18f, radiusX = 32f, radiusY = 20f, color = Reed),
            oval(x = 0f, y = -20f, radiusX = 38f, radiusY = 24f, color = Leaves),
            oval(x = -18f, y = -28f, radiusX = 20f, radiusY = 14f, color = LeafLight),
            oval(x = 22f, y = -26f, radiusX = 18f, radiusY = 12f, color = LeafLight),
            disc(x = -40f, y = -22f, radius = 3f, color = Geranienrot),
            disc(x = 36f, y = -24f, radius = 3f, color = Geranienrot),
            disc(x = 8f, y = -14f, radius = 3f, color = Geranienrot),
        ),
    )
}

/** A den in a grassy mound. */
internal val FoxDen by lazy {
    CampaignPainting(
        listOf(
            area("M-84,0 Q-82,-74 -34,-100 Q0,-114 36,-98 Q82,-72 84,0 Z", Mound),
            area("M-60,0 Q-62,-72 -24,-88 Q0,-96 26,-87 Q62,-70 60,0 Z", Holzbraun),
            area("M-53,0 Q-54,-66 -21,-81 Q0,-88 23,-80 Q54,-64 53,0 Z", Color(0xFFE9D6B0)),
            line(
                "M-72,-30 l-4,-9 M-68,-46 l-7,-7 M68,-40 l6,-8 M60,-64 l3,-10 M-40,-94 l-3,-9 " + "M30,-100 l3,-9",
                width = 2.4f,
                color = Stalk,
            ),
        ),
    )
}

/** A fallen trunk with moss on it. */
internal val Log by lazy {
    CampaignPainting(
        listOf(
            box(x = -54f, y = -24f, width = 104f, height = 24f, color = Holzbraun),
            oval(x = 50f, y = -12f, radiusX = 8f, radiusY = 12f, color = Color(0xFFE0B97F)),
            oval(x = 50f, y = -12f, radiusX = 4f, radiusY = 6.5f, color = Color(0xFFC99A66)),
            disc(x = -54f, y = -12f, radius = 12f, color = Holzbraun),
            line("M-46,-17 H26 M-52,-8 H34", width = 1.6f, color = WoodJoint),
            oval(x = -28f, y = -25f, radiusX = 16f, radiusY = 4f, color = Mound),
        ),
    )
}

/** A soft cushion of moss. */
internal val Moss by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -5f, radiusX = 64f, radiusY = 10f, color = Leaves),
            oval(x = -14f, y = -8f, radiusX = 32f, radiusY = 6f, color = MossLight),
            line("M-54,-6 l-4,-9 M-48,-7 l1,-10 M52,-6 l4,-9 M46,-7 l-1,-9", width = 2f, color = Stalk),
        ),
    )
}

/** Flowers in a clearing. */
internal val SunnyFlowers by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                bending(
                    listOf(
                        line(
                            "M-40,0 V-15 M-24,0 V-22 M-6,0 V-14 M10,0 V-20 M26,0 V-13 M40,0 V-18",
                            width = 2.2f,
                            color = Stalk,
                        ),
                    ) +
                        blossom(Offset(x = -40f, y = -18f), radius = 6f, color = Senf) +
                        blossom(Offset(x = -24f, y = -26f), radius = 7f, color = Geranienrot) +
                        blossom(at = Offset(x = -6f, y = -17f), radius = 5.4f, color = RautenWeiss, heart = Senf) +
                        blossom(Offset(x = 10f, y = -24f), radius = 6.4f, color = Senf) +
                        blossom(Offset(x = 26f, y = -16f), radius = 5.6f, color = Geranienrot) +
                        blossom(at = Offset(x = 40f, y = -22f), radius = 6.4f, color = RautenWeiss, heart = Senf),
                    lean = .13f,
                ),
            ),
    )
}

private fun blossom(at: Offset, radius: Float, color: Color, heart: Color = Paper) =
    listOf(
        disc(x = at.x, y = at.y, radius = radius, color = color),
        disc(x = at.x, y = at.y, radius = 2.3f, color = heart),
    )

// The crowns begin here, above the branches that hold a drawing.
private const val CROWNS_FOOT = -118f
internal val Stalk = Color(0xFF7E9E57)
internal val Mound = Color(0xFF8FAF66)
internal val MossLight = Color(0xFF8FB565)
