/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

// The inside of the tailor's shop. Shelves, pegs and stands are empty until the player draws something for them.

/** The top of the hat shelf, in painting units. */
internal const val SHELF_TOP = 6f

/** Where clothes end above the floor of the wardrobe, in painting units. */
internal const val WARDROBE_FLOOR = 25f

/** Where clothes on the rack end above the floor, in painting units. */
internal const val RAIL_FOOT = 8f

/** Where clothes on the line end above the ground, in painting units. */
internal const val LINE_FOOT = 12f

/** The top of the table, in painting units. */
internal const val TABLE_TOP = 54f

/** The middle of the rug, in painting units. */
internal const val RUG_MIDDLE = 5f

/** The wall of the tailor's shop, on and on beyond every screen. */
internal val ShopWall by lazy {
    CampaignPainting(
        listOf(box(x = -FAR, y = -FAR, width = 2 * FAR, height = FAR, color = Color(0xFFF6E9CF))) +
            List(WALL_BOARDS) { board ->
                line("M${(board - WALL_BOARDS / 2) * WALL_BOARD},-$FAR V0", width = 1.2f, color = Color(0xFFEBDBBB))
            } +
            listOf(
                box(x = -FAR, y = -64f, width = 2 * FAR, height = 64f, color = Color(0xFFEAD6AE)),
                line("M-$FAR,-64 H$FAR", width = 2.4f, color = Color(0xFFD9C08E)),
            ),
    )
}

/** The floorboards of the shop. */
internal val ShopFloor by lazy {
    CampaignPainting(
        listOf(
            box(x = -FAR, y = 0f, width = 2 * FAR, height = FAR, color = Color(0xFFD2A873)),
            box(x = -FAR, y = -7f, width = 2 * FAR, height = 9f, color = Wood),
        ) +
            listOf(30, 64, 102, 144, 190, 240).map {
                line("M-$FAR,$it H$FAR", width = 1.4f, color = Color(0xFFBD8F5C))
            },
    )
}

/** A long shelf with room for a drawing and the robot. */
internal val HatShelf by lazy {
    CampaignPainting(
        listOf(
            line("M-62,14 V0 L-44,0 M66,14 V0 L48,0", width = 4f, color = Holzbraun),
            box(x = -88f, y = -6f, width = 182f, height = 7f, color = Wood),
            box(x = -88f, y = 0f, width = 182f, height = 2.5f, color = WoodJoint),
        ),
    )
}

/** An open wardrobe with pegs on a rail. */
internal val Wardrobe by lazy {
    CampaignPainting(
        listOf(
            box(x = -86f, y = -160f, width = 172f, height = 160f, color = Holzbraun),
            box(x = -79f, y = -150f, width = 158f, height = 138f, color = PaleWood),
            line("M-40,-150 V-12 M0,-150 V-12 M40,-150 V-12", width = 1f, color = Color(0xFFD9BC85)),
            box(x = -79f, y = -142f, width = 158f, height = 5f, color = Wood),
            line("M-52,-137 V-130 M-18,-137 V-130 M18,-137 V-130", width = 3f, color = Holzbraun),
            box(x = -92f, y = -168f, width = 184f, height = 10f, color = Wood),
            box(x = -90f, y = -13f, width = 180f, height = 13f, color = Wood),
            line("M-88,-6 H88", width = 1.2f, color = WoodJoint),
        ),
    )
}

/** A rack with an empty hanger. */
internal val DressRail by lazy {
    CampaignPainting(
        listOf(
            line("M-54,0 V-138 M54,0 V-138", width = 5f, color = Wood),
            line("M-66,0 H-42 M42,0 H66", width = 5f, color = Holzbraun),
            box(x = -62f, y = -143f, width = 124f, height = 6f, color = Holzbraun),
            line("M0,-138 q5,2 2,6 q-2,2 -2,5 M-22,-116 L0,-127 L22,-116 Z", width = 2.6f, color = WoodJoint),
        ),
    )
}

/** A short line with two pegs. */
internal val ClothesLine by lazy {
    CampaignPainting(
        listOf(
            line("M-64,-96 Q0,-84 64,-96", width = 2.2f, color = Holzbraun),
            box(x = -15f, y = -98f, width = 5f, height = 13f, color = Senf),
            box(x = 10f, y = -98f, width = 5f, height = 13f, color = Senf),
            disc(x = -64f, y = -96f, radius = 4f, color = Holzbraun),
            disc(x = 64f, y = -96f, radius = 4f, color = Holzbraun),
        ),
    )
}

