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
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

/** The farmhouse: white walls, a wooden gable and a balcony full of geraniums. */
internal val Farmhouse by lazy {
    CampaignPainting(
        layers =
            listOf(
                box(x = 19f, y = -84f, width = 11f, height = 26f, color = Chimney),
                box(x = 17f, y = -87f, width = 15f, height = 5f, color = Holzbraun),
                box(x = -42f, y = -30f, width = 84f, height = 30f, color = Plaster),
                area("M-42,-30 V-50 L0,-76 L42,-50 V-30 Z", Wood),
                line("M-42,-40 H42 M-30,-50 H30 M-16,-60 H16", width = 1f, color = WoodJoint),
            ) +
                window(x = -28f, y = -24f) +
                window(x = 19f, y = -24f) +
                area("M-7,0 V-19 Q-7,-21 -5,-21 H5 Q7,-21 7,-19 V0 Z", Holzbraun) +
                window(x = -20f, y = -50f, width = 8f, height = 9f) +
                window(x = 12f, y = -50f, width = 8f, height = 9f) +
                area("M-52,-45 L0,-82 L52,-45 L47,-38 L0,-71 L-47,-38 Z", Holzbraun) +
                box(x = -40f, y = -37f, width = 80f, height = 5f, color = Holzbraun) +
                List(GERANIUMS) { flower ->
                    disc(
                        x = -36f + flower * 8f,
                        y = -38.5f,
                        radius = 3f,
                        color = if (flower % 2 == 0) Color(0xFFF3C1C9) else Geranienrot,
                    )
                },
        lively = listOf(smoke(top = Offset(x = 24.5f, y = -87f))),
    )
}

/** A narrow village house in a pastel [wall] colour. */
internal fun villageHouse(wall: Color, roof: Color) =
    CampaignPainting(
        listOf(
            area("M-40,0 V-72 L0,-112 L40,-72 V0 Z", wall),
            area("M-48,-68 L0,-118 L48,-68 L42,-61 L0,-105 L-42,-61 Z", roof),
        ) +
            window(x = -26f, y = -62f, width = 13f, height = 15f) +
            window(x = 13f, y = -62f, width = 13f, height = 15f) +
            window(x = -6f, y = -92f, width = 12f, height = 12f) +
            window(x = -32f, y = -29f, width = 12f, height = 14f) +
            window(x = 20f, y = -29f, width = 12f, height = 14f) +
            area("M-10,0 V-25 Q-10,-28 -7,-28 H7 Q10,-28 10,-25 V0 Z", Holzbraun),
    )

/** The same house with a smoking chimney behind its roof. */
internal fun warmHouse(wall: Color, roof: Color) =
    CampaignPainting(
        layers =
            listOf(
                box(x = 17f, y = -116f, width = 12f, height = 34f, color = Chimney),
                box(x = 15f, y = -119f, width = 16f, height = 5f, color = roof),
            ) + villageHouse(wall, roof).layers,
        lively = listOf(smoke(top = Offset(x = 23f, y = -119f))),
    )

/** The fairy-tale castle with four towers of different heights. */
internal val Castle by lazy {
    CampaignPainting(
        tower(x = -44f, base = 0f, width = 15f, height = 62f, roof = 28f) +
            tower(x = 29f, base = 0f, width = 15f, height = 56f, roof = 26f) +
            box(x = -30f, y = -44f, width = 60f, height = 44f, color = CastleWall) +
            List(BATTLEMENTS) { tooth ->
                box(x = -30f + tooth * 10.6f, y = -50f, width = 7f, height = 8f, color = CastleWall)
            } +
            tower(x = -18f, base = -40f, width = 13f, height = 44f, roof = 30f) +
            tower(x = 6f, base = -40f, width = 12f, height = 30f, roof = 24f) +
            area("M-8,0 V-18 Q0,-28 8,-18 V0 Z", Holzbraun) +
            window(x = -22f, y = -34f, width = 7f, height = 9f, shutter = CastleRoof) +
            window(x = 15f, y = -34f, width = 7f, height = 9f, shutter = CastleRoof) +
            line("M-11.5,-113 v-9", width = 1.5f, color = Senf) +
            area("M-11.5,-122 l9,3 l-9,3 Z", Geranienrot),
    )
}

