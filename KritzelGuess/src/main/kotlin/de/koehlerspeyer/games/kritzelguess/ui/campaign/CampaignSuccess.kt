/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.paperStars
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.GuesserAvatar
import de.koehlerspeyer.games.kritzelguess.ui.doodleName

private const val PANEL_TINT = .5f

/** The color of the panel that celebrates. The golden stars still stand out on it. */
internal val successColor: Color
    @Composable
    get() =
        lerp(
            start = MaterialTheme.colorScheme.surface,
            stop = MaterialTheme.colorScheme.secondaryContainer,
            fraction = PANEL_TINT,
        )

/** The robot knows the drawing: its praise, the stars for it and one big way on to the next one. */
@Composable
internal fun SuccessPanel(model: PaperModel, isShort: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_success_bubble"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isShort) 2.dp else 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HoppingRobot(isShort)
            Text(
                text = stringResource(R.string.campaign_known, doodleName(model.attempt.place.promptId)),
                modifier = Modifier.weight(1f, fill = false),
                style = if (isShort) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
        }
        if (!model.attempt.place.isExtra) {
            LandingStars(
                stars = model.state.progress.paperStars(model.attempt),
                before = model.state.progress.stars(model.attempt.place),
                size = if (isShort) 34.dp else 52.dp,
                modifier = Modifier.testTag("journey_earned_stars"),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // A pencil alone means more lines.
            JourneySideButton(keepDrawing(model), Modifier.width(PencilWidth))
            JourneyMainButton(placeOnScene(model), Modifier.weight(1f))
        }
    }
}

private val PencilWidth = 60.dp

@Composable
private fun HoppingRobot(isShort: Boolean) {
    val hop = remember { Animatable(0f) }
    LaunchedEffect(hop) {
        if (ValueAnimator.areAnimatorsEnabled()) {
            repeat(HOPS) {
                hop.animateTo(1f, tween(HOP_UP_MS))
                hop.animateTo(0f, tween(HOP_DOWN_MS))
            }
        }
    }
    GuesserAvatar(
        modifier = Modifier.graphicsLayer { translationY = -hop.value * size.height * HOP_SHARE },
        size = if (isShort) 40.dp else 64.dp,
    )
}

private const val HOPS = 3
private const val HOP_UP_MS = 160
private const val HOP_DOWN_MS = 220
private const val HOP_SHARE = .14f
