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
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

// What grows, lies and floats between the places of the map.

/** A fir in full sun, a little lighter than those in front of it. */
internal val MeadowFir by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                bending(
                    listOf(
                        box(x = -5f, y = -12f, width = 10f, height = 12f, color = Holzbraun),
                        area(
                            "M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H-40 L-18,-42 H-32 L-13,-74 H-24 Z",
                            Color(0xFF5F8759),
                        ),
                        area("M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H6 Z", Color(0xFF527A52)),
                    ),
                    lean = TREE_LEAN,
                ),
            ),
    )
}

/** A fir so far away that the air makes it pale. */
internal val HazyFir by lazy {
    CampaignPainting(
        listOf(
            box(x = -5f, y = -12f, width = 10f, height = 12f, color = Color(0xFF6E5138)),
            area("M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H-40 L-18,-42 H-32 L-13,-74 H-24 Z", Color(0xFF7DA37A)),
            area("M0,-112 L24,-74 H13 L32,-42 H18 L40,-10 H6 Z", Color(0xFF729870)),
        ),
    )
}

/** A round bush. */
internal val Bush by lazy {
    CampaignPainting(
        listOf(
            oval(x = -20f, y = -12f, radiusX = 24f, radiusY = 14f, color = LeafShade),
            oval(x = 20f, y = -12f, radiusX = 24f, radiusY = 14f, color = LeafShade),
            oval(x = 0f, y = -18f, radiusX = 26f, radiusY = 18f, color = Leaves),
            oval(x = -8f, y = -24f, radiusX = 14f, radiusY = 9f, color = LeafLight),
        ),
    )
}

/** A bush in bloom. */
internal val BlossomBush by lazy {
    CampaignPainting(
        Bush.layers +
            listOf(
                disc(x = -24f, y = -14f, radius = 3.4f, color = Blossom),
                disc(x = -6f, y = -26f, radius = 3.4f, color = Paper),
                disc(x = 12f, y = -20f, radius = 3.4f, color = Blossom),
                disc(x = 26f, y = -10f, radius = 3.4f, color = Paper),
                disc(x = 2f, y = -10f, radius = 3.4f, color = Blossom),
            ),
    )
}

/** Two flowers in the grass. */
internal val Flowers by lazy {
    CampaignPainting(
        listOf(
            disc(x = -5f, y = -3f, radius = 2.8f, color = Geranienrot),
            disc(x = 5f, y = 0f, radius = 2.8f, color = RautenWeiss),
        ),
    )
}

/** Reeds with cattails at the edge of the water. */
internal val Reeds by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                bending(
                    listOf(
                        line(
                            "M-16,2 Q-18,-26 -12,-42 M-6,3 Q-8,-20 -4,-34 M6,3 Q6,-28 12,-46 M15,2 Q17,-18 22,-30",
                            width = 3f,
                            color = Reed,
                        ),
                        line("M-12,-42 V-32 M12,-46 V-35", width = 6f, color = Holzbraun),
                    ),
                    lean = .08f,
                ),
            ),
    )
}

/** A bare rock on the slope of a mountain. */
internal val Crag by lazy {
    CampaignPainting(
        listOf(
            area("M-30,0 L-24,-44 L-8,-62 L12,-50 L20,-18 L30,0 Z", Color(0xFFB9B3A8)),
            area("M-8,-62 L12,-50 L20,-18 L30,0 H4 L0,-26 Z", Color(0xFFA29B8F)),
        ),
    )
}

