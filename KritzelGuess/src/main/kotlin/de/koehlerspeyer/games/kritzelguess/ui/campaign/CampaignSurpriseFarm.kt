/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.animation.core.EaseOutBack
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// The surprise on the farm: a warm shower, and then flowers come up all over the meadow.

/** The clouds come from both sides, it rains, and they go again. */
internal fun DrawScope.drawShower(moment: SurpriseMoment) {
    val layout = moment.layout
    val clouds = moment.shown(from = 0f, until = 4.8f, fade = 1f)
    if (clouds == 0f) return
    drawDusk(clouds * GREY_SKY)
    val rain = moment.shown(from = .8f, until = 4.2f, fade = .5f)
    val pen = 1.6f * layout.unit
    Drops.forEach { drop ->
        val fall = (drop.y + moment.seconds * drop.speed) % 1f
        val end = layout.point(x = drop.x, y = RAIN_FROM + fall * (1 - RAIN_FROM))
        val start = end + Offset(x = 3.4f, y = -13f) * layout.unit
        drawLine(
            color = Rain.copy(alpha = rain * RAIN_ALPHA),
            start = start,
            end = end,
            strokeWidth = pen,
            cap = StrokeCap.Round,
        )
    }
    RainClouds.forEach { cloud ->
        val away = (1 - clouds) * if (cloud.x < .5f) -1 else 1
        paint(RainCloud, ground = layout.point(x = cloud.x + away, y = cloud.y), size = CLOUD * layout.unit)
    }
}

/** The flowers come up where the grass grows, so none of them stands in a house. */
internal fun DrawScope.drawFlowers(moment: SurpriseMoment) {
    val layout = moment.layout
    val end = 1 - moment.since(start = 6.4f, length = .6f)
    layout.arrangement.items
        .filter { it.painting === GrassTuft }
        .forEachIndexed { index, tuft ->
            val ground = layout.point(x = tuft.x, y = tuft.ground)
            Bunch.forEachIndexed { stem, place ->
                val turn = index * Bunch.size + stem
                val grown =
                    EaseOutBack.transform(moment.since(start = 2.2f + turn * 5 % TURNS * .16f, length = .7f)) * end
                if (grown > 0) {
                    val flower = MeadowFlowers[turn % MeadowFlowers.size]
                    paint(flower, ground = ground + place * layout.unit, size = FLOWER * grown * layout.unit)
                }
            }
        }
}

/** A drop begins at [y] of its way down and takes 1 / [speed] seconds for all of it. */
private data class Drop(val x: Float, val y: Float, val speed: Float)

private val Drops =
    Random(seed = 4).run { List(DROPS) { Drop(x = nextFloat(), y = nextFloat(), speed = 1.1f + nextFloat() * .5f) } }

private val RainClouds = listOf(Offset(x = .47f, y = .165f), Offset(x = .17f, y = .2f), Offset(x = .79f, y = .19f))

private val RainCloud by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 50f, radiusY = 19f, color = CloudGrey),
            disc(x = -22f, y = -13f, radius = 21f, color = CloudGrey),
            disc(x = 13f, y = -19f, radius = 27f, color = CloudGrey),
        ),
    )
}

private val Bunch = listOf(Offset(x = 1f, y = 1f), Offset(x = 14f, y = 6f), Offset(x = -13f, y = 4f))

private val MeadowFlowers by lazy {
    listOf(Color(0xFFE64650), Color(0xFFF596BE), RautenWeiss, Color(0xFF5A82DC), Color(0xFFFAAA3C)).map { blossom ->
        val petals =
            List(PETALS) { petal ->
                val angle = 2 * PI.toFloat() * petal / PETALS
                disc(x = 17f * sin(angle), y = -74f - 17f * cos(angle), radius = 13f, color = blossom)
            }
        val stem = listOf(line("M0,0 Q4,-34 0,-66 M1,-14 q12,-4 16,-16", width = 6f, color = Color(0xFF5A9646)))
        CampaignPainting(stem + petals + disc(x = 0f, y = -74f, radius = 9.5f, color = Senf))
    }
}

private val CloudGrey = Color(0xFF8A96AF)
private val Rain = Color(0xFF5F97CC)
private const val GREY_SKY = .14f
private const val RAIN_FROM = .17f
private const val RAIN_ALPHA = .85f
private const val DROPS = 110
private const val PETALS = 5
private const val TURNS = 13

// In units of the scene.
private const val CLOUD = 112f
private const val FLOWER = 30f
