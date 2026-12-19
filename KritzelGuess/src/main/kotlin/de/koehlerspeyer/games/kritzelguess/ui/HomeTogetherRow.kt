/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R

/** The way to play with others, beside the picture journey where [onJourney] leads to it. */
@Composable
internal fun TogetherRow(onJourney: (() -> Unit)?, isJourneyEnabled: Boolean, onTogether: () -> Unit) {
    if (onJourney == null) {
        TogetherButton(onTogether)
    } else {
        JourneyTogetherRow(onJourney, isJourneyEnabled, onTogether)
    }
}

// Loden green, like the jackets at a village fair: the way to play with others.
@Composable
private fun TogetherButton(onTogether: () -> Unit) {
    Button(
        onClick = onTogether,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("play_together"),
        shape = MaterialTheme.shapes.medium,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
        border = inkBorder(),
    ) {
        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.mp_play_together), Modifier.padding(start = 8.dp))
    }
}

// The two share one row, so Home stays as high as without the journey and still fits a phone.
@Composable
private fun JourneyTogetherRow(onJourney: () -> Unit, isJourneyEnabled: Boolean, onTogether: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints {
        val labelWidth = (maxWidth - HalfGap) / 2 - HalfIcon - IconGap - HalfPadding * 2
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(HalfGap)) {
            HalfButton(
                icon = Icons.Rounded.Map,
                label = stringResource(R.string.campaign_title),
                labelWidth = labelWidth,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                    ),
                onClick = onJourney,
                isEnabled = isJourneyEnabled,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("journey_open"),
            )
            HalfButton(
                icon = Icons.Rounded.Groups,
                label = stringResource(R.string.mp_play_together),
                labelWidth = labelWidth,
                colors =
                    ButtonDefaults.buttonColors(containerColor = scheme.tertiary, contentColor = scheme.onTertiary),
                onClick = onTogether,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("play_together"),
            )
        }
    }
}

private val HalfGap = 10.dp
private val HalfPadding = 6.dp
private val HalfIcon = 22.dp
private val IconGap = 5.dp
private val SmallestLabel = 11.sp

// Two lines in half the width are as high as the one line of the full-width button. A long word gets smaller letters
// rather than a break.
@Composable
private fun HalfButton(
    icon: ImageVector,
    label: String,
    labelWidth: Dp,
    colors: ButtonColors,
    onClick: () -> Unit,
    modifier: Modifier,
    isEnabled: Boolean = true,
) {
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp)
    Button(
        onClick = onClick,
        enabled = isEnabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        colors = colors,
        border = if (isEnabled) inkBorder() else null,
        contentPadding = PaddingValues(horizontal = HalfPadding, vertical = 5.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(HalfIcon))
        Text(
            text = label,
            modifier = Modifier.padding(start = IconGap),
            style = wordFittingStyle(text = label, style = style, width = labelWidth, smallest = SmallestLabel),
            textAlign = TextAlign.Center,
        )
    }
}
