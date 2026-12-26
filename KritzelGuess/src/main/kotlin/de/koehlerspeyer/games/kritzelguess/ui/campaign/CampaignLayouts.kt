/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SideBySideWidth = 500.dp

/** Things stand side by side only where each of them keeps a useful size. */
internal fun isSideBySide(width: Dp, height: Dp) = width > height && width >= SideBySideWidth

private val SmallestPicture = 180.dp

/**
 * A picture in the height that [above] and [below] leave free. Large text can leave too little. Then the picture keeps
 * a useful size and the whole column scrolls.
 */
@Composable
internal fun PictureColumn(
    above: @Composable () -> Unit,
    below: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val viewport = constraints.maxHeight
        Layout(
            contents = listOf(above, picture, below),
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) { (tops, pictures, bottoms), constraints ->
            val gap = JourneyGap.roundToPx()
            val top = tops.map { it.measure(constraints.copy(minHeight = 0)) }
            val bottom = bottoms.map { it.measure(constraints.copy(minHeight = 0)) }
            val taken = (top + bottom).sumOf { it.height + gap }
            val size =
                Constraints.fixed(
                    width = constraints.maxWidth,
                    height = maxOf(a = viewport - taken, b = SmallestPicture.roundToPx()),
                )
            val all = top + pictures.single().measure(size) + bottom
            layout(width = constraints.maxWidth, height = taken + size.maxHeight) {
                var y = 0
                all.forEach { part ->
                    part.placeRelative(x = 0, y = y)
                    y += part.height + gap
                }
            }
        }
    }
}
