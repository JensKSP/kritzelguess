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
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

// What the places on the map look like from afar.

/** A wide house seen from the side of its eaves. The joints of the [roof] tiles have the colour [joints]. */
internal fun cottage(wall: Color, roof: Color, joints: Color) =
    CampaignPainting(
        layers =
            listOf(
                box(x = -44f, y = -40f, width = 88f, height = 40f, color = wall),
                area("M-52,-38 L-38,-74 H38 L52,-38 Z", roof),
                line("M-47,-49 H47 M-42.5,-61 H42.5", width = 1.1f, color = joints),
                box(x = 20f, y = -88f, width = 10f, height = 18f, color = wall),
                box(x = 18f, y = -91f, width = 14f, height = 5f, color = roof),
            ) +
                window(x = -34f, y = -29f, width = 11f, height = 13f) +
                window(x = 23f, y = -29f, width = 11f, height = 13f) +
                area("M-9,0 V-24 Q-9,-28 -5,-28 H5 Q9,-28 9,-24 V0 Z", Holzbraun),
        lively = listOf(smoke(top = Offset(x = 25f, y = -91f))),
    )

/** The fountain on the village square. */
internal val Fountain by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -4f, radiusX = 40f, radiusY = 11f, color = StoneShade),
            oval(x = 0f, y = -8f, radiusX = 40f, radiusY = 11f, color = Stone),
            oval(x = 0f, y = -9f, radiusX = 32f, radiusY = 7.5f, color = Color(0xFF9CCFEA)),
            box(x = -4f, y = -40f, width = 8f, height = 32f, color = Stone),
            disc(x = 0f, y = -43f, radius = 6f, color = StoneShade),
            line("M-4,-36 Q-18,-34 -19,-10 M4,-36 Q18,-34 19,-10", width = 2.6f, color = Wave),
        ),
    )
}

/** The shop of the tailor, with a spool of thread on its gable. */
internal val TailorShop by lazy {
    CampaignPainting(
        layers =
            listOf(
                box(x = 21f, y = -98f, width = 10f, height = 36f, color = Color(0xFFE7D9EC)),
                box(x = 19f, y = -101f, width = 14f, height = 5f, color = Holzbraun),
                box(x = -46f, y = -56f, width = 92f, height = 56f, color = Color(0xFFE7D9EC)),
                area("M-46,-56 L0,-100 L46,-56 Z", Color(0xFFE7D9EC)),
                area("M-56,-52 L0,-106 L56,-52 L50,-44 L0,-92 L-50,-44 Z", Holzbraun),
                disc(x = 0f, y = -70f, radius = 13f, color = Paper),
                box(x = -5f, y = -77f, width = 10f, height = 14f, color = Geranienrot),
                box(x = -7.5f, y = -80f, width = 15f, height = 3.4f, color = Wood),
                box(x = -7.5f, y = -63.4f, width = 15f, height = 3.4f, color = Wood),
                line("M-5,-73 H5 M-5,-70 H5 M-5,-67 H5", width = .9f, color = RoofShade),
                box(x = -38f, y = -34f, width = 42f, height = 24f, color = Holzbraun),
                box(x = -35f, y = -31f, width = 36f, height = 18f, color = Glass),
                box(x = -31f, y = -24f, width = 7f, height = 11f, color = Himmelblau),
                box(x = -22f, y = -27f, width = 7f, height = 14f, color = Senf),
                box(x = -13f, y = -22f, width = 7f, height = 9f, color = Lodengruen),
                area("M14,0 V-26 Q14,-31 19,-31 H29 Q34,-31 34,-26 V0 Z", Holzbraun),
                area("M-42,-42 h8 v7 a4,3.4 0 0,1 -8,0 Z", Geranienrot),
                area("M-34,-42 h8 v7 a4,3.4 0 0,1 -8,0 Z", Paper),
                area("M-26,-42 h8 v7 a4,3.4 0 0,1 -8,0 Z", Geranienrot),
                area("M-18,-42 h8 v7 a4,3.4 0 0,1 -8,0 Z", Paper),
                area("M-10,-42 h8 v7 a4,3.4 0 0,1 -8,0 Z", Geranienrot),
                area("M-2,-42 h8 v7 a4,3.4 0 0,1 -8,0 Z", Paper),
            ),
        lively = listOf(smoke(top = Offset(x = 26f, y = -101f))),
    )
}

