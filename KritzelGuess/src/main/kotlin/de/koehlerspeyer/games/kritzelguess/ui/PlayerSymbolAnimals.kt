/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Zuckerguss

// A sitting squirrel with a big curled tail; the initial sits on its pale belly.
internal fun squirrel() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M27,41 C39,41.6 45.6,30 41,17.4 C38,9 27.6,8.6 27.6,15.4 C27.6,20 33.4,20 33,26 C32.6,31 " +
                        "27,32 26,38 Z",
                    fill = SquirrelTail,
                ),
                DoodleLayer(
                    "M10,41.4 C8,31 12.6,25 19.6,25 C26.6,25 31.2,31 29.2,41.4 C23,43 16,43 10,41.4 Z",
                    fill = SquirrelOrange,
                ),
                DoodleLayer(
                    "M13.4,41 C11.8,33.4 14.8,28.4 19.6,28.4 C24.4,28.4 27.4,33.4 25.8,41 C22,42 17,42 " + "13.4,41 Z",
                    fill = Zuckerguss,
                    pen = null,
                ),
                DoodleLayer("M13,13.4 L11.4,4.6 L18.4,9.6 Z M26.2,13.4 L27.8,4.6 L20.8,9.6 Z", fill = SquirrelTail),
                DoodleLayer("M10.6,17.4 A9,9 0 1,0 28.6,17.4 A9,9 0 1,0 10.6,17.4 Z", fill = SquirrelOrange),
                DoodleLayer("M15.8,17 L15.9,17 M23.4,17 L23.5,17", pen = DoodlePen(EYE)),
                DoodleLayer("M13.2,20.4 L13.6,20.4 M25.6,20.4 L26,20.4", pen = DoodlePen(CHEEK, SquirrelBlush)),
                DoodleLayer("M18.4,19.4 L20.8,19.4 L19.6,20.8 Z", fill = Ink, pen = DoodlePen(HAIR)),
                DoodleLayer("M17.6,22.2 Q19.6,24 21.6,22.2", pen = DoodlePen(THIN)),
            ),
        letterX = 19.6f,
        letterY = 35f,
        letterSize = 11f,
    )

// A cow dressed for the drive down from the alp, with a wreath of flowers; the initial sits on the white blaze.
internal fun cow() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M17.4,15 C13.1,14.6 10.5,11.4 11.4,7.1 C13.5,9.7 16.9,10.3 19.7,12.2 Z M30.6,15 " +
                        "C34.9,14.6 37.5,11.4 36.6,7.1 C34.5,9.7 31.1,10.3 28.3,12.2 Z",
                    fill = HornCream,
                ),
                DoodleLayer(
                    "M15.9,18.7 C11.8,15.5 7.1,16.5 5.8,19.7 C8.4,23.6 12.7,24 15.9,22.9 Z M32.1,18.7 " +
                        "C36.2,15.5 40.9,16.5 42.2,19.7 C39.6,23.6 35.3,24 32.1,22.9 Z",
                    fill = EarBrown,
                ),
                DoodleLayer(
                    "M15,18.4 C15,12.5 33,12.5 33,18.4 C33.6,24 32.1,27.8 31.9,32.5 L16.1,32.5 C15.9,27.8 " +
                        "14.4,24 15,18.4 Z",
                    fill = CowBrown,
                ),
                DoodleLayer(
                    "M19.3,14.4 C21.2,13.8 26.8,13.8 28.7,14.4 C28.9,20.2 29.3,25.9 30.6,31.9 L17.4,31.9 " +
                        "C18.7,25.9 19.1,20.2 19.3,14.4 Z",
                    fill = Color.White,
                    pen = null,
                ),
                DoodleLayer("M15,34.5 A9,5.5 0 1,0 33,34.5 A9,5.5 0 1,0 15,34.5 Z", fill = SnoutPink),
                DoodleLayer("M20.6,33.8 L20.6,34.3 M27.4,33.8 L27.4,34.3", pen = DoodlePen(NOSTRIL)),
                DoodleLayer("M21.2,37.2 Q24,38.9 26.8,37.2", pen = DoodlePen(THIN)),
                DoodleLayer("M17.4,27.4 L17.5,27.4 M30.5,27.4 L30.6,27.4", pen = DoodlePen(CHEEK)),
            ) +
                limb("M15.2,15 C18.4,11.4 29.6,11.4 32.8,15", width = WREATH_STEM, color = LeafGreen) +
                blossom(x = 15.5f, y = 14.4f, color = BlossomPink) +
                blossom(x = 21.2f, y = 11.6f, color = Color.White) +
                blossom(x = 26.8f, y = 11.6f, color = BlossomLilac) +
                blossom(x = 32.5f, y = 14.4f, color = BlossomPink),
        letterX = 24f,
        letterY = 22.5f,
        letterSize = 9.9f,
    )

