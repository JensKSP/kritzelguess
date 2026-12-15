/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

/** What the robot says about a finished round, in a speech bubble beside its avatar. */
@Composable
internal fun RobotRemark(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GuesserAvatar(size = 44.dp)
        Surface(
            modifier = Modifier.weight(1f, fill = false),
            shape = SpeechBubbleShape(tail = BubbleTail, corner = 14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = inkBorder(1.5.dp),
        ) {
            Text(
                text = text,
                modifier =
                    Modifier.padding(start = BubbleTail + 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                        .testTag("robot_remark"),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** A short Bavarian remark in the aside color. */
@Composable
internal fun RobotAside(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = LocalDoodlePalette.current.aside,
        textAlign = TextAlign.Center,
    )
}