/** A boathouse on its posts. */
internal val BoatHouse by lazy {
    CampaignPainting(
        listOf(
            line("M-36,8 V-6 M36,8 V-6 M-12,8 V-6 M12,8 V-6", width = 5f, color = Holzbraun),
            box(x = -42f, y = -10f, width = 84f, height = 6f, color = Wood),
            box(x = -34f, y = -46f, width = 68f, height = 36f, color = Wood),
            line("M-34,-22 H34 M-34,-34 H34", width = 1f, color = WoodJoint),
            area("M-44,-44 L0,-74 L44,-44 L39,-37 L0,-63 L-39,-37 Z", Holzbraun),
            area("M-34,-44 L0,-66 L34,-44 Z", Wood),
            area("M-44,-44 L0,-74 L44,-44 L39,-37 L0,-63 L-39,-37 Z", Holzbraun),
            area("M-10,-10 V-32 H10 V-10 Z", Holzbraun),
        ),
    )
}

/** A raised hide for watching the animals of the forest. */
internal val RaisedHide by lazy {
    CampaignPainting(
        listOf(
            line("M-20,0 L-13,-60 M20,0 L13,-60 M-17,-26 L15,-44 M17,-26 L-15,-44", width = 4f, color = Holzbraun),
            box(x = -20f, y = -90f, width = 40f, height = 30f, color = Wood),
            box(x = -14f, y = -84f, width = 28f, height = 13f, color = Holzbraun),
            area("M-28,-88 L0,-108 L28,-88 Z", Holzbraun),
            line("M28,0 L22,-60 M25,-14 h8 M24,-28 h8 M23,-42 h8", width = 2.6f, color = WoodJoint),
        ),
    )
}

/** The fairy-tale castle, with a keep between four towers. Long pennants wave on the outer ones. */
internal val GreatCastle by lazy {
    CampaignPainting(
        layers =
            tower(x = -58f, base = 0f, width = 17f, height = 64f, roof = 30f) +
                tower(x = 41f, base = 0f, width = 17f, height = 64f, roof = 30f) +
                box(x = -44f, y = -48f, width = 88f, height = 48f, color = CastleWall) +
                List(WALL_TEETH) { tooth ->
                    box(x = -44f + tooth * 11.4f, y = -54f, width = 7.4f, height = 8f, color = CastleWall)
                } +
                tower(x = -33f, base = -46f, width = 13f, height = 34f, roof = 24f) +
                tower(x = 20f, base = -46f, width = 13f, height = 34f, roof = 24f) +
                listOf(
                    box(x = -14f, y = -104f, width = 28f, height = 60f, color = TowerWall),
                    box(x = -18f, y = -108f, width = 36f, height = 7f, color = CastleWall),
                ) +
                List(KEEP_TEETH) { tooth ->
                    box(x = -18f + tooth * 9.7f, y = -113f, width = 6.8f, height = 7f, color = CastleWall)
                } +
                listOf(
                    box(x = -2.4f, y = -92f, width = 4.8f, height = 11f, color = Holzbraun),
                    box(x = -2.4f, y = -70f, width = 4.8f, height = 11f, color = Holzbraun),
                    area("M-10,0 V-20 Q0,-33 10,-20 V0 Z", Holzbraun),
                    line("M-5,-1 V-22 M0,-1 V-25 M5,-1 V-22", width = 1.4f, color = Senf),
                    line("M-49.5,-94 V-117 M49.5,-94 V-117", width = 1.4f, color = Senf),
                ) +
                window(x = -34f, y = -34f, width = 8f, height = 11f, shutter = CastleRoof) +
                window(x = 26f, y = -34f, width = 8f, height = 11f, shutter = CastleRoof),
        lively =
            listOf(
                pennant(top = Offset(x = -49.5f, y = -117f), color = Geranienrot),
                pennant(top = Offset(x = 49.5f, y = -117f), color = Geranienrot),
            ),
    )
}

internal val Stone = Color(0xFFCFC8BB)
internal val StoneShade = Color(0xFFB3AB9C)
internal val Wave = Color(0xFF6FB2D9)
private const val WALL_TEETH = 8
private const val KEEP_TEETH = 4