// Five round petals with one outline around them all, and a yellow centre.
private fun blossom(x: Float, y: Float, color: Color): List<DoodleLayer> {
    val petals =
        shape(
            "M-1.6,-1.6 A1.6,1.6 0 1,0 1.6,-1.6 A1.6,1.6 0 1,0 -1.6,-1.6 Z M0,-0.5 A1.6,1.6 0 1,0 " +
                "3.2,-0.5 A1.6,1.6 0 1,0 0,-0.5 Z M-0.6,1.3 A1.6,1.6 0 1,0 2.6,1.3 A1.6,1.6 0 1,0 " +
                "-0.6,1.3 Z M-2.6,1.3 A1.6,1.6 0 1,0 0.6,1.3 A1.6,1.6 0 1,0 -2.6,1.3 Z M-3.2,-0.5 " +
                "A1.6,1.6 0 1,0 0,-0.5 A1.6,1.6 0 1,0 -3.2,-0.5 Z",
            x,
            y,
        )
    return listOf(
        DoodleLayer(petals, pen = DoodlePen(BLOSSOM_EDGE)),
        DoodleLayer(petals, fill = color, pen = null),
        DoodleLayer(
            shape("M-1.3,0 A1.3,1.3 0 1,0 1.3,0 A1.3,1.3 0 1,0 -1.3,0 Z", x, y),
            fill = BlossomYellow,
            pen = null,
        ),
    )
}

private fun shape(path: String, x: Float, y: Float) =
    Path().apply { addPath(PathParser().parsePathString(path).toPath(), Offset(x = x, y = y)) }

// A hedgehog from the side; the initial is written in light ink on its spines.
internal fun hedgehog() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer("M15,37.9 L18.1,37.9 M28.5,37.9 L31.7,37.9", pen = DoodlePen(FOOT)),
                DoodleLayer(
                    "M9,37 L4.4,35.9 L7.8,32.7 L3.9,30.1 L8.2,28.2 L5.3,24.5 L10.1,24.1 L8.6,19.6 L13.1,20.8 " +
                        "L13.2,16.1 L17.1,18.7 L18.8,14.3 L21.6,18.1 L24.6,14.4 L26,18.9 L30,16.4 L29.9,21.2 " +
                        "L34.5,20.1 L32.9,24.6 L37.5,25.1 L34.5,28.8 L29.4,37.5 L9.6,37.5 Z",
                    fill = SpineBrown,
                ),
                DoodleLayer(
                    "M28.5,20.9 C34.3,21.7 37.9,27.2 41.5,32.1 C42.5,34.8 39.7,37.5 35.2,37.5 L28.1,37.5 " +
                        "C30.8,33 30.8,26.7 28.5,20.9 Z",
                    fill = HedgehogFace,
                ),
                DoodleLayer(
                    "M27.2,22.6 A2.5,2.5 0 1,0 32.3,22.6 A2.5,2.5 0 1,0 27.2,22.6 Z",
                    fill = HedgehogEar,
                    pen = DoodlePen(FINE),
                ),
                DoodleLayer("M39.2,32.3 A1.9,1.9 0 1,0 43,32.3 A1.9,1.9 0 1,0 39.2,32.3 Z", fill = Ink, pen = null),
                DoodleLayer("M35,28.5 L35.1,28.5", pen = DoodlePen(CHEEK)),
                DoodleLayer("M33.4,32.5 L33.8,32.5", pen = DoodlePen(CHEEK, Blush)),
                DoodleLayer("M35.3,34.4 Q37.1,35.5 38.9,34.4", pen = DoodlePen(THIN)),
            ),
        letterX = 19.4f,
        letterY = 28.5f,
        letterSize = 11.2f,
        letterColor = Zuckerguss,
    )

