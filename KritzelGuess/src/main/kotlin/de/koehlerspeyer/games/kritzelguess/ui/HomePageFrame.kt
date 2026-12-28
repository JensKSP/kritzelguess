/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState

/**
 * One of Home's pages behind a door: the way back, its [title] and an optional [action] above the [content], which gets
 * the size of the whole page. Content that is too tall scrolls.
 */
@Composable
internal fun HomePageFrame(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.(width: Dp, height: Dp) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
        val width = maxWidth
        val height = maxHeight
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("page_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                }
                ShrinkingHeading(title, MaterialTheme.typography.headlineMedium, Modifier.weight(1f))
                action()
            }
            FillingScrollColumn(Modifier.weight(1f)) { content(width, height) }
        }
    }
}

/** A round picture button in a corner of Home. */
@Composable
internal fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit, tag: String) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp).semantics { contentDescription = description }.testTag(tag),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(11.dp))
    }
}

/** A started game waits here for the recognition, and demo builds say that they only simulate it. */
@Composable
internal fun HomeNotices(state: GameState) {
    if (state.isLoading) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodySmall)
        }
    }
    DemoNotice(state.isDemo, centered = true)
}
