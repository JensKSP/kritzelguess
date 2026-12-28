/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// The surprise at the lake: a friendly monster smells the ice cream, comes up and wants a lick.

/** The monster rises out of the water, sways, sticks out its tongue and dives again. */
internal fun DrawScope.drawLakeMonster(moment: SurpriseMoment) {
    val visitor = moment.layout.arrangement.visitor ?: return
    val up = EaseInOutCubic.transform(moment.shown(from = .1f, until = 6.9f, fade = 1f))
    val lick = moment.shown(from = 1.6f, until = 5.6f, fade = .3f) * abs(sin(moment.seconds * LICKS * PI.toFloat()))
    val sway = sin(moment.seconds * SWAYS * 2 * PI.toFloat()) * SWAY_DEGREES
    inUnitsOf(visitor, moment.layout) {
        Rings.layers.forEach { drawLayer(it.copy(fill = Shallows.copy(alpha = up))) }
        // Whatever is still under water does not show.
        clipRect(left = -REACH, top = -REACH, right = REACH, bottom = 0f) {
            translate(top = (1 - up) * DEPTH) {
                Humps.layers.forEach { drawLayer(it) }
                rotate(degrees = sway, pivot = Offset.Zero) {
                    Neck.layers.forEach { drawLayer(it) }
                    scale(scaleX = 1f, scaleY = lick, pivot = Mouth) { Tongue.layers.forEach { drawLayer(it) } }
                    Head.layers.forEach { drawLayer(it) }
                }
            }
        }
    }
}

/** The monster as a whole, which says where it comes up and how large it is. */
internal val LakeMonster by lazy {
    CampaignPainting(Humps.layers + Neck.layers + Tongue.layers + Head.layers)
}

private val Humps by lazy {
    CampaignPainting(
        listOf(Offset(x = -31f, y = 15f), Offset(x = -60f, y = 11f), Offset(x = -82f, y = 7f)).flatMap { (x, radius) ->
            listOf(
                disc(x = x, y = 0f, radius = radius, color = MonsterEdge),
                disc(x = x, y = 0f, radius = radius - 1.8f, color = MonsterGreen),
            )
        },
    )
}

private val Neck by lazy {
    CampaignPainting(
        listOf(
            line(NECK, width = 19f, color = MonsterEdge),
            line(NECK, width = 15.4f, color = MonsterGreen),
            line("M5,-3 Q1.4,-24 6,-40", width = 4f, color = MonsterBelly),
        ),
    )
}

private val Head by lazy {
    CampaignPainting(
        listOf(
            area("M14,-80 q1,-9 6,-9 q4,1 2,8 Z", MonsterEdge),
            oval(x = 28f, y = -64f, radiusX = 26f, radiusY = 15f, color = MonsterEdge),
            oval(x = 28f, y = -64f, radiusX = 24.2f, radiusY = 13.2f, color = MonsterGreen),
            oval(x = 14f, y = -60f, radiusX = 8f, radiusY = 8f, color = MonsterGreen),
            disc(x = 27f, y = -71f, radius = 5.6f, color = RautenWeiss),
            disc(x = 28.8f, y = -70f, radius = 2.8f, color = Ink),
            disc(x = 48f, y = -67f, radius = 1.3f, color = MonsterEdge),
            line("M28,-57 Q38,-52.6 48,-58.6", width = 1.8f, color = Ink),
            oval(x = 21f, y = -61.6f, radiusX = 3.4f, radiusY = 2f, color = Color(0xFFE79A8C)),
        ),
    )
}

private val Tongue by lazy {
    CampaignPainting(
        listOf(
            line("M${Mouth.x},${Mouth.y} q1,9 5,16", width = 7f, color = Color(0xFFE66E78)),
            line("M41.4,-52 q.8,6 3,10", width = 1f, color = Color(0xFFC4505C)),
        ),
    )
}

private val Rings by lazy {
    CampaignPainting(
        listOf(
            oval(x = 0f, y = 0f, radiusX = 24f, radiusY = 5f, color = Shallows),
            oval(x = -31f, y = 0f, radiusX = 23f, radiusY = 4.4f, color = Shallows),
            oval(x = -70f, y = 0f, radiusX = 26f, radiusY = 3.6f, color = Shallows),
        ),
    )
}

private val Mouth = Offset(x = 40f, y = -56f)
private val MonsterGreen = Color(0xFF56A078)
private val MonsterBelly = Color(0xFFA9D6A6)
private val MonsterEdge = Color(0xFF326E55)
private const val NECK = "M0,4 Q-7,-30 4,-48 Q9,-57 20,-62"
private const val LICKS = 1.1f
private const val SWAYS = .45f
private const val SWAY_DEGREES = 4f

// In units of the monster.
private const val DEPTH = 100f
private const val REACH = 140f
