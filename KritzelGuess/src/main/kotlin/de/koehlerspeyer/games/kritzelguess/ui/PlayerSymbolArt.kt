/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lebkuchen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.Zuckerguss

/**
 * A player's Bavarian symbol with their initial on it, drawn in a 48-unit box that fits inside the round avatar. Each
 * symbol leaves a light patch for the letter: the hat's crown, the tap's valve, the mug's glass and so on.
 */
@Composable
internal fun PlayerSymbolArt(symbol: PlayerSymbol, initial: String, size: Dp, modifier: Modifier = Modifier) {
    val art = SymbolArt.forSymbol(symbol)
    Box(modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            scale(scale = this.size.minDimension / DOODLE_UNITS, pivot = Offset.Zero) {
                art.layers.forEach { drawLayer(it) }
            }
        }
        val unit = size / DOODLE_UNITS
        val box = unit * art.letterSize
        val fontSize = with(LocalDensity.current) { box.toSp() }
        Box(
            Modifier.offset(x = unit * art.letterX - box / 2, y = unit * art.letterY - box / 2).size(box),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                // A wide letter such as W may spill over the patch rather than shrink or wrap.
                modifier = Modifier.wrapContentSize(unbounded = true),
                color = art.letterColor,
                maxLines = 1,
                softWrap = false,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontSize = fontSize,
                        lineHeight = fontSize,
                        fontWeight = FontWeight.Bold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle =
                            LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both,
                            ),
                    ),
            )
        }
    }
}

private data class SymbolArt(
    val layers: List<DoodleLayer>,
    val letterX: Float,
    val letterY: Float,
    val letterSize: Float,
    val letterColor: Color = Ink,
) {
    companion object {
        private val all by lazy {
            mapOf(
                PlayerSymbol.HAT to hat(),
                PlayerSymbol.TAP to tap(),
                PlayerSymbol.PRETZEL to pretzel(),
                PlayerSymbol.MUG to mug(),
                PlayerSymbol.HEART to heart(),
                PlayerSymbol.EDELWEISS to edelweiss(),
                PlayerSymbol.STAG to stag(),
                PlayerSymbol.MAYPOLE to maypole(),
            )
        }

        fun forSymbol(symbol: PlayerSymbol): SymbolArt = all.getValue(symbol)
    }
}

// A green felt hat with a dark band and a Gamsbart tuft; the initial sits on the crown.
private fun hat() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer("M32.6,26 C33.4,19.4 36,13.4 39.4,10.6 C40,15.2 38,21.6 34.4,26.6 Z", fill = GamsGrey),
                DoodleLayer("M34,24.4 L38.4,13.6 M35.6,24.8 L39,16", pen = DoodlePen(THIN)),
                DoodleLayer("M7,31 C10,27.2 38,27.2 41,31 C38,35.6 10,35.6 7,31 Z", fill = HatGreen),
                DoodleLayer(
                    "M13.2,30.4 L15.6,15.2 C16.2,11.4 21.5,11.6 24,13.4 C26.5,11.6 31.8,11.4 32.4,15.2 " +
                        "L34.8,30.4 C28,32 20,32 13.2,30.4 Z",
                    fill = Felt,
                ),
                DoodleLayer(
                    "M14.1,25 C20.5,26.2 27.5,26.2 33.9,25 L34.8,30.4 C28,32 20,32 13.2,30.4 Z",
                    fill = HatBand,
                ),
            ),
        letterX = 24f,
        letterY = 20f,
        letterSize = 10.5f,
    )

