/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.icu.text.ListFormatter
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.rememberDoodleNames

/**
 * The scenery with its places on top, in the light after [usedDaylight] of the day. With [onPlace], every place is a
 * button. Otherwise it is one single picture.
 */
@Composable
internal fun SceneWithPlaces(
    design: SceneDesign,
    contents: List<CampaignSceneContent>,
    modifier: Modifier = Modifier,
    usedDaylight: Float = 0f,
    onPlace: ((String) -> Unit)? = null,
) {
    val names = rememberDoodleNames()
    val description =
        sceneDescription(contents.filter { it.strokes != null }.map { names.displayName(it.place.promptId) })
    val semantics =
        if (onPlace == null) {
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
        val layout = remember(design, size) { SceneLayout(design.arrangementFor(size), size) }
        SceneBackground(layout, usedDaylight, Modifier.fillMaxSize())
        contents.forEachIndexed { index, content ->
            key(content.place.id) {
                ScenePlace(
                    content = content,
                    name = names.displayName(content.place.promptId),
                    layout = layout,
                    // Screen readers follow the order in which the robot asks.
                    modifier = Modifier.semantics { traversalIndex = index.toFloat() },
                    onClick = onPlace?.let { open -> { open(content.place.id) } },
                )
            }
        }
    }
}

@Composable
private fun sceneDescription(drawn: List<String>): String {
    if (drawn.isEmpty()) return stringResource(R.string.campaign_scene_farm_empty)
    val locale = LocalConfiguration.current.locales[0]
    return stringResource(R.string.campaign_scene_farm_drawn, ListFormatter.getInstance(locale).format(drawn))
}
