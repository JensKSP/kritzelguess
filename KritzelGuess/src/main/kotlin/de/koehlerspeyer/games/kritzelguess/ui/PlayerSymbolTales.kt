/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.graphics.Color
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Zuckerguss

// A carousel horse on its golden pole, with a pink mane and a plume; the initial sits on the forehead.
internal fun carouselHorse() =
    SymbolArt(
        layers =
            limb("M24,-2 L24,50", width = POLE, color = CrownGold) +
                listOf(
                    DoodleLayer(
                        "M17.9,14.1 C10.7,13.6 8.2,19.8 10.7,23.6 C7.5,27.2 9.2,32.9 13,33.9 C13.9,37.3 18.7,38.2 " +
                            "20.6,36 L22.7,14.5 Z M30.1,14.1 C37.3,13.6 39.8,19.8 37.3,23.6 C40.5,27.2 38.8,32.9 " +
                            "35,33.9 C34.1,37.3 29.3,38.2 27.4,36 L25.3,14.5 Z",
                        fill = ManePink,
                    ),
                    DoodleLayer(
                        "M17.2,18.1 C13.6,16 13.2,11.7 14.5,9.8 C17.9,10.5 20,13.2 20.4,16.2 Z M30.8,18.1 " +
                            "C34.5,16 34.8,11.7 33.5,9.8 C30.1,10.5 28,13.2 27.6,16.2 Z",
                        fill = Color.White,
                    ),
                    DoodleLayer(
                        "M15.6,20.2 C15.4,14.1 32.5,14.1 32.4,20.2 C32.9,25.9 31.4,29.7 31.8,34.5 C32,39.8 " +
                            "28.4,41.1 24,41.1 C19.6,41.1 16,39.8 16.2,34.5 C16.6,29.7 15.1,25.9 15.6,20.2 Z",
                        fill = Color.White,
                    ),
                ) +
                limb("M16.6,32.2 C20.2,33.9 27.8,33.9 31.4,32.2", width = BRIDLE, color = SkirtPink) +
                listOf(
                    DoodleLayer(
                        "M15.5,32.2 A1.4,1.4 0 1,0 18.4,32.2 A1.4,1.4 0 1,0 15.5,32.2 Z",
                        fill = CrownGold,
                        pen = null,
                    ),
                    DoodleLayer(
                        "M29.6,32.2 A1.4,1.4 0 1,0 32.5,32.2 A1.4,1.4 0 1,0 29.6,32.2 Z",
                        fill = CrownGold,
                        pen = null,
                    ),
                    DoodleLayer(
                        "M24,16 C17.9,15.1 16,9.4 19.4,7.3 C20.2,4 23.1,3.1 24,5.4 C24.9,3.1 27.8,4 28.6,7.3 " +
                            "C32,9.4 30.1,15.1 24,16 Z",
                        fill = PlumeBlue,
                    ),
                    DoodleLayer("M24,15.1 L24,8.8 M21,12.6 L20,9.8 M27,12.6 L28,9.8", pen = DoodlePen(THIN)),
                    DoodleLayer(
                        "M21.9,15.8 A2.1,2.1 0 1,0 26.1,15.8 A2.1,2.1 0 1,0 21.9,15.8 Z",
                        fill = CrownGold,
                        pen = DoodlePen(THIN),
                    ),
                    DoodleLayer("M19.1,29.1 L19.2,29.1 M28.9,29.1 L29,29.1", pen = DoodlePen(CHEEK)),
                    DoodleLayer("M17,27.6 L17.9,28.2 M31,27.6 L30.1,28.2", pen = DoodlePen(THIN)),
                    DoodleLayer("M21.7,36.7 L21.8,36.7 M26.2,36.7 L26.3,36.7", pen = DoodlePen(FINE)),
                    DoodleLayer("M22.5,38.6 Q24,39.6 25.5,38.6", pen = DoodlePen(THIN)),
                ),
        letterX = 24f,
        letterY = 23.4f,
        letterSize = 10f,
    )

// A lion's face in a round, shaggy mane; the initial sits on the forehead.
internal fun lion() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    path = "M32.7,24 A4.9,4.9 0 1,0 42.5,24 A4.9,4.9 0 1,0 32.7,24 Z",
                    pen = DoodlePen(MANE_OUTLINE),
                    copies = MANE_CURLS,
                ),
                DoodleLayer(
                    path = "M32.7,24 A4.9,4.9 0 1,0 42.5,24 A4.9,4.9 0 1,0 32.7,24 Z",
                    fill = ManeBrown,
                    pen = null,
                    copies = MANE_CURLS,
                ),
                DoodleLayer("M11,24.4 A13,13 0 1,0 37,24.4 A13,13 0 1,0 11,24.4 Z", fill = ManeBrown, pen = null),
                DoodleLayer(
                    "M11.2,14.6 A3.4,3.4 0 1,0 18,14.6 A3.4,3.4 0 1,0 11.2,14.6 Z",
                    fill = LionGold,
                    pen = DoodlePen(FINE),
                ),
                DoodleLayer(
                    "M30,14.6 A3.4,3.4 0 1,0 36.8,14.6 A3.4,3.4 0 1,0 30,14.6 Z",
                    fill = LionGold,
                    pen = DoodlePen(FINE),
                ),
                DoodleLayer("M12.4,25 A11.6,11.6 0 1,0 35.6,25 A11.6,11.6 0 1,0 12.4,25 Z", fill = LionGold),
                DoodleLayer(
                    "M18.4,31.6 A5.6,4 0 1,0 29.6,31.6 A5.6,4 0 1,0 18.4,31.6 Z",
                    fill = Zuckerguss,
                    pen = null,
                ),
                DoodleLayer("M18,26 L18.1,26 M29.9,26 L30,26", pen = DoodlePen(EYE)),
                DoodleLayer("M21.8,29 L26.2,29 L24,31.4 Z", fill = Ink, pen = DoodlePen(HAIR)),
                DoodleLayer(
                    "M24,31.6 C23.6,33.8 21,34.2 20,32.8 M24,31.6 C24.4,33.8 27,34.2 28,32.8",
                    pen = DoodlePen(THIN),
                ),
            ),
        letterX = 24f,
        letterY = 20f,
        letterSize = 10.5f,
    )

