/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStage
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.isComplete
import de.koehlerspeyer.games.kritzelguess.game.campaign.openStages
import de.koehlerspeyer.games.kritzelguess.game.campaign.placesIn
import de.koehlerspeyer.games.kritzelguess.ui.wordFittingStyle

@Composable
internal fun stopName(stopId: String): String =
    stringResource(
        when (stopId) {
            "farm" -> R.string.campaign_stop_farm
            "village" -> R.string.campaign_stop_village
            "clothes" -> R.string.campaign_stop_clothes
            "forest" -> R.string.campaign_stop_forest
            "lake" -> R.string.campaign_stop_lake
            "castle" -> R.string.campaign_stop_castle
            else -> R.string.campaign_title
        },
    )

/**
 * What the robot asks for at a stop, or what it says at night and once the whole picture is finished. Only the farm has
 * lines.
 */
@Composable
internal fun stopRequest(stage: CampaignStage?, isNight: Boolean): String {
    val line =
        when (stage) {
            CampaignStage.Discover -> R.string.campaign_farm_discover
            CampaignStage.Explore -> R.string.campaign_farm_explore
            CampaignStage.Master -> R.string.campaign_farm_master
            null -> R.string.campaign_farm_finished
        }
    return stringResource(if (isNight) R.string.campaign_night else line)
}

/** How far a stop's stamp has come, in words that make sense without the picture. */
@Composable
internal fun stampProgress(details: Int): String =
    when (details) {
        0 -> stringResource(R.string.campaign_stamp_none)
        CampaignStage.entries.size -> stringResource(R.string.campaign_stamp_finished)
        else -> stringResource(R.string.campaign_stamp_step, details, CampaignStage.entries.size)
    }

/** The first open stage that still has empty places, or null once the whole picture is finished. */
internal fun CampaignProgress.currentStage(stop: CampaignStop): CampaignStage? =
    openStages(stop).firstOrNull { !isComplete(stop, it) }

/** The empty place to draw next: an unfinished drawing first, then the order of the route. */
internal fun CampaignProgress.nextPlace(stop: CampaignStop): CampaignPlace? {
    val missing = currentStage(stop)?.let { stop.placesIn(it) }.orEmpty().filter { it.id !in placed }
    return missing.firstOrNull { it.id in unfinished } ?: missing.firstOrNull()
}

private val NameMinSize = 12.sp

/**
 * The name [text] of a thing to draw, in a card with [width] for it. It shrinks before a word breaks. A word that is
 * still too long breaks as late as it can, so a German compound is cut between its parts.
 */
@Composable
internal fun TextStyle.fittingName(text: String, width: Dp): TextStyle =
    wordFittingStyle(
        text = text,
        style = copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Simple),
        width = width,
        smallest = NameMinSize,
    )