/** A hot-air balloon over the mountains. */
internal val Balloon by lazy {
    CampaignPainting(
        layers = emptyList(),
        lively =
            listOf(
                drifting(
                    listOf(
                        line("M-22,-64 L-8,-20 M22,-64 L8,-20 M0,-58 V-20", width = 1.6f, color = Holzbraun),
                        box(x = -10f, y = -20f, width = 20f, height = 15f, color = Wood),
                        line("M-10,-15 H10 M-10,-10 H10", width = 1.2f, color = WoodJoint),
                        disc(x = 0f, y = -96f, radius = 40f, color = Geranienrot),
                        area("M-27,-67 L-9,-52 H9 L27,-67 Z", Geranienrot),
                        oval(x = 0f, y = -96f, radiusX = 25f, radiusY = 40f, color = Paper),
                        oval(x = 0f, y = -96f, radiusX = 10f, radiusY = 40f, color = Himmelblau),
                        area("M-16,-65 L-9,-52 H9 L16,-65 Z", Paper),
                        area("M-6,-57 L-4,-52 H4 L6,-57 Z", Himmelblau),
                    ),
                    way = Offset(x = 7f, y = 9f),
                    every = 13f,
                ),
            ),
    )
}

/** A wooden bridge where the road crosses the river. Its middle is on the road. */
internal val Bridge by lazy {
    CampaignPainting(
        listOf(
            area("M-50,-12.5 Q0,-32.5 50,-12.5 V25 Q0,5 -50,25 Z", Wood),
            line(
                "M-33.3,-17.1 v31.2 M-16.7,-22.1 v31.2 M0.0,-23.8 v31.2 M16.7,-22.1 v31.2 M33.3,-17.1 v31.2",
                width = 1.9f,
                color = WoodJoint,
            ),
            line("M-50,-15 v-16.25 M50,-15 v-16.25 M-50,-27.5 Q0,-48.75 50,-27.5", width = 4.5f, color = Holzbraun),
            line("M-50,22.5 v-16.25 M50,22.5 v-16.25 M-50,10 Q0,-11.25 50,10", width = 4.5f, color = Holzbraun),
        ),
    )
}

/** A long bank of clouds, flat below, that lies before a place nobody can visit yet. */
internal val CloudBank by lazy {
    CampaignPainting(
        listOf(
            oval(x = -38.2f, y = 1.3f, radiusX = 10.8f, radiusY = 4.5f, color = Color(0xFFDDEAF4)),
            oval(x = -23.5f, y = -0.7f, radiusX = 14.7f, radiusY = 6.2f, color = Color(0xFFDDEAF4)),
            oval(x = -4.8f, y = -2.1f, radiusX = 18.6f, radiusY = 7.8f, color = Color(0xFFDDEAF4)),
            oval(x = 15.7f, y = -1.2f, radiusX = 16.7f, radiusY = 7f, color = Color(0xFFDDEAF4)),
            oval(x = 32.4f, y = 0.2f, radiusX = 13.7f, radiusY = 5.8f, color = Color(0xFFDDEAF4)),
            oval(x = 45.1f, y = 1.4f, radiusX = 9.8f, radiusY = 4.1f, color = Color(0xFFDDEAF4)),
            oval(x = 3f, y = 2.3f, radiusX = 51f, radiusY = 2.8f, color = Color(0xFFDDEAF4)),
            oval(x = -42f, y = 0f, radiusX = 11f, radiusY = 4.6f, color = Color(0xFFF8FBFF)),
            oval(x = -27f, y = -2f, radiusX = 15f, radiusY = 6.3f, color = Color(0xFFF8FBFF)),
            oval(x = -8f, y = -3.4f, radiusX = 19f, radiusY = 8f, color = Color(0xFFF8FBFF)),
            oval(x = 13f, y = -2.5f, radiusX = 17f, radiusY = 7.1f, color = Color(0xFFF8FBFF)),
            oval(x = 30f, y = -1.1f, radiusX = 14f, radiusY = 5.9f, color = Color(0xFFF8FBFF)),
            oval(x = 43f, y = 0.1f, radiusX = 10f, radiusY = 4.2f, color = Color(0xFFF8FBFF)),
            oval(x = 0f, y = 1f, radiusX = 52f, radiusY = 2.8f, color = Color(0xFFF8FBFF)),
        ),
    )
}

internal val LeafShade = Color(0xFF739A49)
internal val Leaves = Color(0xFF7FA653)
internal val LeafLight = Color(0xFF8DB462)
internal val Blossom = Color(0xFFF3C1C9)
internal val Reed = Color(0xFF6F9A4B)
