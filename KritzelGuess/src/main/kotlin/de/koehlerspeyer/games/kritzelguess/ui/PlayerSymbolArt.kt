/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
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
import de.koehlerspeyer.games.kritzelguess.ui.theme.Zuckerguss

/**
 * A player's Bavarian symbol with their initial on it, drawn in a 48-unit box that fits inside the round avatar. Each
 * symbol leaves a calm patch for the letter: the hat's crown, the tree's canopy, the squirrel's belly and so on.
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
        // The picture does not turn around where people read from right to left, so its letter must not either.
        Box(
            Modifier.align(AbsoluteAlignment.TopLeft)
                .absoluteOffset(x = unit * art.letterX - box / 2, y = unit * art.letterY - box / 2)
                .size(box),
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

/** What makes up one symbol: its layers and where the initial goes, all in doodle units. */
internal data class SymbolArt(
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
                PlayerSymbol.TREE to tree(),
                PlayerSymbol.PRETZEL to pretzel(),
                PlayerSymbol.SQUIRREL to squirrel(),
                PlayerSymbol.HEART to heart(),
                PlayerSymbol.EDELWEISS to edelweiss(),
                PlayerSymbol.STAG to stag(),
                PlayerSymbol.CASTLE to castle(),
                PlayerSymbol.CAROUSEL_HORSE to carouselHorse(),
                PlayerSymbol.LION to lion(),
                PlayerSymbol.COW to cow(),
                PlayerSymbol.DRAGON to dragon(),
                PlayerSymbol.DIRNDL to dirndl(),
                PlayerSymbol.LEDERHOSEN to lederhosen(),
                PlayerSymbol.HEDGEHOG to hedgehog(),
                PlayerSymbol.SWAN to swan(),
                PlayerSymbol.DACHSHUND to dachshund(),
                PlayerSymbol.FAWN to fawn(),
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

// A leafy tree with a broad light canopy for the initial.
private fun tree() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer("M21,26 L27,26 L27,42 L21,42 Z", fill = EarBrown),
                DoodleLayer(
                    "M12,31 C5,30 4,21 10,18 C6,10 16,5 21,9 C26,3 36,7 35,14 " +
                        "C44,15 44,26 37,29 C32,36 23,32 21,31 C18,34 14,34 12,31 Z",
                    fill = Felt,
                ),
            ),
        letterX = 24f,
        letterY = 21f,
        letterSize = 12f,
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

// A dirndl with puffed sleeves and a bow; the initial sits on the apron.
private fun dirndl() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer("M18.2,8.4 C20,11 28,11 29.8,8.4 L30,16 L18,16 Z", fill = Color.White),
                DoodleLayer("M10.6,13.4 A4.2,4.2 0 1,0 19,13.4 A4.2,4.2 0 1,0 10.6,13.4 Z", fill = Color.White),
                DoodleLayer("M29,13.4 A4.2,4.2 0 1,0 37.4,13.4 A4.2,4.2 0 1,0 29,13.4 Z", fill = Color.White),
                DoodleLayer(
                    "M18.6,22.6 L29.4,22.6 C32,30 36,35 40,39.4 C30,43.8 18,43.8 8,39.4 C12,35 16,30 " + "18.6,22.6 Z",
                    fill = SkirtPink,
                ),
                DoodleLayer(
                    "M19.8,23 L28.2,23 C29.8,30 31.4,36 33,41 C27,42.6 21,42.6 15,41 C16.6,36 18.2,30 19.8,23 " + "Z",
                    fill = ApronPink,
                ),
                DoodleLayer(
                    "M17,9 L20.2,9 C20.4,13.4 22,15 24,15 C26,15 27.6,13.4 27.8,9 L31,9 L29.6,23 L18.4,23 Z",
                    fill = BodiceRed,
                ),
                DoodleLayer("M22.2,17 L25.8,19 M25.8,17 L22.2,19", pen = DoodlePen(THIN, Color.White)),
                DoodleLayer(
                    "M29,24.2 L25.8,22.1 L25.8,26.3 Z M29,24.2 L32.2,22.1 L32.2,26.3 Z",
                    fill = RibbonPink,
                    pen = DoodlePen(THIN),
                ),
                DoodleLayer(
                    "M28,24.2 A1,1 0 1,0 30,24.2 A1,1 0 1,0 28,24.2 Z",
                    fill = RibbonPink,
                    pen = DoodlePen(THIN),
                ),
            ),
        letterX = 24f,
        letterY = 33.8f,
        letterSize = 11.5f,
    )

