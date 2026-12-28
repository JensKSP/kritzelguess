/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.icu.text.ListFormatter
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.ui.rememberDoodleNames

/**
 * The scenery of [stop] with its places on top. In a [play], every place is a button with a sign, and the robot waits
 * beside the next one. Otherwise it is one single picture.
 */
@Composable
internal fun SceneWithPlaces(
    stop: CampaignStop,
    contents: List<CampaignSceneContent>,
    modifier: Modifier = Modifier,
    play: ScenePlay? = null,
) {
    val names = rememberDoodleNames()
    val design = sceneDesign(stop.id)
    val description =
        sceneDescription(
            stopName(stop.id),
            contents.filter { it.strokes != null }.map { names.displayName(it.place.promptId) },
        )
    val semantics =
        if (play == null) {
            Modifier.clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            }
        } else {
            Modifier.semantics { isTraversalGroup = true }
        }
    // A picture has its left side on the left in every language.
    BoxWithConstraints(modifier.then(semantics).clipToBounds(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val size = Size(width = constraints.maxWidth.toFloat(), height = constraints.maxHeight.toFloat())
        val free = freePart(size, play?.insets ?: WindowInsets())
        val layout = remember(design, size, free) { SceneLayout(design.arrangementFor(free.size), size, free) }
        // Home shows the scene as a small, calm picture.
        SceneBackground(layout = layout, isLively = play != null, modifier = Modifier.fillMaxSize())
        SceneClue(layout, isFound = contents.any { it.place == stop.hidden }, onFind = play?.onPlace)
        val surprise = play?.surprise
        surprise?.let { SurpriseLayer(run = it, stopId = stop.id, layout = layout, isInFront = false) }
        contents.forEachIndexed { index, content ->
            key(content.place.id) {
                ScenePlace(
                    content = content,
                    name = names.displayName(content.place.promptId),
                    rooms = layout,
                    // Screen readers follow the order in which the robot asks.
                    modifier =
                        Modifier.semantics { traversalIndex = index.toFloat() }
                            .dancing(surprise.takeIf { stop.id == "clothes" }, index, layout.room(content.place.id)),
                    onClick = play?.let { { it.onPlace(content.place.id) } },
                )
            }
        }
        if (play != null) SceneActors(layout = layout, contents = contents, play = play)
        surprise?.let { SurpriseLayer(run = it, stopId = stop.id, layout = layout, isInFront = true) }
    }
}

// The signs below the drawings and the robot.
@Composable
private fun SceneActors(layout: SceneLayout, contents: List<CampaignSceneContent>, play: ScenePlay) {
    if (layout.unit < SMALLEST_SIGNS * LocalDensity.current.density) return
    contents.forEach { content ->
        key(content.place.id) { PlaceSign(content, layout) { play.onPlace(content.place.id) } }
    }
    val next = contents.find { it.isHighlighted }
    WaitingRobot(layout = layout, placeId = next?.run { place.id }, words = play.robotWords)
}

/** The part of a screen of [size] pixels that [insets] leave free. */
@Composable
internal fun freePart(size: Size, insets: WindowInsets): Rect {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return Rect(
        left = insets.getLeft(density, direction).toFloat(),
        top = insets.getTop(density).toFloat(),
        right = size.width - insets.getRight(density, direction),
        bottom = size.height - insets.getBottom(density),
    )
}

@Composable
private fun sceneDescription(place: String, drawn: List<String>): String {
    if (drawn.isEmpty()) return stringResource(R.string.campaign_scene_empty, place)
    val locale = LocalConfiguration.current.locales[0]
    return stringResource(R.string.campaign_scene_drawn, place, ListFormatter.getInstance(locale).format(drawn))
}