// A swan with a golden crown on the water; the initial sits on its folded wing.
internal fun swan() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M4,37.9 Q7.8,35.4 11.7,37.9 Q15.4,40.3 19.2,37.9 Q23.1,35.4 26.9,37.9 Q30.6,40.3 " +
                        "34.5,37.9 Q38.2,35.4 44,37.9",
                    pen = DoodlePen(WAVE, Himmelblau),
                ),
                DoodleLayer(
                    "M6.3,20.8 C9.8,24.4 13.2,24 16.4,22.5 C22.1,19.8 29.7,20.8 33.5,25.9 C36.7,30.6 " +
                        "33.9,37.3 25.9,38.2 C14.5,39.6 6.9,32.5 6.3,20.8 Z",
                    fill = Color.White,
                ),
                DoodleLayer(
                    "M32.2,27.8 C38.2,21.1 27.4,17.9 30.6,12.2 C31.8,10.3 34.1,10.5 34.8,12",
                    pen = DoodlePen(NECK_OUTLINE),
                ),
                DoodleLayer(
                    "M31.2,29.1 C37.9,21.1 27.4,17.9 30.6,12.2 C31.8,10.3 34.1,10.5 34.8,12",
                    pen = DoodlePen(NECK, Color.White),
                ),
                DoodleLayer("M36.9,10.7 L42.6,13.9 L36.4,15.3 Z", fill = BeakOrange, pen = DoodlePen(FINE)),
                DoodleLayer("M34.1,11.7 L34.2,11.7", pen = DoodlePen(NOSTRIL)),
                DoodleLayer(
                    "M29.1,8.4 L28.4,3.5 L31,5.4 L32.9,2.5 L34.5,5.4 L37.3,4 L35.8,8.8 Z",
                    fill = CrownGold,
                    pen = DoodlePen(THIN),
                ),
            ),
        letterX = 21.4f,
        letterY = 30.3f,
        letterSize = 10.9f,
    )

// A dachshund in a felt hat with a tuft; the initial sits on the hat.
internal fun dachshund() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M15,20 C8,20 5.6,29 8.4,36.6 C13,38.4 16.4,33 16.6,26 Z M33,20 C40,20 42.4,29 39.6,36.6 " +
                        "C35,38.4 31.6,33 31.4,26 Z",
                    fill = DachshundEar,
                ),
                DoodleLayer(
                    "M14.6,21 C14.6,17 33.4,17 33.4,21 C34,28 31.6,31 30.8,35.6 C30,41.8 18,41.8 17.2,35.6 " +
                        "C16.4,31 14,28 14.6,21 Z",
                    fill = DachshundBrown,
                ),
                DoodleLayer(
                    "M24,40 C20,40 18.4,38 18.6,35 C19.4,32.4 28.6,32.4 29.4,35 C29.6,38 28,40 24,40 Z",
                    fill = DachshundTan,
                    pen = null,
                ),
                DoodleLayer("M19.2,24.6 L19.6,24.5 M28.4,24.5 L28.8,24.6", pen = DoodlePen(SPOT, DachshundTan)),
                DoodleLayer("M19.2,27.4 L19.3,27.4 M28.8,27.4 L28.9,27.4", pen = DoodlePen(EYE)),
                DoodleLayer("M21.4,33.4 A2.6,1.9 0 1,0 26.6,33.4 A2.6,1.9 0 1,0 21.4,33.4 Z", fill = Ink, pen = null),
                DoodleLayer("M24,35 L24,36.4 M21.4,36.4 Q24,38.8 26.6,36.4", pen = DoodlePen(THIN)),
                DoodleLayer(
                    "M31.4,15 C32,9.4 34.4,5.4 37.6,3.4 C38,7.4 36,12.6 33,16.4 Z",
                    fill = GamsGrey,
                    pen = DoodlePen(FINE),
                ),
                DoodleLayer("M8.6,19.4 C12,16.4 36,16.4 39.4,19.4 C36,23.4 12,23.4 8.6,19.4 Z", fill = HatGreen),
                DoodleLayer(
                    "M14.8,19 L16.8,6.8 C17.6,3.8 21.8,4 24,5.4 C26.2,4 30.4,3.8 31.2,6.8 L33.2,19 C28,20.6 " +
                        "20,20.6 14.8,19 Z",
                    fill = Felt,
                ),
                DoodleLayer(
                    "M15.3,16 C20,17.4 28,17.4 32.7,16 L33.2,19 C28,20.6 20,20.6 14.8,19 Z",
                    fill = HatBand,
                    pen = DoodlePen(FINE),
                ),
            ),
        letterX = 24f,
        letterY = 11.2f,
        letterSize = 10f,
    )

