/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.animation.core.EaseOutBack
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlin.math.PI
import kotlin.math.sin

// The surprises with music. The village answers the player's trumpet: the windows light up, and the villagers wave. In
// the shop, the clothes dance.

/** The villagers look out of the windows and wave. */
internal fun DrawScope.drawVillagers(moment: SurpriseMoment) {
    val layout = moment.layout
    val end = 1 - moment.since(start = 6.3f, length = .4f)
    layout.arrangement.items
        .filter { it.painting in Houses }
        .forEachIndexed { house, item ->
            inUnitsOf(item, layout) {
                Windows.forEachIndexed { window, sill ->
                    val turn = house * Windows.size + window
                    val look = EaseOutBack.transform(moment.since(start = .2f + turn * .13f, length = .4f)) * end
                    val wave = sin((moment.seconds * WAVES_PER_SECOND + turn * .3f) * 2 * PI.toFloat()) * WAVE_DEGREES
                    if (look > 0) {
                        drawVillager(villager = Villagers[turn % Villagers.size], sill = sill, look = look, wave = wave)
                    }
                }
            }
        }
}

// Whoever looks out stands on the [sill] and is as large as [look] says.
private fun DrawScope.drawVillager(villager: Villager, sill: Offset, look: Float, wave: Float) =
    translate(left = sill.x, top = sill.y) {
        scale(scaleX = 1f, scaleY = look, pivot = Offset.Zero) {
            villager.body.layers.forEach { drawLayer(it) }
            rotate(degrees = wave, pivot = Shoulder) { villager.arm.layers.forEach { drawLayer(it) } }
        }
    }

/** The notes rise from the trumpet and from the houses. */
internal fun DrawScope.drawVillageMusic(moment: SurpriseMoment) {
    val layout = moment.layout
    val houses =
        layout.arrangement.items
            .filter { it.painting in Houses }
            .map { layout.point(x = it.x, y = it.ground) - Offset(x = 0f, y = it.size * layout.unit) }
    drawNotes(moment, listOfNotNull(layout.room("village_bench")?.topCenter) + houses)
}

/** The notes rise from everything that dances. */
internal fun DrawScope.drawShopMusic(moment: SurpriseMoment) {
    val rooms = moment.layout.run { arrangement.homes.keys.mapNotNull { room(it) } }
    drawNotes(moment, rooms.map { it.topCenter })
}

// One note after the other rises from one of the [sources], sways and fades.
private fun DrawScope.drawNotes(moment: SurpriseMoment, sources: List<Offset>) {
    val unit = moment.layout.unit
    repeat(NOTES) { note ->
        val rise = (moment.seconds - note * NOTE_EVERY - FIRST_NOTE) / NOTE_SECONDS
        if (rise > 0 && rise < 1) {
            val side = if (note % 2 == 0) 1 else -1
            val sway = side * (NOTE_ASIDE + NOTE_SWAY * sin(rise * 2 * PI.toFloat()))
            val place = sources[note % sources.size] + Offset(x = sway, y = NOTE_BELOW - rise * NOTE_RISE) * unit
            val alpha = minOf(a = 1f, b = rise * NOTE_FADE, c = (1 - rise) * NOTE_FADE)
            drawNote(place, size = NOTE * unit, color = Ink.copy(alpha = alpha))
        }
    }
}

// [foot] is the middle of the note's head.
private fun DrawScope.drawNote(foot: Offset, size: Float, color: Color) =
    translate(left = foot.x, top = foot.y) {
        scale(scale = size, pivot = Offset.Zero) { drawPath(NoteShape, color) }
    }

// The head, the stem and the flag of a note that is one unit high.
private val NoteShape by lazy {
    Path().apply {
        addOval(
            Rect(center = Offset.Zero, radius = .2f).run {
                Rect(Offset(x = left - .04f, y = top + .04f), Size(width = .48f, height = .34f))
            },
        )
        addRect(Rect(left = .13f, top = -.86f, right = .22f, bottom = .02f))
        moveTo(x = .13f, y = -.86f)
        quadraticTo(x1 = .3f, y1 = -.62f, x2 = .52f, y2 = -.56f)
        quadraticTo(x1 = .56f, y1 = -.36f, x2 = .44f, y2 = -.22f)
        quadraticTo(x1 = .46f, y1 = -.44f, x2 = .22f, y2 = -.52f)
        close()
    }
}

private class Villager(skin: Color, hair: Color, shirt: Color) {
    val body =
        CampaignPainting(
            listOf(
                box(x = -6.5f, y = -15f, width = 13f, height = 15f, color = Color(0xFFFFE278)),
                area("M-6.2,0 Q-6,-5.6 0,-5.6 Q6,-5.6 6.2,0 Z", shirt),
                disc(x = 0f, y = -8.6f, radius = 4.7f, color = skin),
                area("M-5,-8.4 Q-5.6,-14.4 0,-14.4 Q5.6,-14.4 5,-8.4 Q3.4,-11.4 0,-11.4 Q-3.4,-11.4 -5,-8.4 Z", hair),
                disc(x = -1.7f, y = -8.6f, radius = .7f, color = Ink),
                disc(x = 1.7f, y = -8.6f, radius = .7f, color = Ink),
                line("M-1.8,-6.7 Q0,-5.2 1.8,-6.7", width = .8f, color = Ink),
            ),
        )
    val arm =
        CampaignPainting(
            listOf(
                line("M${Shoulder.x},${Shoulder.y} L9,-9", width = 2.6f, color = shirt),
                disc(x = 10f, y = -11.4f, radius = 2.2f, color = skin),
            ),
        )
}

private val Houses by lazy { setOf(NestHouse, RedHouse, GreenHouse) }

// The sills in the units of a house. The window with the red shutters keeps its secret.
private val Windows =
    listOf(
        Offset(x = -19.5f, y = -47f),
        Offset(x = 19.5f, y = -47f),
        Offset(x = 0f, y = -79f),
        Offset(x = -26f, y = -14.5f),
    )
private val Shoulder = Offset(x = 5f, y = -2.6f)

private val Villagers by lazy {
    listOf(
        Villager(skin = Color(0xFFF2C9A0), hair = Holzbraun, shirt = Geranienrot),
        Villager(skin = Color(0xFFB07A50), hair = Color(0xFF2B1B14), shirt = Himmelblau),
        Villager(skin = Color(0xFFF7D7B5), hair = Senf, shirt = Color(0xFF6E9E57)),
        Villager(skin = Color(0xFFDDA878), hair = Color(0xFFD9D4CC), shirt = Color(0xFF8A6BB0)),
        Villager(skin = Color(0xFFF2C9A0), hair = Color(0xFFB5563C), shirt = Senf),
    )
}

private const val WAVES_PER_SECOND = 1.3f
private const val WAVE_DEGREES = 22f
private const val NOTES = 17
private const val FIRST_NOTE = .3f
private const val NOTE_EVERY = .28f
private const val NOTE_SECONDS = 2f
private const val NOTE_FADE = 5f

// In units of the scene.
private const val NOTE = 27f
private const val NOTE_ASIDE = 22f
private const val NOTE_SWAY = 9f
private const val NOTE_BELOW = 26f
private const val NOTE_RISE = 74f
