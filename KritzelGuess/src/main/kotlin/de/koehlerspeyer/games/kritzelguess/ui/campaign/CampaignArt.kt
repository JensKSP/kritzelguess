/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.campaign.DAY_MS
import de.koehlerspeyer.games.kritzelguess.game.campaign.daylightUsedMs
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

/**
 * A stop's painted [picture] with the player's drawings in it. Places of open stages without a drawing show the shape
 * of what is missing. It fills [modifier], in a wide or a tall arrangement.
 */
@Composable
internal fun CampaignSceneView(
    picture: CampaignPicture,
    modifier: Modifier = Modifier,
    onPlace: ((String) -> Unit)? = null,
) {
    val design = sceneDesign(picture.stop.id)
    val contents = remember(picture) { picture.visiblePlaces() }
    if (design == null) {
        Box(modifier)
    } else {
        SceneWithPlaces(
            design = design,
            contents = contents,
            modifier = modifier,
            usedDaylight = picture.progress.daylightUsedMs(picture.stop).toFloat() / DAY_MS,
            onPlace = onPlace,
        )
    }
}

/** The small picture of a stop's topic on the map, such as a farmhouse or a castle. */
@Composable
internal fun StopPicture(stopId: String, modifier: Modifier = Modifier) {
    Canvas(modifier) { TopicPictures[stopId]?.drawOn(this) }
}

/** A stop's souvenir stamp with 1 to 3 finished stages, or its empty outline with 0. */
@Composable
internal fun CampaignStamp(stopId: String, details: Int, modifier: Modifier = Modifier) {
    val outline = LocalDoodlePalette.current.outline.copy(alpha = EMPTY_STAMP_ALPHA)
    val isCowbell = stopId == "farm"
    Canvas(modifier) {
        if (isCowbell && details > 0) {
            drawCowbellStamp(details)
        } else {
            drawEmptyStamp(color = outline, hasBell = isCowbell)
        }
    }
}

/** The filled shape of an object to draw, as in the gaps of a scene. */
@Composable
internal fun PromptShape(promptId: String, modifier: Modifier = Modifier) {
    val outline = rememberPromptOutline(promptId)
    Canvas(modifier) {
        outline?.let { drawGap(outline = it, room = Rect(offset = Offset.Zero, size = size), unit = 1.dp.toPx()) }
    }
}

// An empty stamp is a promise and steps back behind the ones already earned.
private const val EMPTY_STAMP_ALPHA = .55f