// A fawn with big ears and a bow; the initial sits on the forehead.
internal fun fawn() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M18.3,18.3 C15.7,11.3 10.4,8.3 8,9.7 C7.1,15.3 10.9,21.4 16.7,23 Z M29.7,18.3 C32.4,11.3 " +
                        "37.6,8.3 40,9.7 C40.9,15.3 37,21.4 31.3,23 Z",
                    fill = FawnEar,
                ),
                DoodleLayer(
                    "M16.5,17.9 C14.6,13.9 11.7,11.7 9.9,11.8 C9.9,15.5 12.7,19.5 16,20.9 Z M31.5,17.9 " +
                        "C33.4,13.9 36.4,11.7 38.1,11.8 C38.1,15.5 35.3,19.5 32,20.9 Z",
                    fill = SnoutPink,
                    pen = null,
                ),
                DoodleLayer(
                    "M15.7,20.5 C15.7,14.3 32.4,14.3 32.4,20.5 C33,27.5 28.9,33 27,36.7 C25.9,38.8 22.1,38.8 " +
                        "21,36.7 C19.1,33 14.9,27.5 15.7,20.5 Z",
                    fill = Fawn,
                ),
                DoodleLayer(
                    "M24,37.9 C21.9,37.9 21,35.8 20.5,33.9 C21.7,31.7 26.3,31.7 27.5,33.9 C27,35.8 26.1,37.9 " +
                        "24,37.9 Z",
                    fill = Zuckerguss,
                    pen = null,
                ),
                DoodleLayer(
                    "M17.9,22.6 L18,22.6 M30.1,22.6 L30.2,22.6 M18.9,19.5 L19,19.5 M29.1,19.5 L29.2,19.5",
                    pen = DoodlePen(SPOT, Zuckerguss),
                ),
                DoodleLayer("M19.3,28 L19.4,28 M28.6,28 L28.7,28", pen = DoodlePen(EYE)),
                DoodleLayer("M17.4,26.6 L18.3,27.1 M30.6,26.6 L29.7,27.1", pen = DoodlePen(HAIR)),
                DoodleLayer("M18,31 L18.5,31 M29.5,31 L30,31", pen = DoodlePen(NOSTRIL, Blush)),
                DoodleLayer("M22.4,34.4 A1.6,1.2 0 1,0 25.6,34.4 A1.6,1.2 0 1,0 22.4,34.4 Z", fill = Ink, pen = null),
                DoodleLayer(
                    "M24,13.7 L18.8,10.3 L18.8,17.1 Z M24,13.7 L29.2,10.3 L29.2,17.1 Z",
                    fill = RibbonPink,
                    pen = DoodlePen(THIN),
                ),
                DoodleLayer(
                    "M22.3,13.7 A1.7,1.7 0 1,0 25.7,13.7 A1.7,1.7 0 1,0 22.3,13.7 Z",
                    fill = RibbonPink,
                    pen = DoodlePen(THIN),
                ),
            ),
        letterX = 24f,
        letterY = 21.9f,
        letterSize = 9.8f,
    )

private const val HAIR = 0.8f
private const val THIN = 1f
private const val WREATH_STEM = 1.1f
private const val FINE = 1.3f
private const val SPOT = 1.7f
private const val BLOSSOM_EDGE = 2f
private const val NOSTRIL = 2f
private const val CHEEK = 2.4f
private const val EYE = 2.6f
private const val FOOT = 3.2f
private const val WAVE = 3.9f
private const val NECK = 4.1f
private const val NECK_OUTLINE = 7f

private val CowBrown = Color(0xFFC98A52)
private val SnoutPink = Color(0xFFF9C6D0)
private val BlossomPink = Color(0xFFF6A8C4)
private val BlossomLilac = Color(0xFFB99CF0)
private val BlossomYellow = Color(0xFFF3D14E)
private val FawnEar = Color(0xFFD79F64)
private val Blush = Color(0xFFF2A1A1)
private val DachshundEar = Color(0xFF6E4326)
private val DachshundBrown = Color(0xFFA9683A)
private val DachshundTan = Color(0xFFE7BC8A)
private val SquirrelTail = Color(0xFFD9713A)
private val SquirrelOrange = Color(0xFFE8894A)
private val SquirrelBlush = Color(0xFFF7B0A0)
private val SpineBrown = Color(0xFF8A5F3F)
private val HedgehogFace = Color(0xFFF6E0C2)
private val HedgehogEar = Color(0xFFE7C79A)
private val BeakOrange = Color(0xFFF0913C)