/** Lederhosen with braces and a felt hat, hung up like an outfit on a peg. */
internal val FestiveOutfit by lazy {
    CampaignPainting(
        listOf(
            area("M-26,-50 H26 L30,0 H6 L2,-22 H-2 L-6,0 H-30 Z", Wood),
            line("M-18,-50 L-14,-74 M18,-50 L14,-74 M-16,-62 H16", width = 7f, color = Lodengruen),
            line("M-27,-5 H-9 M9,-5 H27 M-10,-42 h20", width = 3f, color = Senf),
            area("M-26,-84 Q-22,-112 -12,-110 Q0,-104 12,-110 Q22,-112 26,-84 Z", Lodengruen),
            area("M-44,-82 Q0,-94 44,-82 Q0,-72 -44,-82 Z", Color(0xFF3F4F39)),
            line("M-24,-89 Q0,-95 24,-89", width = 5f, color = Geranienrot),
            area("M18,-92 Q24,-122 40,-126 Q40,-106 26,-92 Z", Paper),
        ),
    )
}

/** A sailboat on a small lake. */
internal val Sailboat by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -2f, radiusX = 72f, radiusY = 20f, color = Color(0xFF8CC4E6)),
            area("M-40,-22 H40 L28,-4 H-28 Z", RoofRed),
            line("M0,-22 V-90", width = 4f, color = Holzbraun),
            area("M4,-88 L36,-30 H4 Z", Paper),
            area("M-4,-80 L-30,-30 H-4 Z", Himmelblau),
            line("M-46,0 q11,-7 23,0 t23,0 t23,0 t23,0", width = 5f, color = Color(0xFF5FA6D0)),
        ),
    )
}

internal fun window(
    x: Float,
    y: Float,
    width: Float = 9f,
    height: Float = 11f,
    shutter: Color = Lodengruen,
): List<DoodleLayer> =
    listOf(
        box(x = x - SHUTTER - SHUTTER_GAP, y = y, width = SHUTTER, height = height, color = shutter),
        box(x = x + width + SHUTTER_GAP, y = y, width = SHUTTER, height = height, color = shutter),
        box(x = x, y = y, width = width, height = height, color = Glass),
        line("M${x + width / 2},$y v$height M$x,${y + height / 2} h$width", width = 1.3f, color = Paper),
    )

internal fun tower(x: Float, base: Float, width: Float, height: Float, roof: Float): List<DoodleLayer> {
    val eaves = base - height
    return listOf(
        box(x = x, y = eaves, width = width, height = height, color = TowerWall),
        area("M${x - EAVES},$eaves h${width + 2 * EAVES} L${x + width / 2},${eaves - roof} Z", CastleRoof),
        box(x = x + (width - SLIT) / 2, y = eaves + 2 * SLIT, width = SLIT, height = 9f, color = Holzbraun),
    )
}

internal val RoofRed = Color(0xFFB5563C)
internal val RoofShade = Color(0xFF9A4631)
internal val Plaster = Color(0xFFFBF1DC)
internal val Chimney = Color(0xFFA98C78)
internal val Glass = Color(0xFFBFDDF0)
internal val TowerWall = Color(0xFFF6F1E6)
internal val CastleWall = Color(0xFFEFE7D6)
internal val CastleRoof = Color(0xFF5E86AE)
private const val GERANIUMS = 10
private const val EAVES = 3f
private const val SHUTTER = 3.5f
private const val SHUTTER_GAP = .5f
private const val SLIT = 4f
private const val BATTLEMENTS = 6