// Short lederhosen with braces and a carved heart; the initial sits on the front flap.
private fun lederhosen() =
    SymbolArt(
        layers =
            limb("M17.4,6.6 L19,22 M30.6,6.6 L29,22", width = BRACE, color = AntlerBrown) +
                limb("M18.6,14 L29.4,14", width = CHEST_STRAP, color = AntlerBrown) +
                listOf(
                    DoodleLayer(
                        "M24,15.8 L22,13.8 C21.4,12.4 23.2,11.6 24,12.8 C24.8,11.6 26.6,12.4 26,13.8 Z",
                        fill = HornWhite,
                        pen = DoodlePen(HAIRLINE),
                    ),
                    DoodleLayer(
                        "M12.6,20.6 L35.4,20.6 L39.4,39.6 L26.8,41 L24,33.6 L21.2,41 L8.6,39.6 Z",
                        fill = Leather,
                    ),
                    DoodleLayer(
                        "M15.8,20.6 L32.2,20.6 L30.8,32.6 C28,34 20,34 17.2,32.6 Z",
                        fill = LeatherPale,
                        pen = DoodlePen(FINE),
                    ),
                    DoodleLayer("M9.4,37.2 L21.4,38.4 M38.6,37.2 L26.6,38.4", pen = DoodlePen(TRIM, HatGreen)),
                    DoodleLayer(
                        "M17.4,22.8 A0.5,0.5 0 1,0 18.4,22.8 A0.5,0.5 0 1,0 17.4,22.8 Z M29.6,22.8 A0.5,0.5 0 1,0 " +
                            "30.6,22.8 A0.5,0.5 0 1,0 29.6,22.8 Z",
                        pen = DoodlePen(FINE, Zuckerguss),
                    ),
                ),
        letterX = 24f,
        letterY = 27.2f,
        letterSize = 11f,
    )

private const val PETALS = 8
private const val HALF_PETAL_TURN = FULL_TURN / PETALS / 2
private const val THIN = 1f
private const val PETAL = 1.3f
private const val ICING = 1.3f
private const val SALT = 1.6f
private const val ROPE = 4.6f
private const val ROPE_OUTLINE = 7f
private const val ANTLER = 2.4f
private const val ANTLER_OUTLINE = 4.4f
private const val HAIRLINE = 0.7f
private const val FINE = 1.3f
private const val TRIM = 1.8f
private const val BRACE = 3f
private const val CHEST_STRAP = 3.4f

private val PretzelBrown = Color(0xFFB8692F)
private val CentreYellow = Color(0xFFF2E39B)
private val AntlerBrown = Color(0xFF8B5A2B)
private val ApronPink = Color(0xFFFDE3EC)
private val BodiceRed = Color(0xFFA82C5E)
private val Leather = Color(0xFFB07A45)
private val LeatherPale = Color(0xFFEBCB9C)
private val HornWhite = Color(0xFFF3F3F3)

// Shared with the other symbols.
internal val EarBrown = Color(0xFFB97B45)
internal val Felt = Color(0xFFCADBB2)
internal val Fawn = Color(0xFFE3B57F)
internal val SkirtPink = Color(0xFFD8487F)
internal val RibbonPink = Color(0xFFF48FB1)
internal val CrownGold = Color(0xFFF5CB4A)
internal val HornCream = Color(0xFFF3E6C8)
internal val LeafGreen = Color(0xFF5E9B4A)
