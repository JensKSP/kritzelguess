/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter
import kotlin.math.abs

/**
 * Player 1's loden felt hat with one pin for each earned badge at its highest level. The first pins go on the band,
 * from the middle outwards; later ones fill the crown row by row, so the hat looks dressed from the first badge on.
 */
@Composable
internal fun ProfileHat(
    standings: List<BadgeStanding>,
    modifier: Modifier = Modifier,
    isEmptyNoteShown: Boolean = true,
    hatTag: String = "profile_hat",
) {
    val earned = standings.filter { it.isEarned }
    val description = stringResource(R.string.profile_hat_description, earned.size, standings.size)
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .aspectRatio(HAT_WIDTH / HAT_HEIGHT)
                .testTag(hatTag)
                // One description for the whole hat; the pins only carry test tags.
                .semantics(mergeDescendants = true) { contentDescription = description },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                scale(scale = size.width / HAT_WIDTH, pivot = Offset.Zero) { HAT.forEach { drawLayer(it) } }
            }
            val unit = maxWidth / HAT_WIDTH
            val pin = unit * PIN_UNITS
            earned.zip(PIN_SLOTS).forEach { (standing, slot) ->
                BadgePin(
                    standing = standing,
                    size = pin,
                    modifier =
                        // The artwork is the same in both layout directions, so its pin slots are too.
                        Modifier.align(AbsoluteAlignment.TopLeft)
                            .absoluteOffset(x = unit * slot.x - pin / 2, y = unit * slot.y - pin / 2)
                            .testTag("hat_pin_${standing.badge.name.lowercase()}"),
                )
            }
        }
        if (earned.isEmpty() && isEmptyNoteShown) {
            Text(
                text = stringResource(R.string.profile_hat_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// The hat is drawn in a 200 × 132 unit box; pins are 17 units wide, 18 apart, six to a row.
private const val HAT_WIDTH = 200f
private const val HAT_HEIGHT = 132f
private const val PIN_UNITS = 17f
private const val PIN_SPACING = 18f
private const val PINS_PER_ROW = 6
private const val CENTER_X = HAT_WIDTH / 2

// Rows from the band up the crown. Within a row the middle slots fill first, alternating left and right.
private val PIN_ROWS = listOf(100f, 74f, 54f, 36f)

private val PIN_SLOTS: List<Offset> = PIN_ROWS.flatMap { y ->
    val middle = (PINS_PER_ROW - 1) / 2f
    (0 until PINS_PER_ROW).sortedWith(compareBy<Int> { abs(it - middle) }.thenBy { it }).map {
        Offset(x = CENTER_X + (it - middle) * PIN_SPACING, y = y)
    }
}

/** Height of the hat for each unit of its width. */
internal const val HAT_ASPECT = HAT_HEIGHT / HAT_WIDTH

/** The width of one pin for each unit of the hat's width. */
internal const val HAT_PIN_SHARE = PIN_UNITS / HAT_WIDTH

/**
 * Where [badge]'s pin sits on a hat [width] wide that wears [standings], from the hat's top left; null while the hat
 * does not wear it.
 */
internal fun hatPinCenter(standings: List<BadgeStanding>, badge: Badge, width: Float): Offset? {
    val index = standings.filter { it.isEarned }.indexOfFirst { it.badge == badge }
    return PIN_SLOTS.getOrNull(index)?.times(width / HAT_WIDTH)
}

private val Brim = Color(0xFF3F5831)

private val HAT: List<DoodleLayer> =
    listOf(
        // The chamois tuft stands up behind the band on the right.
        DoodleLayer("M146,98 C150,70 160,40 178,14 C184,36 174,70 160,100 Z", fill = GamsGrey),
        DoodleLayer("M152,94 L172,26 M157,96 L177,32 M163,96 L178,50", pen = DoodlePen(1f)),
        DoodleLayer("M8,110 C30,95 170,95 192,110 C178,129 22,129 8,110 Z", fill = Brim),
        DoodleLayer(
            "M34,110 L44,32 C46,16 78,12 100,22 C122,12 154,16 156,32 L166,110 C130,118 70,118 34,110 Z",
            fill = HatGreen,
        ),
        // The pinch on top of the crown.
        DoodleLayer("M70,22 C84,26 92,32 100,22 C108,32 116,26 130,22", pen = DoodlePen(1f)),
        DoodleLayer("M36.8,88 C78,94 122,94 163.2,88 L166,110 C130,118 70,118 34,110 Z", fill = HatBand),
        DoodleLayer("M37.4,90.5 C78,96.5 122,96.5 162.6,90.5", pen = DoodlePen(2f, Butter, isDotted = true)),
    )