/** A long table with a drawer. */
internal val SewingTable by lazy {
    CampaignPainting(
        listOf(
            line("M-54,-46 L-60,0 M88,-46 L94,0", width = 6f, color = Holzbraun),
            box(x = -68f, y = -54f, width = 170f, height = 10f, color = Wood),
            box(x = -30f, y = -44f, width = 60f, height = 14f, color = WoodJoint),
            disc(x = 0f, y = -37f, radius = 2.6f, color = Senf),
        ),
    )
}

/** A round red rug. */
internal val ShoeMat by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -5f, radiusX = 66f, radiusY = 10f, color = Geranienrot),
            oval(x = 0f, y = -5f, radiusX = 57f, radiusY = 7f, color = Color(0xFFD9695F)),
        ),
    )
}

/** A window with a view of green hills. */
internal val ShopWindow by lazy {
    CampaignPainting(
        listOf(
            box(x = -40f, y = -92f, width = 80f, height = 84f, color = Holzbraun),
            box(x = -35f, y = -87f, width = 70f, height = 74f, color = Glass),
            area("M-35,-13 V-34 Q-10,-48 10,-34 T35,-36 V-13 Z", Lawn),
            line("M0,-87 V-13 M-35,-50 H35", width = 4f, color = Holzbraun),
            box(x = -46f, y = -9f, width = 92f, height = 6f, color = Wood),
        ),
    )
}

/** Four spools of thread on a board. */
internal val Spools by lazy {
    CampaignPainting(
        listOf(box(x = -44f, y = -4f, width = 88f, height = 5f, color = Wood)) +
            spool(x = -32f, thread = Geranienrot) +
            spool(x = -11f, thread = Himmelblau) +
            spool(x = 10f, thread = Senf) +
            spool(x = 31f, thread = Lodengruen),
    )
}

/** Rolls of cloth in a basket. */
internal val ClothBolts by lazy {
    CampaignPainting(
        listOf(
            area("M-22,-16 L-26,-66 h12 L-8,-16 Z", Himmelblau),
            area("M-8,-16 V-74 h13 V-16 Z", Senf),
            area("M6,-16 L14,-62 h12 L20,-16 Z", Leaves),
            line("M-25.5,-60 h12 M-8,-68 h13 M13.6,-56 h12", width = 2.4f, color = Paper),
            area("M-32,-24 H32 L26,0 H-26 Z", Wood),
            line("M-30,-16 H30 M-28,-8 H28", width = 2f, color = WoodJoint),
        ),
    )
}

/** A string of pennants over the square. */
internal val Bunting by lazy {
    CampaignPainting(
        layers = listOf(line("M-190,-14 Q-95,10 0,2 Q95,10 190,-14", width = 2f, color = Holzbraun)),
        lively =
            listOf(
                pennantOnString(x = -150, y = -5, color = Himmelblau),
                pennantOnString(x = -110, y = 1, color = Paper),
                pennantOnString(x = -70, y = 4, color = Geranienrot),
                pennantOnString(x = -30, y = 4, color = Senf),
                pennantOnString(x = 30, y = 4, color = Himmelblau),
                pennantOnString(x = 70, y = 4, color = Paper),
                pennantOnString(x = 110, y = 1, color = Geranienrot),
                pennantOnString(x = 150, y = -5, color = Senf),
            ),
    )
}

// A pennant that hangs from ([x], [y]). A draught in the shop moves one after the other.
private fun pennantOnString(x: Int, y: Int, color: Color) =
    bending(
        layers = listOf(area("M$x,$y m-8,0 h16 l-8,15 Z", color)),
        lean = .3f,
        ground = y.toFloat(),
        delay = x * DRAUGHT,
    )

private fun spool(x: Float, thread: Color) =
    listOf(
        box(x = x - 6f, y = -20f, width = 12f, height = 16f, color = thread),
        box(x = x - 8f, y = -22f, width = 16f, height = 3f, color = Holzbraun),
        box(x = x - 8f, y = -6f, width = 16f, height = 3f, color = Holzbraun),
    )

/** Farther than any screen shows, in painting units. */
internal const val FAR = 3000f

internal val PaleWood = Color(0xFFEAD2A4)
internal val Lawn = Color(0xFFA7C47C)
private const val DRAUGHT = .009f
private const val WALL_BOARDS = 41
private const val WALL_BOARD = 60
