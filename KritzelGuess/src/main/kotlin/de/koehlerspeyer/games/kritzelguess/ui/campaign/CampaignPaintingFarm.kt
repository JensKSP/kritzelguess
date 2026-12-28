/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

// The homes on the farm. Each one leaves a calm, light space for the animal that the player draws.

/** The height of the barn's ridge, where the cat sits, in painting units. */
internal const val BARN_RIDGE = 65f

/** The height of the straw in the pigsty, in painting units. */
internal const val STY_FLOOR = 3f

/** The height of the nest in the chicken coop, in painting units. */
internal const val COOP_FLOOR = 17f

/** The barn from its long side, with a ridge wide enough for a cat. */
internal val Barn by lazy {
    CampaignPainting(
        listOf(
            box(x = -43f, y = -36f, width = 86f, height = 36f, color = Wood),
            line("M-34,0 V-34 M-25,0 V-34 M25,0 V-34 M34,0 V-34", width = 1f, color = WoodJoint),
            area("M-50,-33 L-42,-64 H42 L50,-33 Z", RoofRed),
            line("M-46,-43 H46 M-43.5,-53 H43.5", width = 1f, color = RoofShade),
            line("M-42,-63.5 H42", width = 3f, color = RoofShade),
            box(x = -16f, y = -27f, width = 32f, height = 27f, color = Holzbraun),
            line("M-15,-26 H15 V-1 H-15 Z M0,-26 V-1 M-15,-1 L0,-26 L15,-1", width = 1.6f, color = Paper),
        ),
    )
}

/** The pigsty: a low roof over fresh straw, open at the front. */
internal val PigSty by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 52f, radiusY = 6f, color = Mud),
            box(x = -41f, y = -62f, width = 82f, height = 62f, color = InsideLight),
            line("M-41,-22 H41 M-41,-42 H41", width = 1f, color = InsideJoint),
            oval(x = 0f, y = -3f, radiusX = 41f, radiusY = 5f, color = Straw),
            box(x = -45f, y = -62f, width = 6f, height = 62f, color = Wood),
            box(x = 39f, y = -62f, width = 6f, height = 62f, color = Wood),
            area("M-54,-59 L-46,-76 H46 L54,-59 Z", Holzbraun),
        ),
    )
}

/** The chicken coop on its stilts, with an open nest and a ramp down to the grass. */
internal val ChickenCoop by lazy {
    CampaignPainting(
        listOf(
            line("M-29,0 V-16 M29,0 V-16", width = 5f, color = Holzbraun),
            line("M-34,-15 L-56,-1", width = 5f, color = Wood),
            line("M-41,-14.5 l3,5 M-47,-10.5 l3,5 M-53,-6.5 l3,5", width = 1.6f, color = Holzbraun),
            area("M-36,-14 V-74 L0,-101 L36,-74 V-14 Z", Wood),
            area("M-32,-17 V-72 L0,-95 L32,-72 V-17 Z", InsideLight),
            oval(x = 0f, y = -18f, radiusX = 31f, radiusY = 4.5f, color = Straw),
            box(x = -38f, y = -17f, width = 76f, height = 5f, color = WoodJoint),
            area("M-46,-69 L0,-104 L46,-69 L41,-62 L0,-93 L-41,-62 Z", Holzbraun),
        ),
    )
}

/** A bed of soil with lettuce and carrots at its ends and room for a hungry rabbit between them. */
internal val VegetableBed by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = -3f, radiusX = 56f, radiusY = 8f, color = Soil),
            line("M-36,-1 H36 M-28,-5 H28", width = 1.4f, color = SoilShade),
        ) + lettuce(x = -47f) + lettuce(x = 36f) + radish(x = -36f) + radish(x = 47f),
    )
}

private fun lettuce(x: Float) =
    listOf(
        oval(x = x, y = -5f, radiusX = 6.5f, radiusY = 4.5f, color = Lettuce),
        oval(x = x, y = -6.5f, radiusX = 4f, radiusY = 3f, color = LettuceHeart),
    )

private fun radish(x: Float) =
    listOf(
        line("M$x,-5 l-3.5,-7 M$x,-5 v-8.5 M$x,-5 l3.5,-7", width = 1.8f, color = RadishTop),
        oval(x = x, y = -3.5f, radiusX = 2.6f, radiusY = 2.2f, color = Radish),
    )

internal val InsideLight = Color(0xFFF5E6C3)
internal val InsideJoint = Color(0xFFE6D2A6)
private val Straw = Color(0xFFE3BC55)
private val Mud = Color(0xFF9C7F58)
private val Soil = Color(0xFF8F6E4B)
private val SoilShade = Color(0xFF7A5C3D)
private val Lettuce = Color(0xFF6F9A4B)
private val LettuceHeart = Color(0xFFA9CB73)
private val RadishTop = Color(0xFF5F8A45)
private val Radish = Color(0xFFC9577B)
