/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStop
import de.koehlerspeyer.games.kritzelguess.game.campaign.isOpen
import de.koehlerspeyer.games.kritzelguess.game.campaign.stampDetails
import de.koehlerspeyer.games.kritzelguess.ui.GuesserAvatar
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.syllableBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.Butter
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private val StopGap = 8.dp

// The robot, the stamp and the lock stick out over the picture and must not be cut at the stop's edge.
private val MarkOverhang = 14.dp
private val PictureMin = 64.dp
private val PictureMax = 160.dp
// The name and the line below it, at the default text size.
private val LabelHeight = 48.dp
private val RoadWidth = 18.dp
private val RoadEdge = 4.dp
private val DashWidth = 2.dp
private val CurrentFrame = 8.dp
private const val LOCKED_ALPHA = .55f
private const val WIDE_SWING = .4f
private const val DASH_ALPHA = .35f

/** How the stops stand on the map: up from the bottom on a tall screen, from left to right on a wide one. */
internal class PathShape(val count: Int, val isWide: Boolean) {
    /** The widest a stop may get so that it never touches another one. */
    fun stopWidth(areaWidth: Int, gap: Int): Int =
        if (isWide) (areaWidth - gap * (count - 1)) / count else (areaWidth - gap) / 2

    /** The height at which stops as tall as [stopHeight] just fit, with [gap] between two in the same column. */
    fun height(stopHeight: Int, gap: Int): Int {
        val more = if (isWide) (stopHeight * WIDE_SWING).toInt() else (count - 1) * (stopHeight + gap) / 2
        return stopHeight + more
    }

    /** The top left corner of each stop, in the order of the journey. */
    fun corners(area: IntSize, stop: IntSize): List<IntOffset> =
        List(count) { index ->
            val isEven = index % 2 == 0
            if (isWide) {
                val swing = (stop.height * WIDE_SWING).toInt()
                val top = (area.height - stop.height - swing) / 2
                IntOffset(
                    x = (area.width - stop.width) * index / (count - 1),
                    y = if (isEven) top + swing else top,
                )
            } else {
                IntOffset(
                    x = if (isEven) 0 else area.width - stop.width,
                    y = (area.height - stop.height) * (count - 1 - index) / (count - 1),
                )
            }
        }
}

/**
 * The winding path with its stops. Its [viewport] decides how large the pictures get. With large text the path gets
 * longer than the screen and scrolls, starting at the stop to visit. Screen readers read the stops as a plain list in
 * the order of the journey.
 */
@Composable
internal fun JourneyPath(progress: CampaignProgress, viewport: Pair<Dp, Dp>, onStop: (String) -> Unit) {
    val stops = CampaignRoute.stops
    val (width, height) = viewport
    val shape = PathShape(count = stops.size, isWide = isSideBySide(width, height))
    val current = stops.lastOrNull { it.isPlayable && progress.isOpen(it) }
    val start = remember { BringIntoViewRequester() }
    LaunchedEffect(start) { start.bringIntoView() }
    var centers by remember { mutableStateOf(emptyList<Offset>()) }
    val pictureSize = pictureSize(shape, width, height)
    val road = RoadColors(edge = LocalDoodlePalette.current.outline, locked = MaterialTheme.colorScheme.surfaceVariant)
    val open = stops.indexOfLast(progress::isOpen)
    Layout(
        content = {
            stops.forEachIndexed { index, stop ->
                JourneyStop(
                    look =
                        StopLook(
                            stop = stop,
                            isOpen = progress.isOpen(stop),
                            isCurrent = stop == current,
                            stampDetails = progress.stampDetails(stop),
                            pictureSize = pictureSize,
                        ),
                    onClick = { onStop(stop.id) },
                    modifier =
                        Modifier.listItem(index)
                            .then(if (stop == current) Modifier.bringIntoViewRequester(start) else Modifier),
                )
            }
        },
        modifier =
            Modifier.verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = height)
                .drawBehind { drawRoad(centers = centers, open = open, colors = road, isWide = shape.isWide) }
                .semantics {
                    isTraversalGroup = true
                    collectionInfo = CollectionInfo(rowCount = stops.size, columnCount = 1)
                },
    ) { measurables, constraints ->
        val gap = StopGap.roundToPx()
        val stopWidth = shape.stopWidth(constraints.maxWidth, gap)
        val placeables = measurables.map {
            it.measure(constraints.copy(minWidth = stopWidth, maxWidth = stopWidth, minHeight = 0))
        }
        val stop = IntSize(width = stopWidth, height = placeables.maxOf { it.height })
        val area =
            IntSize(
                width = constraints.maxWidth,
                height = maxOf(a = constraints.minHeight, b = shape.height(stop.height, gap)),
            )
        val corners = shape.corners(area, stop)
        centers = corners.map { Offset(x = it.x + stop.width / 2f, y = it.y + pictureSize.toPx() / 2) }
        layout(width = area.width, height = area.height) {
            placeables.forEachIndexed { index, placeable -> placeable.place(corners[index]) }
        }
    }
}

private fun Modifier.listItem(index: Int) = semantics {
    traversalIndex = index.toFloat()
    collectionItemInfo = CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
}

