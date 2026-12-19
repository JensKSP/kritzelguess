/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import de.koehlerspeyer.games.kritzelguess.game.campaign.stampDetails
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.FillingScrollColumn
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.syllableBreaks

private val ContentMaxWidth = 760.dp
private val WideWidth = 560.dp
private val StampSize = 92.dp
private val SmallStampSize = 72.dp
private val ShortHeight = 480.dp

/** The six stamps of the journey, each with how far it has come in a picture, in dots and in words. */
@Composable
internal fun CampaignPassportScreen(progress: CampaignProgress, onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().testTag("journey_passport_page"), Alignment.TopCenter) {
        // On its side a phone shows all six in one row.
        val isShort = maxWidth >= WideWidth && maxHeight < ShortHeight
        val columns = if (isShort) CampaignRoute.stops.size else if (maxWidth >= WideWidth) 3 else 2
        val stampSize = if (isShort) SmallStampSize else StampSize
        FillingScrollColumn(
            Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        ) {
            JourneyHeader(stringResource(R.string.campaign_passport), onBack)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                val stops = CampaignRoute.stops
                val stamps = stops.count { progress.stampDetails(it) > 0 }
                val stars = stops.sumOf(progress::stars)
                Text(
                    text = stringResource(R.string.campaign_stamp_count, stamps, stops.size),
                    modifier = Modifier.testTag("journey_stamp_count"),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.campaign_stars, stars, stops.sumOf { it.maxStars }),
                    modifier = Modifier.testTag("journey_star_count"),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            CampaignRoute.stops.chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(if (isShort) 6.dp else 12.dp),
                ) {
                    row.forEach { stop ->
                        PassportStamp(
                            stop = stop,
                            progress = progress,
                            stampSize = stampSize,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportStamp(stop: CampaignStop, progress: CampaignProgress, stampSize: Dp, modifier: Modifier) {
    val details = progress.stampDetails(stop)
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {}.testTag("journey_stamp_${stop.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(1.5.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            CampaignStamp(stop.id, details, Modifier.size(stampSize))
            Text(
                text = stopName(stop.id),
                style = MaterialTheme.typography.titleMedium.syllableBreaks(),
                textAlign = TextAlign.Center,
            )
            if (stop.isPlayable) StageDots(details)
            Text(
                text = if (stop.isPlayable) stampProgress(details) else stringResource(R.string.campaign_coming_later),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// One dot per stage, filled once it is finished. The words below say the same.
@Composable
private fun StageDots(details: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CampaignStage.entries.indices.forEach { index ->
            val color = MaterialTheme.colorScheme.tertiary
            Box(
                Modifier.size(12.dp)
                    .border(BorderStroke(1.5.dp, color), CircleShape)
                    .then(if (index < details) Modifier.background(color, CircleShape) else Modifier),
            )
        }
    }
}
