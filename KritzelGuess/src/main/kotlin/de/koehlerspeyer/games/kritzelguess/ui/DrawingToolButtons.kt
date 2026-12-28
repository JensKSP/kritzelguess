/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import kotlin.math.roundToInt

@Composable
internal fun RowScope.ToolButton(
    face: ToolFace,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.weight(1f).heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.medium,
        contentPadding = ToolPadding,
        border = toolBorder(enabled),
    ) {
        ToolLabel(face)
    }
}

/** Switches between the pen and the eraser. Filled, it shows that the finger rubs out now. */
@Composable
internal fun RowScope.EraserButton(
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLabelShown: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.weight(1f).heightIn(min = 52.dp).semantics { selected = isSelected },
        shape = MaterialTheme.shapes.medium,
        colors =
            if (isSelected) {
                ButtonDefaults.outlinedButtonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
            } else {
                ButtonDefaults.outlinedButtonColors()
            },
        contentPadding = ToolPadding,
        border = toolBorder(enabled),
    ) {
        ToolLabel(ToolFace(EraserIcon, stringResource(R.string.eraser), isLabelShown))
    }
}

@Composable
private fun ToolLabel(face: ToolFace) {
    val (icon, label, isLabelShown) = face
    if (!isLabelShown) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp))
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            modifier = Modifier.shrinkToWidth(),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// A long translation gets a little smaller instead of losing its end.
private fun Modifier.shrinkToWidth(): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val share = if (content.width > constraints.maxWidth) constraints.maxWidth.toFloat() / content.width else 1f
    val width = (content.width * share).roundToInt()
    layout(width = width, height = content.height) {
        content.placeWithLayer(x = (width - content.width) / 2, y = 0) {
            scaleX = share
            scaleY = share
        }
    }
}

// Active tools get the comic ink outline; disabled ones keep Material's faded border.
@Composable
private fun toolBorder(enabled: Boolean): BorderStroke =
    if (enabled) inkBorder(1.5.dp) else ButtonDefaults.outlinedButtonBorder(enabled = false)

private val ToolPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)

private const val ICON_UNITS = 24f

// A slanted eraser on its line. The material icons have none.
private const val ERASER =
    "M15.2,3.6 L20.4,8.8 A2,2 0 0 1 20.4,11.6 L12.8,19.2 H20 A1,1 0 0 1 20,21.2 H8.4 L3.6,16.4 " +
        "A2,2 0 0 1 3.6,13.6 L12.4,3.6 A2,2 0 0 1 15.2,3.6 Z M5.2,15 L9.3,19.2 L10,19.2 L13,16.2 L8.4,11.4 Z"

private val EraserIcon: ImageVector by lazy {
    ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = ICON_UNITS,
            viewportHeight = ICON_UNITS,
        )
        .addPath(
            pathData = PathParser().parsePathString(ERASER).toNodes(),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black),
        )
        .build()
}
