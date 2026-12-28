/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Size
import de.koehlerspeyer.games.kritzelguess.drawing.InkAnchor

/** The lake: a wide sky, open water, reeds, a rock, the beach and a stand for ice cream. */
internal val LakeScene by lazy { SceneDesign(wide = WideLake.arrangement(), tall = TallLake.arrangement()) }

/** For a phone held upright: the sky, the water and the reeds, and the beach in front. */
private object TallLake {
    private val buoy = SceneItem(painting = Buoy, x = .467f, ground = .531f, size = 46f)
    private val ripples = SceneItem(painting = Ripples, x = .767f, ground = .537f, size = 96f)
    private val reeds = SceneItem(painting = ReedBay, x = .244f, ground = .697f, size = 96f)
    private val rock = SceneItem(painting = FlatRock, x = .778f, ground = .714f, size = 96f)
    private val stand = SceneItem(painting = IceStand, x = .783f, ground = .943f, size = 95f)
    private val inSky = SceneSpot(x = .233f, ground = .374f, width = 100f, height = 100f, anchor = InkAnchor.Center)
    private val onWater = ripples.home(width = 108f, height = 88f, floor = WATERLINE)
    private val inReeds = reeds.home(width = 86f, height = 70f, floor = WATERLINE)
    private val onRock = rock.home(width = 96f, height = 72f, floor = ROCK_TOP)
    private val onBeach = SceneSpot(x = .233f, ground = .914f, width = 100f, height = 88f)
    private val atStand = stand.home(width = 68f, height = 62f, floor = ICE_COUNTER)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 360f, height = 700f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInTheMiddle() + homesInFront(),
            rest = SceneSpot(x = .494f, ground = .834f, width = 0f, height = 0f),
            secret = secret(),
            visitor = SceneItem(painting = LakeMonster, x = .52f, ground = .735f, size = 100f),
        )

    private fun land() =
        SceneLand(
            peaks = TallPeaks,
            hill = "M-300,415H0Q240,392 500,414T1000,404H1300V1300H-300Z",
            meadow = "M-300,452H0Q240,446 500,452T1000,448H1300V1300H-300Z",
        )

    private fun secret() =
        SceneSecret(
            placeId = "lake_buoy",
            room = buoy.hideout(x = 0f, y = -10f, size = Size(width = 48f, height = 48f)),
            clue = buoy,
            found = buoy,
            isBobbing = true,
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .72f, ground = .2f, size = 52f),
            SceneItem(painting = Fir, x = .417f, ground = .454f, size = 46f),
            SceneItem(painting = Fir, x = .506f, ground = .446f, size = 38f),
            SceneItem(painting = Fir, x = .972f, ground = .454f, size = 50f),
            SceneItem(painting = Lake, x = .5f, ground = .463f, size = 100f),
            SceneItem(painting = LakeShore, x = .5f, ground = .743f, size = 100f),
            ripples,
            reeds,
            rock,
            stand,
            SceneItem(painting = SandToys, x = .094f, ground = .789f, size = 44f),
        ) + scatter(GrassTuft, "30,985 420,985 640,985 960,985", size = 80f)

    private fun homesBehind() =
        mapOf(
            "lake_sky" to
                SceneHome(
                    drawing = inSky,
                    sign = inSky.below(shift = 0f, drop = 24f),
                    guide = inSky.below(shift = 96f, drop = 57f),
                ),
            "lake_water" to
                SceneHome(
                    drawing = onWater,
                    sign = onWater.below(shift = 0f, drop = 26f),
                    guide = onWater.below(shift = 58f, drop = 40f),
                ),
        )

    private fun homesInTheMiddle() =
        mapOf(
            "lake_reeds" to
                SceneHome(
                    drawing = inReeds,
                    sign = inReeds.below(shift = 0f, drop = 26f),
                    guide = inReeds.below(shift = -62f, drop = 42f),
                ),
            "lake_rock" to
                SceneHome(
                    drawing = onRock,
                    sign = onRock.below(shift = 0f, drop = 34f),
                    guide = onRock.below(shift = 60f, drop = 46f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "lake_beach" to
                SceneHome(
                    drawing = onBeach,
                    sign = onBeach.below(shift = 0f, drop = 28f),
                    guide = onBeach.below(shift = -62f, drop = 44f),
                ),
            "lake_ice_stand" to
                SceneHome(
                    drawing = atStand,
                    sign = atStand.below(shift = 0f, drop = 50f),
                    guide = atStand.below(shift = 56f, drop = 66f),
                ),
        )
}

/** For a tablet or a phone on its side: everything that swims is behind the beach. */
private object WideLake {
    private val buoy = SceneItem(painting = Buoy, x = .3f, ground = .62f, size = 44f)
    private val ripples = SceneItem(painting = Ripples, x = .51f, ground = .62f, size = 108f)
    private val reeds = SceneItem(painting = ReedBay, x = .845f, ground = .645f, size = 108f)
    private val rock = SceneItem(painting = FlatRock, x = .163f, ground = .67f, size = 104f)
    private val stand = SceneItem(painting = IceStand, x = .67f, ground = .925f, size = 102f)
    private val inSky = SceneSpot(x = .328f, ground = .36f, width = 104f, height = 96f, anchor = InkAnchor.Center)
    private val onWater = ripples.home(width = 120f, height = 104f, floor = WATERLINE)
    private val inReeds = reeds.home(width = 92f, height = 76f, floor = WATERLINE)
    private val onRock = rock.home(width = 104f, height = 84f, floor = ROCK_TOP)
    private val onBeach = SceneSpot(x = .352f, ground = .905f, width = 104f, height = 88f)
    private val atStand = stand.home(width = 72f, height = 64f, floor = ICE_COUNTER)

    fun arrangement() =
        SceneArrangement(
            design = Size(width = 800f, height = 400f),
            land = land(),
            items = items(),
            homes = homesBehind() + homesInFront(),
            rest = SceneSpot(x = .575f, ground = .85f, width = 0f, height = 0f),
            secret = secret(),
            visitor = SceneItem(painting = LakeMonster, x = .72f, ground = .7f, size = 96f, isMirrored = true),
        )

    private fun land() =
        SceneLand(
            peaks = WidePeaks,
            hill = "M-300,460H0Q200,428 460,456T1000,444H1300V1300H-300Z",
            meadow = "M-300,500H0Q250,492 560,500T1000,494H1300V1300H-300Z",
        )

    private fun secret() =
        SceneSecret(
            placeId = "lake_buoy",
            room = buoy.hideout(x = 0f, y = -10f, size = Size(width = 48f, height = 48f)),
            clue = buoy,
            found = buoy,
            isBobbing = true,
        )

    private fun items() =
        listOf(
            SceneItem(painting = Cloud, x = .68f, ground = .24f, size = 56f),
            SceneItem(painting = Fir, x = .278f, ground = .5f, size = 46f),
            SceneItem(painting = Fir, x = .315f, ground = .49f, size = 38f),
            SceneItem(painting = Fir, x = .022f, ground = .5f, size = 52f),
            SceneItem(painting = Fir, x = .7f, ground = .5f, size = 48f),
            SceneItem(painting = Fir, x = .978f, ground = .5f, size = 54f),
            SceneItem(painting = Lake, x = .5f, ground = .51f, size = 100f),
            SceneItem(painting = LakeShore, x = .5f, ground = .72f, size = 100f),
            ripples,
            reeds,
            rock,
            stand,
            SceneItem(painting = SandToys, x = .935f, ground = .89f, size = 72f),
            SceneItem(painting = SandToys, x = .075f, ground = .875f, size = 54f),
        ) + scatter(GrassTuft, "30,985 200,985 440,985 720,985 960,985", size = 90f)

    private fun homesBehind() =
        mapOf(
            "lake_sky" to
                SceneHome(
                    drawing = inSky,
                    sign = inSky.below(shift = 0f, drop = 24f),
                    guide = inSky.below(shift = 62f, drop = 56f),
                ),
            "lake_water" to
                SceneHome(
                    drawing = onWater,
                    sign = onWater.below(shift = 0f, drop = 26f),
                    guide = onWater.below(shift = 70f, drop = 34f),
                ),
            "lake_reeds" to
                SceneHome(
                    drawing = inReeds,
                    sign = inReeds.below(shift = 0f, drop = 26f),
                    guide = inReeds.below(shift = -72f, drop = 34f),
                ),
            "lake_rock" to
                SceneHome(
                    drawing = onRock,
                    sign = onRock.below(shift = 0f, drop = 36f),
                    guide = onRock.below(shift = 70f, drop = 40f),
                ),
        )

    private fun homesInFront() =
        mapOf(
            "lake_beach" to
                SceneHome(
                    drawing = onBeach,
                    sign = onBeach.below(shift = 0f, drop = 20f),
                    guide = onBeach.below(shift = -70f, drop = 26f),
                ),
            "lake_ice_stand" to
                SceneHome(
                    drawing = atStand,
                    sign = atStand.below(shift = 0f, drop = 42f),
                    guide = atStand.below(shift = -72f, drop = 52f),
                ),
        )
}