// A brass beer tap on a wall plate with a black lever; the initial sits on the round valve.
private fun tap() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer("M6.5,21.5 L11,21.5 L11,30.5 L6.5,30.5 Z", fill = Brass),
                DoodleLayer("M11,23.6 L14.4,23.6 L14.4,28.4 L11,28.4 Z", fill = Brass),
                DoodleLayer(
                    "M28,22.6 L35.4,22.6 C37.8,22.6 38.6,24 38.6,26 L38.6,35.6 L34.6,35.6 L34.6,27.6 L28,27.6 Z",
                    fill = Brass,
                ),
                DoodleLayer("M34,35.6 L39.2,35.6 L39.2,37.6 L34,37.6 Z", fill = Brass),
                DoodleLayer("M19.2,15.2 L20,6.8 C20.2,5.2 22.8,5.2 23,6.8 L23.8,15.2 Z", fill = Coal),
                DoodleLayer("M12.9,25.5 A8.6,8.6 0 1,0 30.1,25.5 A8.6,8.6 0 1,0 12.9,25.5 Z", fill = BrassLight),
                DoodleLayer("M18.2,15 L24.8,15 L24.8,17.8 L18.2,17.8 Z", fill = Brass),
            ),
        letterX = 21.5f,
        letterY = 25.5f,
        letterSize = 11.5f,
    )

// A salted pretzel drawn as one rope with the arms crossed high; the initial sits in the big lower opening.
private fun pretzel(): SymbolArt {
    val rope =
        "M35.4,31.4 C32.4,25.8 28,20.8 22.8,16.4 C18.4,12.6 11.8,11.2 9.4,15.6 C7.4,19.4 7.6,25.8 10.4,30.4 " +
            "C13.2,35.6 18.6,39.4 24,39.4 C29.4,39.4 34.8,35.6 37.6,30.4 C40.4,25.8 40.6,19.4 38.6,15.6 " +
            "C36.2,11.2 29.6,12.6 25.2,16.4 C20,20.8 15.6,25.8 12.6,31.4"
    return SymbolArt(
        layers =
            listOf(
                DoodleLayer(rope, pen = DoodlePen(ROPE_OUTLINE)),
                DoodleLayer(rope, pen = DoodlePen(ROPE, PretzelBrown)),
                DoodleLayer(
                    "M15.3,13 L15.4,13 M32.6,13 L32.7,13 M8.7,22.6 L8.8,22.6 M39.2,22.6 L39.3,22.6 " +
                        "M18.6,38.4 L18.7,38.4 M29.3,38.4 L29.4,38.4",
                    pen = DoodlePen(SALT, Color.White),
                ),
            ),
        letterX = 24f,
        letterY = 30.2f,
        letterSize = 9.5f,
    )
}

// A litre stein with a foam crown; the initial sits on the beer.
private fun mug() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(MUG_HANDLE, pen = DoodlePen(HANDLE_OUTLINE)),
                DoodleLayer(MUG_HANDLE, pen = DoodlePen(HANDLE, MugGlass)),
                DoodleLayer(
                    "M12.4,16.6 L30.6,16.6 L30.6,37.6 C30.6,39.4 29.6,40.2 27.8,40.2 L15.2,40.2 " +
                        "C13.4,40.2 12.4,39.4 12.4,37.6 Z",
                    fill = BeerLight,
                ),
                DoodleLayer("M15.2,22 L15.2,36.4 M27.8,22 L27.8,36.4", pen = DoodlePen(THIN, Color.White)),
                DoodleLayer(
                    "M11,18.4 C9.6,14 13.4,11 16.4,12.6 C17.6,9 23.4,8.4 25,11.8 C27.6,9.4 33.2,10.6 32.6,14.6 " +
                        "C35,15.4 34.4,19.2 31.8,19.2 L12.4,19.2 C11.6,19.2 11.1,18.9 11,18.4 Z",
                    fill = Color.White,
                ),
            ),
        letterX = 21.5f,
        letterY = 29.4f,
        letterSize = 11.5f,
    )

