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
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

// What stands around the castle.

/** The top of the keep, in painting units. */
internal const val KEEP_TOP = 113f

/** The top of the hill below the rainbow, in painting units. */
internal const val RAINBOW_HILL_TOP = 26f

/** The floor of the sentry box, in painting units. */
internal const val SENTRY_FLOOR = 3f

/** The lower edge inside the board, in painting units. */
internal const val BOARD_FOOT = 36f

/** The top of the cushion, in painting units. */
internal const val CUSHION_TOP = 56f

/** The middle of the yard, in painting units. */
internal const val YARD_MIDDLE = 6f

/** A hill at the foot of a rainbow. */
internal val RainbowHill by lazy {
    CampaignPainting(
        listOf(Color(0xFFE9A39B), Color(0xFFF3D08A), Color(0xFFBFD69A), Color(0xFFA9CDE8)).mapIndexed { band, color ->
            val radius = RAINBOW - band * BAND
            line("M-$radius,-20 a$radius,$radius 0 0,1 ${2 * radius},0", width = 6.4f, color = color)
        } + area("M-104,0 Q-88,-26 -40,-32 H44 Q90,-26 106,0 Z", SunnyHill),
    )
}

/** The striped box of the castle guard. */
internal val SentryBox by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 56f, radiusY = 5f, color = Trampled),
            box(x = -48f, y = -104f, width = 96f, height = 104f, color = Paper),
        ) +
            listOf(-104f, -78f, -52f, -26f).map {
                box(x = -48f, y = it, width = 10f, height = 13f, color = Himmelblau)
            } +
            listOf(-91f, -65f, -39f, -13f).map { box(x = 38f, y = it, width = 10f, height = 13f, color = Himmelblau) } +
            listOf(
                area("M-38,0 V-82 Q-37,-99 0,-99 Q37,-99 38,-82 V0 Z", InsideLight),
                area("M-56,-102 L0,-136 L56,-102 Z", CastleRoof),
                disc(x = 0f, y = -138f, radius = 4.5f, color = Senf),
            ),
    )
}

/** A board with a hook beside the castle road. */
internal val KeyPost by lazy {
    CampaignPainting(
        listOf(
            line("M-34,0 V-30 M34,0 V-30", width = 7f, color = Holzbraun),
            box(x = -50f, y = -104f, width = 100f, height = 76f, color = Wood),
            box(x = -44f, y = -98f, width = 88f, height = 64f, color = InsideLight),
            area("M-56,-102 L-46,-114 H46 L56,-102 Z", Holzbraun),
            disc(x = 0f, y = -95f, radius = 3.4f, color = Senf),
        ),
    )
}

/** A red cushion with golden tassels on a stone foot. */
internal val Cushion by lazy {
    CampaignPainting(
        listOf(
            area("M-20,0 L-14,-8 V-34 H14 V-8 L20,0 Z", Stone),
            box(x = -24f, y = -42f, width = 48f, height = 9f, color = StoneShade),
            area("M-46,-46 Q-52,-58 -40,-60 Q0,-52 40,-60 Q52,-58 46,-46 Q0,-36 -46,-46 Z", Geranienrot),
            disc(x = -46f, y = -47f, radius = 4f, color = Senf),
            disc(x = 46f, y = -47f, radius = 4f, color = Senf),
        ),
    )
}

/** Fine gravel in front of the castle. */
internal val GravelYard by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -6f, radiusX = 92f, radiusY = 13f, color = Color(0xFFE3CE9E)),
            oval(x = 0f, y = -7f, radiusX = 82f, radiusY = 10f, color = Color(0xFFEEDFB8)),
        ),
    )
}

private const val RAINBOW = 86
private const val BAND = 6