// As large as the stops can get without scrolling at the default text size.
@Composable
private fun pictureSize(shape: PathShape, width: Dp, height: Dp): Dp {
    val label = LabelHeight * LocalDensity.current.fontScale
    val tallest =
        if (shape.isWide) {
            height / (1 + WIDE_SWING)
        } else {
            (height * 2 - StopGap * (shape.count - 1)) / (shape.count + 1)
        }
    val widest = if (shape.isWide) width / shape.count - StopGap - MarkOverhang * 2 else width / 2 - StopGap
    return minOf(a = tallest - label, b = widest, c = PictureMax).coerceAtLeast(PictureMin)
}

private data class RoadColors(val edge: Color, val locked: Color)

// A sandy road through the pictures. The part behind the last open stop stays pale.
private fun DrawScope.drawRoad(centers: List<Offset>, open: Int, colors: RoadColors, isWide: Boolean) {
    val width = RoadWidth.toPx()
    centers.zipWithNext().forEachIndexed { index, (from, to) ->
        val bend =
            Path().apply {
                moveTo(x = from.x, y = from.y)
                if (isWide) {
                    val middle = (from.x + to.x) / 2
                    cubicTo(x1 = middle, y1 = from.y, x2 = middle, y2 = to.y, x3 = to.x, y3 = to.y)
                } else {
                    val middle = (from.y + to.y) / 2
                    cubicTo(x1 = from.x, y1 = middle, x2 = to.x, y2 = middle, x3 = to.x, y3 = to.y)
                }
            }
        val isOpen = index < open
        drawPath(bend, colors.edge, style = Stroke(width + RoadEdge.toPx(), cap = StrokeCap.Round))
        drawPath(bend, if (isOpen) Butter else colors.locked, style = Stroke(width, cap = StrokeCap.Round))
        val dashes = PathEffect.dashPathEffect(floatArrayOf(width / 2, width / 2))
        drawPath(bend, colors.edge.copy(alpha = DASH_ALPHA), style = Stroke(DashWidth.toPx(), pathEffect = dashes))
    }
}

private data class StopLook(
    val stop: CampaignStop,
    val isOpen: Boolean,
    /** The furthest stop the player can visit. The robot waits there. */
    val isCurrent: Boolean,
    val stampDetails: Int,
    val pictureSize: Dp,
) {
    val isVisitable = isOpen && stop.isPlayable
}

@Composable
private fun JourneyStop(look: StopLook, onClick: () -> Unit, modifier: Modifier) {
    val locked = stringResource(R.string.campaign_locked)
    Surface(
        onClick = onClick,
        enabled = look.isVisitable,
        modifier =
            modifier.semantics { if (!look.isOpen) stateDescription = locked }.testTag("journey_stop_${look.stop.id}"),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            StopSticker(look)
            StopLabel(look)
        }
    }
}

@Composable
private fun StopSticker(look: StopLook) {
    Box(Modifier.padding(bottom = 4.dp)) {
        FramedPicture(look)
        if (!look.isOpen) LockMark(Modifier.align(Alignment.BottomEnd))
        if (look.isCurrent) {
            GuesserAvatar(Modifier.align(Alignment.BottomStart).offset(x = (-12).dp, y = 6.dp), size = 44.dp)
        }
        if (look.isVisitable) {
            CampaignStamp(
                look.stop.id,
                look.stampDetails,
                Modifier.align(Alignment.TopEnd).offset(x = 14.dp, y = (-4).dp).size(48.dp),
            )
        }
    }
}

// A frame in mustard makes the stop to visit stand out, also for children who cannot read its name.
@Composable
private fun FramedPicture(look: StopLook) {
    val shape = MaterialTheme.shapes.extraLarge
    val frame = if (look.isCurrent) CurrentFrame else 0.dp
    Surface(
        modifier = Modifier.size(look.pictureSize).comicShadow(shape, LocalDoodlePalette.current.shadow),
        shape = shape,
        color = if (look.isCurrent) Senf else MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        StopPicture(
            look.stop.id,
            Modifier.padding(frame)
                .fillMaxSize()
                .clip(MaterialTheme.shapes.large)
                .alpha(if (look.isOpen) 1f else LOCKED_ALPHA),
        )
    }
}

@Composable
private fun LockMark(modifier: Modifier) {
    Surface(
        modifier = modifier.offset(x = 6.dp, y = 4.dp).size(32.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = inkBorder(),
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.padding(6.dp))
    }
}

// The name on a small sign, so the road under it does not disturb the text.
@Composable
private fun StopLabel(look: StopLook) {
    val before = CampaignRoute.stops.getOrNull(CampaignRoute.stops.indexOf(look.stop) - 1)
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = stopName(look.stop.id),
                style = MaterialTheme.typography.titleSmall.syllableBreaks(),
                textAlign = TextAlign.Center,
            )
            if (!look.stop.isPlayable) {
                ComingLaterLabel()
            } else {
                Text(
                    text =
                        if (look.isOpen || before == null) {
                            stampProgress(look.stampDetails)
                        } else {
                            stringResource(R.string.campaign_unlocked_by, stopName(before.id))
                        },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