// A fairground gingerbread heart with dotted icing and a red bow; the initial is piped in icing.
private fun heart() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M24,39.6 C14.4,33 7,26.4 7.4,18.4 C7.8,12.6 12.8,9.8 17,10.6 C20.4,11.2 22.8,13.6 24,15.8 " +
                        "C25.2,13.6 27.6,11.2 31,10.6 C35.2,9.8 40.2,12.6 40.6,18.4 C41,26.4 33.6,33 24,39.6 Z",
                    fill = Lebkuchen,
                ),
                DoodleLayer(
                    "M24,35.2 C16.4,29.8 10.8,24.8 11.2,18.8 C11.5,14.8 14.8,13 17.6,13.6 C20.2,14.1 22.6,16.6 " +
                        "24,19.2 C25.4,16.6 27.8,14.1 30.4,13.6 C33.2,13 36.5,14.8 36.8,18.8 " +
                        "C37.2,24.8 31.6,29.8 24,35.2 Z",
                    pen = DoodlePen(ICING, Zuckerguss, isDotted = true),
                ),
                DoodleLayer(
                    "M24,12.4 L20.6,9.6 L20.4,14.4 Z M24,12.4 L27.4,9.6 L27.6,14.4 Z",
                    fill = BowRed,
                    pen = DoodlePen(THIN),
                ),
                DoodleLayer(
                    "M22.9,12.4 A1.1,1.1 0 1,0 25.1,12.4 A1.1,1.1 0 1,0 22.9,12.4 Z",
                    fill = BowRed,
                    pen = DoodlePen(THIN),
                ),
            ),
        letterX = 24f,
        letterY = 24.2f,
        letterSize = 11f,
        letterColor = Zuckerguss,
    )

// A woolly edelweiss star: eight long petals over eight short ones; the initial sits in the yellow heart.
private fun edelweiss() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    path = "M24,21 C22.2,18 22.6,13.2 24,10 C25.4,13.2 25.8,18 24,21 Z",
                    fill = Color.White,
                    pen = DoodlePen(PETAL),
                    copies = PETALS,
                    turn = HALF_PETAL_TURN,
                ),
                DoodleLayer(
                    path = "M24,21 C21,17.2 21.6,10.4 24,5.6 C26.4,10.4 27,17.2 24,21 Z",
                    fill = Color.White,
                    pen = DoodlePen(PETAL),
                    copies = PETALS,
                ),
                DoodleLayer("M16.6,24 A7.4,7.4 0 1,0 31.4,24 A7.4,7.4 0 1,0 16.6,24 Z", fill = CentreYellow),
            ),
        letterX = 24f,
        letterY = 24f,
        letterSize = 10f,
    )

// A stag's head with branching antlers; the initial sits on the forehead.
private fun stag(): SymbolArt {
    val antlers =
        "M20,18 C17.6,14.8 15,11.8 13,8.4 M15.8,13 C13.8,13.2 11.8,12.6 10.2,11.4 " +
            "M14.4,10.6 C15.2,9.2 15.8,7.8 16,6.4 M28,18 C30.4,14.8 33,11.8 35,8.4 " +
            "M32.2,13 C34.2,13.2 36.2,12.6 37.8,11.4 M33.6,10.6 C32.8,9.2 32.2,7.8 32,6.4"
    return SymbolArt(
        layers =
            listOf(
                DoodleLayer(antlers, pen = DoodlePen(ANTLER_OUTLINE)),
                DoodleLayer(antlers, pen = DoodlePen(ANTLER, AntlerBrown)),
                DoodleLayer("M17.4,20.6 C14,16.6 9.2,16.4 7.2,18.8 C9.4,22.2 14,23.2 17.2,22.8 Z", fill = EarBrown),
                DoodleLayer("M30.6,20.6 C34,16.6 38.8,16.4 40.8,18.8 C38.6,22.2 34,23.2 30.8,22.8 Z", fill = EarBrown),
                DoodleLayer(
                    "M16.2,19.2 C16.4,15.8 31.6,15.8 31.8,19.2 C32.6,27.4 29.2,35.4 26.2,39.6 C25.2,41 22.8,41 " +
                        "21.8,39.6 C18.8,35.4 15.4,27.4 16.2,19.2 Z",
                    fill = Fawn,
                ),
                DoodleLayer("M21.8,37.4 A2.2,1.6 0 1,0 26.2,37.4 A2.2,1.6 0 1,0 21.8,37.4 Z", fill = Ink, pen = null),
            ),
        letterX = 24f,
        letterY = 25.6f,
        letterSize = 10.5f,
    )
}

