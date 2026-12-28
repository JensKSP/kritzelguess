/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute

/** A drawing that the robot knows goes into the picture. */
@Composable
internal fun placeOnScene(model: PaperModel) =
    JourneyAction(
        icon = Icons.Rounded.Landscape,
        label = stringResource(R.string.campaign_place_drawing),
        tag = "journey_place_it",
        picture = { height ->
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, Modifier.size(height * ICON_SHARE))
            StopPicture(
                CampaignRoute.stopOf(model.attempt.place).id,
                Modifier.size(width = height * PICTURE_RATIO, height = height),
            )
        },
        onClick = model.actions::placeDrawing,
    )

/** The player is done, and the robot takes another look. */
@Composable
internal fun finishDrawing(model: PaperModel, isEnabled: Boolean) =
    JourneyAction(
        icon = Icons.Rounded.Check,
        label = stringResource(R.string.campaign_done),
        tag = "journey_done",
        isEnabled = isEnabled,
        onClick = model.actions::finishDrawing,
    )

/** The paper stays open for more lines. */
@Composable
internal fun keepDrawing(model: PaperModel) =
    JourneyAction(
        icon = Icons.Rounded.Edit,
        label = stringResource(R.string.campaign_help_keep),
        tag = "journey_keep_drawing",
        picture = { height ->
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(height * ICON_SHARE))
        },
        onClick = model.actions::keepDrawing,
    )

private const val ICON_SHARE = .6f
private const val PICTURE_RATIO = 1.4f
