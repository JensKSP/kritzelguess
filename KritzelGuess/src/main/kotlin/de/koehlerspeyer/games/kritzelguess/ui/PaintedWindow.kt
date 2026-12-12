/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.Freskosalbei
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private val WindowSize = 92.dp
private val WindowTop = 28.dp
private val ShutterWidth = 32.dp
private val BoxHeight = 16.dp
private val BandHeight = 144.dp
private const val SLATS = 6
private const val GERANIUMS = 6

/**
 * A fresco panel from an Upper Bavarian house front around a dialog's icon: green shutters, an ochre scroll and a box
 * of geraniums. The panel is a picture, so it keeps its colours in both themes.
 */
@Composable
internal fun PaintedWindow(modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().height(BandHeight), contentAlignment = Alignment.TopCenter) {
        Canvas(Modifier.matchParentSize()) { drawFresco() }
        Box(Modifier.padding(top = WindowTop).size(WindowSize), contentAlignment = Alignment.Center) { icon() }
    }
}

private fun DrawScope.drawFresco() {
    val line = Stroke(width = 2.dp.toPx())
    val corner = CornerRadius(14.dp.toPx())
    drawRoundRect(color = Freskosalbei, cornerRadius = corner)
    drawRoundRect(color = Ink, cornerRadius = corner, style = line)
    val side = WindowSize.toPx()
    val window =
        Rect(
            offset = Offset(x = (size.width - side) / 2, y = WindowTop.toPx()),
            size = Size(width = side, height = side),
        )
    drawScroll(window)
    drawShutter(window = window, isLeft = true)
    drawShutter(window = window, isLeft = false)
    val pane = CornerRadius(6.dp.toPx())
    drawRoundRect(color = Color.White, topLeft = window.topLeft, size = window.size, cornerRadius = pane)
    drawRoundRect(color = Ink, topLeft = window.topLeft, size = window.size, cornerRadius = pane, style = line)
    drawFlowerBox(window)
}

// The ochre scroll arches over the window, with curls at its ends and a red rosette at its crown.
private fun DrawScope.drawScroll(window: Rect) {
    val reach = 6.dp.toPx()
    val foot = window.top - 2.dp.toPx()
    val arch =
        Path().apply {
            moveTo(x = window.left - reach, y = foot)
            quadraticTo(x1 = window.center.x, y1 = window.top - 34.dp.toPx(), x2 = window.right + reach, y2 = foot)
        }
    drawPath(arch, Senf, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
    val curl = 5.dp.toPx()
    listOf(window.left - 2 * reach, window.right + 2 * reach).forEach { x ->
        drawCircle(color = Senf, radius = curl, center = Offset(x = x, y = window.top), style = Stroke(3.dp.toPx()))
    }
    val rosette = Offset(x = window.center.x, y = window.top - 19.dp.toPx())
    drawCircle(color = Geranienrot, radius = curl, center = rosette)
    drawCircle(color = Ink, radius = curl, center = rosette, style = Stroke(2.dp.toPx()))
}

private fun DrawScope.drawShutter(window: Rect, isLeft: Boolean) {
    val hinge = if (isLeft) window.left else window.right
    val outer = hinge + ShutterWidth.toPx() * if (isLeft) -1 else 1
    val flare = 6.dp.toPx()
    val shutter =
        polygon(
            listOf(
                Offset(x = hinge, y = window.top),
                Offset(x = outer, y = window.top - flare),
                Offset(x = outer, y = window.bottom + flare),
                Offset(x = hinge, y = window.bottom),
            ),
        )
    drawPath(shutter, Lodengruen)
    drawPath(shutter, Ink, style = Stroke(width = 2.dp.toPx()))
    val inset = 5.dp.toPx() * if (isLeft) 1 else -1
    repeat(SLATS) { slat ->
        val y = window.top + window.height * (slat + 1) / (SLATS + 1)
        drawLine(
            color = Ink,
            start = Offset(x = outer + inset, y = y),
            end = Offset(x = hinge - inset, y = y),
            strokeWidth = 1.5.dp.toPx(),
        )
    }
}

private fun DrawScope.drawFlowerBox(window: Rect) {
    val overhang = 12.dp.toPx()
    val box =
        Rect(
            offset = Offset(x = window.left - overhang, y = window.bottom - 4.dp.toPx()),
            size = Size(width = window.width + 2 * overhang, height = BoxHeight.toPx()),
        )
    val radius = 6.dp.toPx()
    repeat(GERANIUMS) { flower ->
        val x = box.left + radius + (box.width - 2 * radius) * flower / (GERANIUMS - 1)
        val center = Offset(x = x, y = box.top - radius / 2)
        drawCircle(color = Geranienrot, radius = radius, center = center)
        drawCircle(color = Ink, radius = radius, center = center, style = Stroke(width = 1.5.dp.toPx()))
    }
    drawRect(color = Holzbraun, topLeft = box.topLeft, size = box.size)
    drawRect(color = Ink, topLeft = box.topLeft, size = box.size, style = Stroke(width = 2.dp.toPx()))
}
