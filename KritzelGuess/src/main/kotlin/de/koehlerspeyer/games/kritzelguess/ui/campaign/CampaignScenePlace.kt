/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingBounds
import de.koehlerspeyer.games.kritzelguess.drawing.InkFit
import de.koehlerspeyer.games.kritzelguess.drawing.LOGICAL_SIZE
import de.koehlerspeyer.games.kritzelguess.drawing.PlacedInk
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke as InkStroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePath
import de.koehlerspeyer.games.kritzelguess.drawing.placeInk
import de.koehlerspeyer.games.kritzelguess.drawing.traceStroke
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

/**
 * A drawing or a gap in the scene. [name] is what it shows in the player's language. With [onClick], its whole room is
 * a button, so nobody has to hit the lines. Around a small room, Compose also takes touches that hit no other button.
 */
@Composable
internal fun ScenePlace(
    content: CampaignSceneContent,
    name: String,
    rooms: DrawingRooms,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val room = rooms.room(content.place.id) ?: return
    val density = LocalDensity.current
    // The room for a hidden drawing can be smaller than a finger.
    val touched = if (onClick == null) room else room.atLeast(with(density) { SmallestButton.toPx() })
    val area = touched.roundToIntRect()
    val missing = if (content.strokes == null) rememberPromptOutline(content.place.promptId) else null
    val button = if (onClick == null) Modifier else Modifier.placeButton(content, name, onClick)
    Box(
        modifier
            // Whatever stands further down is closer, so it covers what is behind it.
            .zIndex(room.bottom)
            .absoluteOffset { area.topLeft }
            .size(with(density) { area.size.toSize().toDpSize() })
            .placeMotion(content, isWaving = missing != null && content.isHighlighted && onClick != null)
            .drawWithCache {
                val ink =
                    content.strokes?.let { strokes ->
                        inkLayer(strokes = strokes, room = room, rooms = rooms, placeId = content.place.id)
                    }
                onDrawBehind {
                    // Drawings keep the coordinates of the scene. Only the button around them has its own.
                    translate(left = -area.left.toFloat(), top = -area.top.toFloat()) {
                        ink?.let { drawInk(it, content) }
                        missing?.let { outline ->
                            drawGap(
                                outline = outline,
                                room = room,
                                unit = rooms.unit,
                                isHighlighted = content.isHighlighted,
                            )
                        }
                    }
                }
            }
            .then(button),
    )
}

@Composable
private fun Modifier.placeButton(content: CampaignSceneContent, name: String, onClick: () -> Unit): Modifier {
    val isDrawn = content.strokes != null
    val text = if (isDrawn) R.string.campaign_scene_place_drawn else R.string.campaign_scene_place_missing
    val description = stringResource(text, name)
    val started = stringResource(R.string.campaign_place_started)
    val stars = stringResource(R.string.campaign_stars, content.stars, MAX_STARS)
    return testTag("journey_place_${content.place.id}")
        .semantics {
            contentDescription = description
            if (content.isUnfinished) {
                stateDescription = started
            } else if (isDrawn && !content.place.isExtra) {
                stateDescription = stars
            }
        }
        .clip(RoundedCornerShape(16.dp))
        .clickable(enabled = content.isEnabled, role = Role.Button, onClick = onClick)
}

/** The player's lines in scene pixels, one path for each line width. */
private data class InkLayer(val lines: List<Pair<Path, Float>>, val halo: Float)

private fun Density.inkLayer(
    strokes: List<InkStroke>,
    room: Rect,
    rooms: DrawingRooms,
    placeId: String,
): InkLayer? {
    val halo = HALO * rooms.unit
    val inner = room.deflate(halo)
    val placed =
        placeInk(
            strokes = strokes,
            place = DrawingBounds(left = inner.left, top = inner.top, right = inner.right, bottom = inner.bottom),
            fit =
                InkFit(
                    minLineWidth = maxOf(a = MIN_LINE * rooms.unit, b = rooms.thinnestLine.toPx()),
                    maxScale = inner.maxDimension / (LOGICAL_SIZE * SMALLEST_DRAWING),
                    anchor = rooms.anchor(placeId),
                ),
        ) ?: return null
    val lines =
        strokes
            .groupBy { it.width }
            .map { (width, sameWidth) ->
                val path = Path()
                sameWidth.forEach { stroke -> traceStroke(stroke.points, ScenePath(path, placed)) }
                path to placed.lineWidth(width)
            }
    return InkLayer(lines = lines, halo = halo)
}

// Only lines are drawn, never a paper behind them, so the meadow shows through the drawing. A light edge keeps the
// lines apart from dark trees and grass.
private fun DrawScope.drawInk(ink: InkLayer, content: CampaignSceneContent) {
    val halo = if (content.isHighlighted) 2 * ink.halo else ink.halo
    val color = if (content.isUnfinished) Pencil else Ink
    ink.lines.forEach { (path, width) ->
        drawPath(path, Paper.copy(alpha = HALO_ALPHA), style = roundPen(width + 2 * halo))
    }
    ink.lines.forEach { (path, width) -> drawPath(path, color, style = roundPen(width)) }
}

/** A pen like the one on the paper. */
internal fun roundPen(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** A stroke of the player, mapped to a picture. */
internal class ScenePath(private val path: Path, private val ink: PlacedInk) : StrokePath {
    override fun move(x: Float, y: Float) = path.moveTo(x = ink.mapX(x), y = ink.mapY(y))

    override fun quadratic(cx: Float, cy: Float, x: Float, y: Float) =
        path.quadraticTo(x1 = ink.mapX(cx), y1 = ink.mapY(cy), x2 = ink.mapX(x), y2 = ink.mapY(y))

    override fun line(x: Float, y: Float) = path.lineTo(x = ink.mapX(x), y = ink.mapY(y))
}

// An unfinished drawing is lighter, like a pencil sketch that still waits for its ink.
private val Pencil = lerp(start = Ink, stop = Paper, fraction = .4f)

// In units of the scene, where a small phone shows one unit as one dp.
private const val MIN_LINE = 2.8f
private const val HALO = 1.4f
private const val HALO_ALPHA = .8f

// A drawing that takes less than this share of the paper stays small in the scene as well.
private const val SMALLEST_DRAWING = .45f
