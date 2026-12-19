/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPreview
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop

/**
 * A stop's painted picture with the player's drawings in it. Places of open stages without a drawing show the shape of
 * what is missing, and [highlightedPlaceId] stands out. A [preview] takes its place as if it had been accepted. The
 * picture fills [modifier], in a wide or a tall arrangement.
 */
@Composable
internal fun CampaignSceneView(
    stop: CampaignStop,
    progress: CampaignProgress,
    modifier: Modifier = Modifier,
    preview: CampaignPreview? = null,
    highlightedPlaceId: String? = null,
    onPlace: ((String) -> Unit)? = null,
) {
    Box(modifier)
}

/** The small picture of a stop's topic on the map, such as a farmhouse or a castle. */
@Composable
internal fun StopPicture(stopId: String, modifier: Modifier = Modifier) {
    Box(modifier)
}

/** A stop's souvenir stamp with 1 to 3 finished stages, or its empty outline with 0. */
@Composable
internal fun CampaignStamp(stopId: String, details: Int, modifier: Modifier = Modifier) {
    Box(modifier)
}

/** The filled shape of an object to draw, as in the gaps of a scene. */
@Composable
internal fun PromptShape(promptId: String, modifier: Modifier = Modifier) {
    Box(modifier)
}
