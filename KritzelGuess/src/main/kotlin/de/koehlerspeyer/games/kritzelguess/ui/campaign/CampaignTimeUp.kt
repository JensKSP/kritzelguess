/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.phraseBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

/**
 * The time for a drawing is over. The main way on is a new try for all its stars. Nobody loses the drawing, though: it
 * can go on without a clock for one star.
 */
@Composable
internal fun TimeUpPanel(model: PaperModel) {
    val level = model.attempt.place.level
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_time_up"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RobotSays(stringResource(R.string.mp_outcome_timeout))
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HelpChoice(
                label = stringResource(R.string.campaign_help_keep),
                tag = "journey_time_keep",
                onClick = model.actions::keepDrawing,
            ) {
                WorthOf(Icons.Rounded.Edit, stars = 1)
            }
            DrawAgain(level, onClick = { model.actions.chooseLevel(level) })
        }
    }
}

@Composable
private fun RowScope.DrawAgain(level: DrawingDifficulty, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Button(
        onClick = onClick,
        modifier =
            Modifier.weight(MAIN_WEIGHT)
                .fillMaxHeight()
                .heightIn(min = 72.dp)
                .comicShadow(shape, LocalDoodlePalette.current.shadow, offset = 3.dp)
                .testTag("journey_time_again"),
        shape = shape,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        border = inkBorder(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            WorthOf(Icons.Rounded.Refresh, stars = level.stars)
            Text(
                text = stringResource(R.string.campaign_draw_again),
                style = MaterialTheme.typography.labelLarge.phraseBreaks(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WorthOf(icon: ImageVector, stars: Int) {
    val worth = stringResource(R.string.campaign_stars, stars, MAX_STARS)
    Row(
        modifier = Modifier.semantics { contentDescription = worth },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        // As on the card with the choices, also on the coloured button.
        CompositionLocalProvider(LocalContentColor provides Ink) {
            LevelStars(count = stars, isGolden = false, size = 24.dp)
        }
    }
}
