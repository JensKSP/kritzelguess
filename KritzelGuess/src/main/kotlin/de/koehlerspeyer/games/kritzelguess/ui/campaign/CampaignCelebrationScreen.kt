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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCelebration
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.ui.Bunting
import de.koehlerspeyer.games.kritzelguess.ui.FillingScrollColumn
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.phraseBreaks

private val PinSize = 148.dp
private val SmallPinSize = 112.dp
private val ShortHeight = 640.dp
private val ContentMaxWidth = 480.dp
private val SideChoicesMinWidth = 240.dp
private const val PIN_START_SCALE = 1.6f

/** The hat pin of a finished stop, the stop that opened with it and the ways on. Everything on it is already saved. */
@Composable
internal fun CampaignCelebrationScreen(
    celebration: CampaignCelebration,
    progress: CampaignProgress,
    actions: CampaignActions,
) {
    val news: @Composable () -> Unit = {
        celebration.opened?.let { NextStop(it) }
        CelebrationChoices(celebration, actions)
    }
    Surface(Modifier.fillMaxSize().testTag("journey_celebration"), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val pinSize = if (maxHeight < ShortHeight) SmallPinSize else PinSize
            if (isSideBySide(width = maxWidth, height = maxHeight)) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CelebrationColumn(Modifier.weight(1f, fill = false)) {
                        Achievement(celebration, progress, pinSize)
                    }
                    CelebrationColumn(Modifier.weight(1f, fill = false)) { news() }
                }
            } else {
                CelebrationColumn(Modifier.align(Alignment.Center)) {
                    Achievement(celebration, progress, pinSize)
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Bunting(scale = .8f)
        // Bounces in, or is simply there when the system turns animations off.
        val press = remember { Animatable(if (ValueAnimator.areAnimatorsEnabled()) PIN_START_SCALE else 1f) }
        LaunchedEffect(press) { press.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        StopPin(
            stop = celebration.stop,
            progress = progress,
            size = size,
            modifier = Modifier.scale(press.value).testTag("journey_stop_pin"),
        )
        Text(
            text = stopName(celebration.stop.id),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.campaign_stop_finished),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium.phraseBreaks(),
            textAlign = TextAlign.Center,
        )
        StopGoal(celebration.stop, progress)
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
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.campaign_next_stop),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stopName(stop.id), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// Beside each other, or one below the other where that would squeeze their words.
@Composable
private fun SideChoices(choices: List<JourneyAction>) {
    BoxWithConstraints {
        if (maxWidth < SideChoicesMinWidth) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                choices.forEach { JourneySideButton(it, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                choices.forEach { JourneySideButton(it, Modifier.weight(1f)) }
            }
        }
    }
}

// One main way on: the next stop if one opened, otherwise the finished picture.
@Composable
private fun CelebrationChoices(celebration: CampaignCelebration, actions: CampaignActions) {
    val travel =
        celebration.opened?.let { next ->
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
            icon = Icons.Rounded.Landscape,
            label = stringResource(R.string.campaign_see_picture),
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
        SideChoices(listOfNotNull(stay.takeIf { travel != null }, map))
    }
}
