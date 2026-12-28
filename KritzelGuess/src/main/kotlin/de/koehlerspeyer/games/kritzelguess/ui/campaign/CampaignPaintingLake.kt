/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

// The lake, its shore and what waits there for a drawing.

/** The waterline, in painting units. */
internal const val WATERLINE = 4f

/** The top of the rock, in painting units. */
internal const val ROCK_TOP = 12f

/** The counter of the ice cream stand, in painting units. */
internal const val ICE_COUNTER = 33f

/** Water as far as every screen reaches. */
internal val Lake by lazy {
    CampaignPainting(
        layers = listOf(box(x = -FAR, y = 0f, width = 2 * FAR, height = FAR, color = Color(0xFF9CCFEA))),
        lively = waves(LAKE_WAVES),
    )
}

// Every other wave comes while the ones beside it go.
private fun waves(places: String) =
    places
        .split(" ")
        .map { line("M$it q7,-5 14,0 t14,0", width = 2.4f, color = Wave) }
        .withIndex()
        .groupBy(keySelector = { it.index % 2 }, valueTransform = { it.value })
        .map { (turn, lines) -> lapping(lines, way = if (turn == 0) 7f else -7f) }

/** Waves that come and go by a [way] to the side. */
internal fun lapping(waves: List<DoodleLayer>, way: Float) =
    drifting(waves, way = Offset(x = way, y = way * WAVE_SLANT), every = 6.5f)

/** The beach and the grass behind it. */
internal val LakeShore by lazy {
    CampaignPainting(
        listOf(
            area(
                "M-3000,3000 V6 Q-600,-6 -210,0 Q-90,4 -30,22 Q20,34 130,24 T420,34 Q900,44 " + "3000,34 V3000 Z",
                Sand,
            ),
            area(
                "M-3000,3000 V96 Q-600,84 -225,90 Q-110,94 -48,104 Q10,112 130,100 T420,112 " +
                    "Q900,120 3000,110 V3000 Z",
                Lawn,
            ),
        ),
    )
}

/** Ripples on the open water. */
internal val Ripples by lazy {
    CampaignPainting(
        layers = listOf(oval(x = 0f, y = -3f, radiusX = 58f, radiusY = 9f, color = Shallows)),
        lively =
            listOf(
                lapping(
                    listOf(line("M-50,-1 q8,-6 16,0 t16,0 t16,0 t16,0 t16,0 t16,0", width = 2.4f, color = Wave)),
                    way = 6f,
                ),
            ),
    )
}

/** A bay with reeds on both sides. */
internal val ReedBay by lazy {
    CampaignPainting(
        layers = listOf(oval(x = 0f, y = -3f, radiusX = 58f, radiusY = 9f, color = Shallows)),
        lively =
            listOf(
                bending(
                    listOf(
                        line(
                            "M-56,4 Q-58,-36 -50,-66 M-47,4 Q-47,-30 -54,-52 M-39,5 Q-41,-24 -36,-42 M56,4 " +
                                "Q58,-36 51,-62 M47,4 Q46,-30 53,-48 M39,5 Q41,-24 37,-40",
                            width = 2.6f,
                            color = Reed,
                        ),
                        line("M-50,-66 V-54 M-54,-52 V-42 M51,-62 V-50 M53,-48 V-38", width = 6f, color = Holzbraun),
                    ),
                    lean = .07f,
                ),
            ),
    )
}

/** A flat warm rock at the edge of the water. */
internal val FlatRock by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -1f, radiusX = 64f, radiusY = 9f, color = Shallows),
            area("M-56,0 Q-58,-14 -40,-18 H36 Q56,-16 58,0 Q0,8 -56,0 Z", Stone),
            area("M-56,0 Q-30,-8 8,-6 T58,0 Q0,8 -56,0 Z", StoneShade),
        ),
    )
}

/** A stand with a striped awning and an empty counter. */
internal val IceStand by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 50f, radiusY = 5f, color = Trampled),
            box(x = -38f, y = -98f, width = 76f, height = 98f, color = InsideLight),
            box(x = -40f, y = -30f, width = 80f, height = 30f, color = Himmelblau),
            line("M-24,-30 V0 M-8,-30 V0 M8,-30 V0 M24,-30 V0", width = 5f, color = Paper),
            box(x = -46f, y = -33f, width = 92f, height = 6f, color = Wood),
            box(x = -42f, y = -100f, width = 5f, height = 70f, color = Wood),
            box(x = 37f, y = -100f, width = 5f, height = 70f, color = Wood),
            area("M-52,-112 h17.33 v13 a8.67,6.5 0 0,1 -17.33,0 Z", Geranienrot),
        ) +
            stripes(AwningStripes(left = -52f, top = -112f, width = 104f), Geranienrot) +
            area("M-52,-112 L-42,-125 H42 L52,-112 Z", Geranienrot),
    )
}

/** A red buoy. */
internal val Buoy by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 20f, radiusY = 4f, color = Shallows),
            area("M-11,0 L-6,-26 H6 L11,0 Z", Geranienrot),
            box(x = -8.4f, y = -15f, width = 16.8f, height = 6f, color = Paper),
            disc(x = 0f, y = -29f, radius = 4f, color = Senf),
        ),
    )
}

/** A bucket and a shell on the beach. */
internal val SandToys by lazy {
    CampaignPainting(
        listOf(
            area("M-22,-24 H4 L0,0 H-18 Z", Himmelblau),
            line("M-22,-24 Q-9,-42 4,-24", width = 2.4f, color = Paper),
            area("M14,0 Q10,-14 22,-16 Q34,-14 30,0 Z", Blossom),
            line("M22,-1 V-14 M18,-1 L15,-11 M26,-1 L29,-11", width = 1.4f, color = Paper),
        ),
    )
}

private const val WAVE_SLANT = .1f
internal val Shallows = Color(0xFF8CC4E6)
private const val LAKE_WAVES =
    "-170,18 -60,34 120,16 70,66 -20,90 160,104 -20,140 230,60 -260,70 -330,30 330,130 280,24 -210,120"
