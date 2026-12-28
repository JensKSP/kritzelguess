/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.isOpen
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import de.koehlerspeyer.games.kritzelguess.game.campaign.picturesIn
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder

/** The pictures that [stop] still needs to open the next one. Once that is open, the stars are left to collect. */
@Composable
internal fun StopGoal(stop: CampaignStop, progress: CampaignProgress, modifier: Modifier = Modifier) {
    val next = CampaignRoute.stops.getOrNull(CampaignRoute.stops.indexOf(stop) + 1)?.takeUnless(progress::isOpen)
    if (next == null) {
        val stars = progress.stars(stop)
        GoalSign(stringResource(R.string.campaign_stars, stars, stop.maxStars), modifier) {
            GoldenStar(GoalSize)
            GoalCount(count = stars, goal = stop.maxStars)
        }
    } else {
        val pictures = progress.picturesIn(stop)
        GoalSign(stringResource(R.string.campaign_pictures_needed, pictures, stop.places.size), modifier) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(GoalSize))
            GoalCount(count = pictures, goal = stop.places.size)
            StopPicture(next.id, Modifier.size(GoalSize))
        }
    }
}

@Composable
private fun GoalSign(description: String, modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.testTag("journey_goal").clearAndSetSemantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(1.5.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun GoalCount(count: Int, goal: Int) = Text("$count/$goal", style = MaterialTheme.typography.titleMedium)

private val GoalSize = 24.dp
