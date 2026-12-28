/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size

/** The castle: a keep with an empty top, a hill below a rainbow, a sentry box, a board, a cushion and a yard. */
internal val CastleScene by lazy { SceneDesign(wide = WideCastle.arrangement(), tall = TallCastle.arrangement()) }

/**
 * For a phone held upright: the castle and the hill behind, then the guard and the board, then the cushion and the
 * yard.
 */
private object TallCastle {
    private val castle = SceneItem(painting = GreatCastle, x = .272f, ground = .483f, size = 114f)
    private val hill = SceneItem(painting = RainbowHill, x = .778f, ground = .491f, size = 82f)
    private val sentryBox = SceneItem(painting = SentryBox, x = .233f, ground = .7f, size = 94f)
    private val board = SceneItem(painting = KeyPost, x = .767f, ground = .7f, size = 106f)
    private val cushion = SceneItem(painting = Cushion, x = .228f, ground = .931f, size = 98f)
    private val yard = SceneItem(painting = GravelYard, x = .75f, ground = .937f, size = 100f)
    private val onKeep = castle.home(width = 68f, height = 70f, floor = KEEP_TOP)
    private val onHill = hill.home(width = 92f, height = 92f, floor = RAINBOW_HILL_TOP)
    private val inBox = sentryBox.home(width = 76f, height = 84f, floor = SENTRY_FLOOR)
    private val onBoard = board.home(width = 84f, height = 64f, floor = BOARD_FOOT)
    private val onCushion = cushion.home(width = 86f, height = 66f, floor = CUSHION_TOP)
    private val inYard = yard.home(width = 108f, height = 104f, floor = YARD_MIDDLE)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 700f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInTheMiddle() + homesInFront(),
            rest = SceneSpot(x = .511f, ground = .829f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = TallPeaks,
            hill = "M-300,385H0Q240,342 500,382T1000,370H1300V1300H-300Z",
            meadow = "M-300,488H0Q250,452 550,484T1000,470H1300V1300H-300Z",
            road = "290,478,16 380,520,24 470,580,34 490,680,46 500,790,62 560,900,84 600,1100,120",
        )