// A friendly green dragon with two small fangs; the initial sits on the forehead.
internal fun dragon() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer(
                    "M17.4,14.1 C13.6,12.6 12,8.8 13,5.2 C15.8,6.3 19.6,8.8 20.8,12.6 Z M30.6,14.1 C34.5,12.6 " +
                        "36,8.8 35,5.2 C32.2,6.3 28.4,8.8 27.2,12.6 Z",
                    fill = HornCream,
                ),
                DoodleLayer(
                    "M14.5,20.2 L6.5,15.8 L8.8,21.1 L6,24.9 L13.9,26.3 Z M33.5,20.2 L41.5,15.8 L39.2,21.1 " +
                        "L42,24.9 L34.1,26.3 Z",
                    fill = LeafGreen,
                    pen = DoodlePen(FINE),
                ),
                DoodleLayer("M20.6,13 L24,5.4 L27.4,13 Z", fill = SpikeOrange),
                DoodleLayer(
                    "M14.1,19.2 C14.1,11.1 33.9,11.1 33.9,19.2 C34.1,24.9 36.7,26.9 36.7,32 C36.7,37.9 " +
                        "30.6,40.1 24,40.1 C17.4,40.1 11.3,37.9 11.3,32 C11.3,26.9 13.9,24.9 14.1,19.2 Z",
                    fill = DragonGreen,
                ),
                DoodleLayer(
                    "M12.6,32 C14.5,28.4 33.5,28.4 35.4,32 C35.8,36.9 30.3,39 24,39 C17.7,39 12.2,36.9 " + "12.6,32 Z",
                    fill = DragonPale,
                    pen = null,
                ),
                DoodleLayer("M17.7,25.7 L17.8,25.7 M30.2,25.7 L30.3,25.7", pen = DoodlePen(EYE)),
                DoodleLayer("M20,31.6 L20.4,31.2 M28,31.6 L27.6,31.2", pen = DoodlePen(NOSTRIL)),
                DoodleLayer("M16.8,34.6 Q24,38.4 31.2,34.6", pen = DoodlePen(THIN)),
                DoodleLayer(
                    "M18.7,35.4 L21.1,36.2 L19.5,38.2 Z M29.3,35.4 L26.9,36.2 L28.5,38.2 Z",
                    fill = Color.White,
                    pen = DoodlePen(HAIR),
                ),
            ),
        letterX = 24f,
        letterY = 19.6f,
        letterSize = 10f,
    )

// A castle with blue roofs and a flag; the initial sits on the wall between the towers.
internal fun castle() =
    SymbolArt(
        layers =
            listOf(
                DoodleLayer("M24,4.6 L24,1.6", pen = DoodlePen(FINE)),
                DoodleLayer("M24,1.4 L29,2.8 L24,4.4 Z", fill = RibbonPink, pen = DoodlePen(THIN)),
                DoodleLayer("M19,13 L29,13 L29,24 L19,24 Z", fill = Zuckerguss),
                DoodleLayer("M17,13.8 L24,4.4 L31,13.8 Z", fill = RoofBlue),
                DoodleLayer("M12.6,22.6 L35.4,22.6 L35.4,41 L12.6,41 Z", fill = Zuckerguss),
                DoodleLayer(
                    "M7.4,19 L14.6,19 L14.6,41 L7.4,41 Z M40.6,19 L33.4,19 L33.4,41 L40.6,41 Z",
                    fill = TowerCream,
                ),
                DoodleLayer("M5.4,19.6 L11,9.4 L16.6,19.6 Z M42.6,19.6 L37,9.4 L31.4,19.6 Z", fill = RoofBlue),
                DoodleLayer("M11,24.4 L11,26.4 M37,24.4 L37,26.4 M24,17 L24,19", pen = DoodlePen(CHEEK)),
                DoodleLayer("M11,33 L11,35 M37,33 L37,35", pen = DoodlePen(CHEEK)),
            ),
        letterX = 24f,
        letterY = 32f,
        letterSize = 12f,
    )

private const val MANE_CURLS = 11
private const val HAIR = 0.8f
private const val THIN = 1f
private const val BRIDLE = 1.1f
private const val FINE = 1.3f
private const val NOSTRIL = 2f
private const val CHEEK = 2.4f
private const val EYE = 2.6f
private const val MANE_OUTLINE = 3.2f
private const val POLE = 3.4f

private val ManePink = Color(0xFFF9A8C6)
private val PlumeBlue = Color(0xFF6CC5DA)
private val ManeBrown = Color(0xFFC9722E)
private val LionGold = Color(0xFFF2C25B)
private val SpikeOrange = Color(0xFFE8743B)
private val DragonGreen = Color(0xFF8CC56B)
private val DragonPale = Color(0xFFB7DE93)
private val TowerCream = Color(0xFFF6E3C8)
private val RoofBlue = Color(0xFF3F86CF)
