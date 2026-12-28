/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars

/**
 * The time for a drawing is over. Nobody loses it: it can go on without a clock for one star, or the player starts over
 * for all of them.
 */
@Composable
internal fun TimeUpPanel(model: PaperModel) {
    val level = model.attempt.place.level
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_time_up"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RobotSays(stringResource(R.string.mp_outcome_timeout))
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HelpChoice(
                label = stringResource(R.string.campaign_help_keep),
                tag = "journey_time_keep",
                onClick = model.actions::keepDrawing,
            ) {
                WorthOf(Icons.Rounded.Edit, stars = 1)
            }
            HelpChoice(
                label = stringResource(R.string.campaign_draw_again),
                tag = "journey_time_again",
                onClick = { model.actions.chooseLevel(level) },
            ) {
                WorthOf(Icons.Rounded.Refresh, stars = level.stars)
            }
        }
    }
}

@Composable
private fun WorthOf(icon: ImageVector, stars: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        LevelStars(count = stars, isGolden = false, size = 24.dp)
    }
}