    private fun secret() =
        SceneSecret(
            placeId = "castle_window",
            room = castle.hideout(x = 48f, y = -50f, size = Size(width = 48f, height = 48f)),
            clue = castle.copy(painting = LitWindow),
            found = castle.copy(painting = LitWindow),
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .917f, ground = .183f, size = 34f),
            SceneItem(painting = Fir, x = .039f, ground = .449f, size = 50f),
            SceneItem(painting = Fir, x = .56f, ground = .446f, size = 54f),
            SceneItem(painting = Fir, x = .978f, ground = .434f, size = 44f),
            castle,
            SceneItem(painting = Bush, x = .067f, ground = .503f, size = 40f),
            SceneItem(painting = Bush, x = .489f, ground = .5f, size = 38f),
            hill,
            sentryBox,
            board,
            cushion,
            yard,
            SceneItem(painting = Bush, x = .517f, ground = .614f, size = 28f),
        ) + scatter(GrassTuft, "40,550 640,560 960,720 30,800 400,985 960,560 610,985", size = 95f)

    private fun homesBehind() =
        mapOf(
            "castle_keep" to
                SceneHome(
                    drawing = onKeep,
                    sign = onKeep.below(shift = 0f, drop = 24f),
                    guide = onKeep.below(shift = -60f, drop = 140f),
                ),
            "castle_hill" to
                SceneHome(
                    drawing = onHill,
                    sign = onHill.below(shift = 0f, drop = 30f),
                    guide = onHill.below(shift = 60f, drop = 38f),
                ),
        )

    private fun homesInTheMiddle() =
        mapOf(
            "castle_guard" to
                SceneHome(
                    drawing = inBox,
                    sign = inBox.below(shift = 0f, drop = 26f),
                    guide = inBox.below(shift = -60f, drop = 40f),
                ),
            "castle_gate" to
                SceneHome(
                    drawing = onBoard,
                    sign = onBoard.below(shift = 0f, drop = 58f),
                    guide = onBoard.below(shift = 62f, drop = 70f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "castle_cushion" to
                SceneHome(
                    drawing = onCushion,
                    sign = onCushion.below(shift = 0f, drop = 80f),
                    guide = onCushion.below(shift = -60f, drop = 94f),
                ),
            "castle_yard" to
                SceneHome(
                    drawing = inYard,
                    sign = inYard.below(shift = 0f, drop = 30f),
                    guide = inYard.below(shift = 66f, drop = 46f),
                ),
        )
}

/** For a tablet or a phone on its side: the castle stands in the middle, between the hill and the guard. */
private object WideCastle {
    private val castle = SceneItem(painting = GreatCastle, x = .5f, ground = .59f, size = 122f)
    private val hill = SceneItem(painting = RainbowHill, x = .163f, ground = .595f, size = 100f)
    private val sentryBox = SceneItem(painting = SentryBox, x = .84f, ground = .55f, size = 94f)
    private val board = SceneItem(painting = KeyPost, x = .158f, ground = .915f, size = 102f)
    private val cushion = SceneItem(painting = Cushion, x = .492f, ground = .925f, size = 108f)
    private val yard = SceneItem(painting = GravelYard, x = .825f, ground = .905f, size = 112f)
    private val onKeep = castle.home(width = 66f, height = 66f, floor = KEEP_TOP)
    private val onHill = hill.home(width = 98f, height = 96f, floor = RAINBOW_HILL_TOP)
    private val inBox = sentryBox.home(width = 80f, height = 86f, floor = SENTRY_FLOOR)
    private val onBoard = board.home(width = 82f, height = 60f, floor = BOARD_FOOT)
    private val onCushion = cushion.home(width = 94f, height = 74f, floor = CUSHION_TOP)
    private val inYard = yard.home(width = 108f, height = 100f, floor = YARD_MIDDLE)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInFront(),
            rest = SceneSpot(x = .65f, ground = .725f, width = 0f, height = 0f),
            secret = secret(),
        )

    private fun land() =
        SceneLand(
            peaks = WidePeaks,
            hill = "M-300,410H0Q200,365 460,410T1000,390H1300V1300H-300Z",
            meadow = "M-300,535H0Q250,495 560,530T1000,515H1300V1300H-300Z",
            road = "400,590,20 430,660,30 520,740,42 600,820,54 640,920,70 660,1100,96",
        )

    private fun secret() =
        SceneSecret(
            placeId = "castle_window",
            room = castle.hideout(x = 48f, y = -50f, size = Size(width = 48f, height = 48f)),
            clue = castle.copy(painting = LitWindow),
            found = castle.copy(painting = LitWindow),
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .225f, ground = .24f, size = 48f),
            SceneItem(painting = Fir, x = .025f, ground = .49f, size = 58f),
            SceneItem(painting = Fir, x = .328f, ground = .515f, size = 62f),
            SceneItem(painting = Fir, x = .675f, ground = .515f, size = 60f),
            SceneItem(painting = Fir, x = .978f, ground = .5f, size = 60f),
            castle,
            SceneItem(painting = Bush, x = .375f, ground = .6f, size = 46f),
            SceneItem(painting = Bush, x = .627f, ground = .6f, size = 46f),
            hill,
            sentryBox,
            board,
            cushion,
            yard,
            SceneItem(painting = Bush, x = .312f, ground = .75f, size = 36f),
        ) + scatter(GrassTuft, "225,640 30,700 960,680 250,985 560,985 985,985 700,650", size = 100f)

    private fun homesBehind() =
        mapOf(
            "castle_keep" to
                SceneHome(
                    drawing = onKeep,
                    sign = onKeep.below(shift = 0f, drop = 24f),
                    guide = onKeep.below(shift = -88f, drop = 142f),
                ),
            "castle_hill" to
                SceneHome(
                    drawing = onHill,
                    sign = onHill.below(shift = 0f, drop = 28f),
                    guide = onHill.below(shift = -66f, drop = 30f),
                ),
            "castle_guard" to
                SceneHome(
                    drawing = inBox,
                    sign = inBox.below(shift = 0f, drop = 24f),
                    guide = inBox.below(shift = 74f, drop = 28f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "castle_gate" to
                SceneHome(
                    drawing = onBoard,
                    sign = onBoard.below(shift = 0f, drop = 50f),
                    guide = onBoard.below(shift = -72f, drop = 56f),
                ),
            "castle_cushion" to
                SceneHome(
                    drawing = onCushion,
                    sign = onCushion.below(shift = 0f, drop = 70f),
                    guide = onCushion.below(shift = -66f, drop = 80f),
                ),
            "castle_yard" to
                SceneHome(
                    drawing = inYard,
                    sign = inYard.below(shift = 0f, drop = 22f),
                    guide = inYard.below(shift = 74f, drop = 28f),
                ),
        )
}
