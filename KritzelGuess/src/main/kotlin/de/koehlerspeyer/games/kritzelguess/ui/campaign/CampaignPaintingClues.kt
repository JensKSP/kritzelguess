/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.DoodlePen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// What looks odd where a picture hides its extra. Each lies on the painting that it belongs to, in the same units, and
// each stands out in its own way.

/** The barn door stands open a crack, and something long leans behind it. */
internal val BarnDoorAjar by lazy {
    CampaignPainting(
        listOf(
            box(x = 9.8f, y = -25.4f, width = 4.6f, height = 24.4f, color = Shadow),
            line("M11.4,-1.6 V-13.5 M13.2,-1.6 V-11", width = 1f, color = Color(0xFFD6A05A)),
        ),
    )
}

/** The barn door is open. */
internal val BarnDoorOpen by lazy {
    CampaignPainting(
        listOf(
            box(x = -15.4f, y = -26.4f, width = 30.8f, height = 25.8f, color = Shadow),
            area("M15.6,-27 L30,-30 V2.4 L15.6,0 Z", Holzbraun),
            line("M16.6,-25.6 L29,-28 V.8 L16.6,-1 Z M16.6,-1 L29,-28", width = 1.4f, color = Paper),
        ),
    )
}

/** One window of the yellow house has red shutters. All the others are green. */
internal val RedShutters by lazy {
    CampaignPainting(window(x = 20f, y = -29f, width = 12f, height = 14f, shutter = Geranienrot))
}

/** A red thread hangs out of the table's drawer. */
internal val LooseThread by lazy {
    CampaignPainting(
        listOf(
            box(x = -30f, y = -30.6f, width = 60f, height = 2f, color = Shadow),
            line("M19,-29.4 q4,4 1.4,8 t1.2,7 t-1,6", width = 1.5f, color = Geranienrot),
        ),
    )
}

/** The drawer is pulled out. */
internal val DrawerOpen by lazy {
    CampaignPainting(
        listOf(
            box(x = -30f, y = -44f, width = 60f, height = 9f, color = Shadow),
            area("M-34,-37 H34 V-20 H-34 Z", WoodJoint),
        ),
    )
}

/** A knot in the trunk has the shape of a heart. */
internal val HeartKnot by lazy {
    CampaignPainting(
        listOf(
            HeartShape.copy(fill = Color(0xFF5E3722)),
            HeartShape.copy(fill = null, pen = DoodlePen(1f, KnotEdge)),
        ),
    )
}

/** There is light in one window of the towers. */
internal val LitWindow by lazy {
    CampaignPainting(
        listOf(
            disc(x = 49.5f, y = -51.5f, radius = 12.5f, color = Glow.copy(alpha = .35f)),
            disc(x = 49.5f, y = -51.5f, radius = 8.5f, color = Glow.copy(alpha = .6f)),
            box(x = 47.2f, y = -56.4f, width = 4.6f, height = 9.8f, color = WindowLight),
        ),
    )
}

/** Light behind a window in the dark. */
internal val WindowLight = Color(0xFFFFC93C)

private val Shadow = Color(0xFF28180F)
private val Glow = Color(0xFFFFE27A)
private val KnotEdge = Color(0xFFCDA070)
private val HeartShape =
    area(
        "M48.6,-19.4 C42.4,-24 43.4,-28.8 46.4,-28.4 Q48,-28 48.6,-26.2 Q49.2,-28 50.8,-28.4 " +
            "C53.8,-28.8 54.8,-24 48.6,-19.4 Z",
        KnotEdge,
    )
