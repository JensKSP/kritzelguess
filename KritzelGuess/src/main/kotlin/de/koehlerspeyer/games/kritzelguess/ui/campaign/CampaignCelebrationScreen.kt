/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.placesIn
import de.koehlerspeyer.games.kritzelguess.ui.Bunting
import de.koehlerspeyer.games.kritzelguess.ui.FillingScrollColumn
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder

private val StampSize = 148.dp
private val SmallStampSize = 112.dp
private val ShortHeight = 640.dp
private val ContentMaxWidth = 480.dp
private const val STAMP_START_SCALE = 1.6f

/**
 * The stamp for a finished stage or the stars that open the next stop, what opened with them and the ways on.
 * Everything on it is already saved.
 */
@Composable
internal fun CampaignCelebrationScreen(
    celebration: CampaignCelebration,
    progress: CampaignProgress,
    actions: CampaignActions,
) {
    val stop = celebration.stop
    val stages = CampaignStage.entries
    val nextStage = celebration.stage?.let { stages.getOrNull(it.ordinal + 1) }
    val newPlaces = nextStage?.let { stop.placesIn(it) }.orEmpty()
    val news: @Composable () -> Unit = {
        if (newPlaces.isNotEmpty()) NewPlaces(newPlaces)
        celebration.opened?.let { NextStop(it) }
        val hasMoreToDraw = newPlaces.isNotEmpty() || celebration.stage == null
        CelebrationChoices(celebration, hasMoreToDraw = hasMoreToDraw, actions = actions)
    }
    Surface(Modifier.fillMaxSize().testTag("journey_celebration"), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val stampSize = if (maxHeight < ShortHeight) SmallStampSize else StampSize
            if (isSideBySide(width = maxWidth, height = maxHeight)) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CelebrationColumn(Modifier.weight(1f, fill = false)) {
                        Achievement(celebration, progress, stampSize)
                    }
                    CelebrationColumn(Modifier.weight(1f, fill = false)) { news() }
                }
            } else {
                CelebrationColumn(Modifier.align(Alignment.Center)) {
                    Achievement(celebration, progress, stampSize)
                    news()
                }
            }
        }
    }
}

@Composable
private fun CelebrationColumn(modifier: Modifier, content: @Composable () -> Unit) {
    FillingScrollColumn(
        modifier.widthIn(max = ContentMaxWidth).fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        content()
    }
}

@Composable
private fun Achievement(celebration: CampaignCelebration, progress: CampaignProgress, size: Dp) {
    val title = celebrationTitle(celebration)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Bunting(scale = .8f)
        // Pressed onto the page like a real stamp, or simply there when the system turns animations off.
        val press = remember { Animatable(if (ValueAnimator.areAnimatorsEnabled()) STAMP_START_SCALE else 1f) }
        LaunchedEffect(press) { press.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        val stage = celebration.stage
        if (stage == null) {
            StarRow(MAX_STARS, size / MAX_STARS, Modifier.scale(press.value).clearAndSetSemantics {})
        } else {
            CampaignStamp(celebration.stop.id, stage.ordinal + 1, Modifier.size(size).scale(press.value))
        }
        Text(
            text = stopName(celebration.stop.id),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium.phraseBreaks(),
            textAlign = TextAlign.Center,
        )
        StarGoal(celebration.stop, progress)
    }
}

@Composable
private fun NewPlaces(places: List<CampaignPlace>) {
    Column(
        Modifier.fillMaxWidth().testTag("journey_new_places"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.campaign_new_places), style = MaterialTheme.typography.titleSmall)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = (maxWidth - JourneyGap * (places.size - 1)) / places.size.coerceAtLeast(1)
            Row(horizontalArrangement = Arrangement.spacedBy(JourneyGap)) {
                places.forEach { NewPlace(it, width) }
            }
        }
    }
}

@Composable
private fun NewPlace(place: CampaignPlace, width: Dp) {
    val name = doodleName(place.promptId)
    Column(
        Modifier.width(width),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ShapeTile(place.promptId, size = 56.dp)
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge.fittingName(text = name, width = width),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NextStop(stop: CampaignStop) {
    Surface(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("journey_next_stop"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = inkBorder(1.5.dp),
    ) {
        Row(
            Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StopPicture(stop.id, Modifier.size(56.dp))
            // In a narrow window or with large text the second part moves below the name.
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        stringResource(R.string.campaign_next_stop),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(stopName(stop.id), style = MaterialTheme.typography.titleMedium)
                }
                if (!stop.isPlayable) ComingLaterLabel()
            }
        }
    }
}

// One main way on: the next stop if it can be visited, otherwise the new places here or the finished picture.
@Composable
private fun CelebrationChoices(
    celebration: CampaignCelebration,
    hasMoreToDraw: Boolean,
    actions: CampaignActions,
) {
    val travel =
        celebration.opened
            ?.takeIf { it.isPlayable }
            ?.let { next ->
                JourneyAction(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    label = stringResource(R.string.campaign_travel_on),
                    tag = "journey_travel_on",
                ) {
                    actions.closeCelebration()
                    actions.openStop(next.id)
                }
            }
    val stay =
        JourneyAction(
            icon = if (hasMoreToDraw) Icons.Rounded.Edit else Icons.Rounded.Landscape,
            label = stringResource(if (hasMoreToDraw) R.string.campaign_keep_here else R.string.campaign_see_picture),
            tag = "journey_keep_here",
            onClick = actions::closeCelebration,
        )
    val map =
        JourneyAction(
            icon = Icons.Rounded.Map,
            label = stringResource(R.string.campaign_map),
            tag = "journey_to_map",
        ) {
            actions.closeCelebration()
            actions.openMap()
        }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        JourneyMainButton(travel ?: stay, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (travel != null) JourneySideButton(stay, Modifier.weight(1f))
            JourneySideButton(map, Modifier.weight(1f))
        }
    }
}