// A white-blue maypole with a wreath, a little tree on top and a guild sign; the initial sits on the sign.
private fun maypole(): SymbolArt {
    val pole = "M22,8.6 L26,8.6 L26,42.4 L22,42.4 Z"
    val wreath = "M15.4,14 A8.6,2.6 0 1,0 32.6,14 A8.6,2.6 0 1,0 15.4,14 Z"
    return SymbolArt(
        layers =
            listOf(
                DoodleLayer(pole, fill = Color.White, pen = null),
                DoodleLayer(
                    "M22,13 L26,10 L26,12 L22,15 Z M22,18 L26,15 L26,17 L22,20 Z M22,23 L26,20 L26,22 L22,25 Z " +
                        "M22,28 L26,25 L26,27 L22,30 Z M22,33 L26,30 L26,32 L22,35 Z M22,38 L26,35 L26,37 L22,40 Z",
                    fill = Himmelblau,
                    pen = null,
                ),
                DoodleLayer(pole),
                DoodleLayer("M24,4.6 L27.2,9.2 L20.8,9.2 Z", fill = PineGreen),
                DoodleLayer(wreath, pen = DoodlePen(WREATH_OUTLINE)),
                DoodleLayer(wreath, pen = DoodlePen(WREATH, PineGreen)),
                DoodleLayer("M14.6,35.6 L33.4,35.6", pen = DoodlePen(THIN)),
                DoodleLayer(
                    "M14.4,35.6 L18.6,35.6 L18.6,39 L14.4,39 Z M29.4,35.6 L33.6,35.6 L33.6,39 L29.4,39 Z",
                    fill = Color.White,
                ),
                DoodleLayer("M13.8,20.6 L34.2,20.6 L34.2,31.4 L13.8,31.4 Z", fill = Paper),
            ),
        letterX = 24f,
        letterY = 26f,
        letterSize = 10f,
    )
}

private const val MUG_HANDLE =
    "M30.6,20.6 L35.2,20.6 C37.8,20.6 38.4,21.6 38.4,24 L38.4,31.2 C38.4,33.6 37.8,34.6 35.2,34.6 L30.6,34.6"

private const val PETALS = 8
private const val HALF_PETAL_TURN = FULL_TURN / PETALS / 2
private const val THIN = 1f
private const val PETAL = 1.3f
private const val ICING = 1.3f
private const val SALT = 1.6f
private const val ROPE = 4.6f
private const val ROPE_OUTLINE = 7f
private const val HANDLE = 3f
private const val HANDLE_OUTLINE = 5.2f
private const val ANTLER = 2.4f
private const val ANTLER_OUTLINE = 4.4f
private const val WREATH = 1.8f
private const val WREATH_OUTLINE = 3.4f

private val Brass = Color(0xFFE0AE3A)
private val EarBrown = Color(0xFFB97B45)
private val PineGreen = Color(0xFF4E8B3A)
private val Felt = Color(0xFFCADBB2)
private val BrassLight = Color(0xFFF6DC8F)
private val PretzelBrown = Color(0xFFB8692F)
private val MugGlass = Color(0xFFF2C14E)
private val BeerLight = Color(0xFFFBE08C)
private val CentreYellow = Color(0xFFF2E39B)
private val AntlerBrown = Color(0xFF8B5A2B)
private val Fawn = Color(0xFFE3B57F)
private val Himmelblau = de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
