/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toSize
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.InkAnchor
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignActions
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignUiState
import de.koehlerspeyer.games.kritzelguess.game.campaign.isOpen
import de.koehlerspeyer.games.kritzelguess.game.campaign.stopToContinue
import de.koehlerspeyer.games.kritzelguess.ui.rememberDoodleNames
import kotlin.math.roundToInt

/**
 * The map: one painted land with every place of the game and the road between them. The robot waits at the furthest one
 * that the player can visit. [insets] keep the signs and buttons away from the camera, while the land fills the whole
 * screen.
 */
@Composable
internal fun CampaignMapScreen(
    state: CampaignUiState,
    actions: CampaignActions,
    insets: WindowInsets,
    onBack: () -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().testTag("journey_map")) {
        val screen = Size(width = constraints.maxWidth.toFloat(), height = constraints.maxHeight.toFloat())
        val free = freePart(screen, insets)
        val layout = remember(screen, free, density) { density.mapLayout(screen, free) }
        JourneyLandscape(
            layout = layout,
            progress = state.progress,
            // Where the land is higher than the screen, the farm at the bottom shows first.
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollFromBelow(layout.size.height)),
            onStop = actions::openStop,
        )
        Box(Modifier.fillMaxSize().windowInsetsPadding(insets).padding(MapEdge)) {
            // On a low screen the castle is beside the title.
            val castle = layout.area(layout.land.stops.getValue(CASTLE).area)
            val room = with(density) { (castle.left - free.left).toDp() }
            val isBeside = castle.top - free.top < with(density) { TitleHeight.toPx() }
            Box(if (isBeside) Modifier.widthIn(max = room) else Modifier) {
                JourneyHeader(stringResource(R.string.campaign_title), onBack)
            }
            WayOn(state.progress, actions)
        }
    }
}

// One button leads on: to the first stop, back to the last one or to the one that opened after it.
@Composable
private fun BoxScope.WayOn(progress: CampaignProgress, actions: CampaignActions) {
    val next = progress.stopToContinue()
    val stop = next ?: CampaignRoute.stops.first()
    JourneyMainButton(
        JourneyAction(
            icon = Icons.Rounded.PlayArrow,
            label = stringResource(if (next == null) R.string.profile_welcome_confirm else R.string.campaign_continue),
            tag = "journey_continue",
            onClick = { actions.openStop(stop.id) },
        ),
        Modifier.align(AbsoluteAlignment.BottomRight)
            .widthIn(max = ButtonMaxWidth)
            .fillMaxWidth(BUTTON_SHARE)
            .padding(end = 4.dp, bottom = 4.dp),
    )
}

// The land with its signs. Screen readers read the places as a plain list in the order of the journey.
@Composable
private fun JourneyLandscape(
    layout: LandLayout,
    progress: CampaignProgress,
    modifier: Modifier,
    onStop: (String) -> Unit,
) {
    val stops = CampaignRoute.stops
    val current = stops.last { it == stops.first() || progress.isOpen(it) }
    val open = remember(progress) { stops.filter(progress::isOpen).map { it.id }.toSet() }
    val density = LocalDensity.current
    val letters = density.signLetters(layout)
    Box(modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        Box(
            Modifier.fillMaxWidth().requiredHeight(with(density) { layout.size.height.toDp() }).semantics {
                isTraversalGroup = true
                collectionInfo = CollectionInfo(rowCount = stops.size, columnCount = 1)
            },
            contentAlignment = AbsoluteAlignment.TopLeft,
        ) {
            LandBackground(
                layout,
                LandState(openStops = open, furthestStop = current.id),
                Modifier.fillMaxSize(),
            )
            SmallDrawings(layout, progress)
            stops
                .filter { it.id in open }
                .forEach { stop ->
                    PlaceTouchArea(layout.area(layout.land.stops.getValue(stop.id).area)) { onStop(stop.id) }
                }
            stops.forEachIndexed { index, stop ->
                key(stop.id) {
                    StopSign(
                        look = StopLook(stop = stop, progress = progress, letters = letters),
                        modifier =
                            Modifier.standingOn(layout.signFoot(stop.id, density), layout.free).semantics {
                                traversalIndex = index.toFloat()
                                collectionItemInfo =
                                    CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
                            },
                        onClick = { onStop(stop.id) },
                    )
                }
            }
            val robot = layout.point(layout.land.stops.getValue(current.id).robot)
            StandingRobot(
                height = with(density) { (layout.land.robotSize * layout.unit).toDp() },
                modifier = Modifier.standingOn(robot, layout.free),
            )
        }
    }
}

// A child touches the houses rather than the sign. Screen readers find the sign.
@Composable
private fun PlaceTouchArea(area: Rect, onTap: () -> Unit) {
    val room = area.roundToIntRect()
    val size = with(LocalDensity.current) { room.size.toSize().toDpSize() }
    Spacer(
        Modifier.absoluteOffset { room.topLeft }
            .size(size)
            .clearAndSetSemantics {}
            .pointerInput(onTap) { detectTapGestures { onTap() } },
    )
}

// The player's drawings where they live on the map, and the shapes of those that are still missing.
@Composable
private fun SmallDrawings(layout: LandLayout, progress: CampaignProgress) {
    val names = rememberDoodleNames()
    val rooms = remember(layout) { MapRooms(layout) }
    val contents =
        remember(progress) {
            CampaignRoute.stops.filter(progress::isOpen).flatMap {
                CampaignPicture(it, progress).visiblePlaces()
            }
        }
    Box(Modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = AbsoluteAlignment.TopLeft) {
        contents.forEach { content ->
            key(content.place.id) {
                ScenePlace(content = content, name = names.displayName(content.place.promptId), rooms = rooms)
            }
        }
    }
}

private class MapRooms(private val layout: LandLayout) : DrawingRooms {
    override val unit = layout.unit * SMALL_PEN
    override val thinnestLine = 1.dp

    override fun room(placeId: String) = layout.land.drawings[placeId]?.let { layout.area(it.room) }

    override fun anchor(placeId: String) = InkAnchor.Ground
}

// Places something with its lower edge on [foot] and keeps it inside the [free] part of the screen.
private fun Modifier.standingOn(foot: Offset, free: Rect) = layout { measurable, _ ->
    val content = measurable.measure(Constraints(maxWidth = free.width.roundToInt()))
    val left = foot.x - content.width / 2f
    val x = left.coerceIn(minimumValue = free.left, maximumValue = free.right - content.width)
    layout(width = content.width, height = content.height) {
        content.place(x = x.roundToInt(), y = (foot.y - content.height).roundToInt())
    }
}

// On its side, a phone shows the wide land. A window that is too small for that shows the tall one and scrolls.
internal fun Density.mapLayout(screen: Size, free: Rect): LandLayout {
    val wide = LandLayout(WideMap, screen, free)
    if (free.width > free.height && wide.unit >= SMALLEST_WIDE * density) return wide
    val smallest = TallMap.window.height * SMALLEST_TALL * density * signScale
    val more = (smallest - free.height).coerceAtLeast(0f)
    return LandLayout(
        TallMap,
        size = screen.copy(height = screen.height + more),
        free = free.copy(bottom = free.bottom + more),
    )
}

private fun LandLayout.signFoot(stopId: String, density: Density): Offset {
    val stop = land.stops.getValue(stopId)
    return point(if (unit < FLAT_BELOW * density.density) stop.flatSign else stop.sign)
}

// The land is a picture, so its signs grow only a little with large text. The same words are on the next screen.
private val Density.signScale
    get() = fontScale.coerceIn(minimumValue = 1f, maximumValue = LARGEST_TEXT)

private fun Density.signLetters(layout: LandLayout) =
    (layout.land.letters * layout.unit)
        .toDp()
        .coerceIn(minimumValue = SmallestLetters, maximumValue = LargestLetters)
        .times(signScale)
        .toSp()

private val MapEdge = 10.dp
private val TitleHeight = 44.dp
private val ButtonMaxWidth = 300.dp
private const val BUTTON_SHARE = .58f
private val SmallestLetters = 12.5.dp
private val LargestLetters = 24.dp
private const val LARGEST_TEXT = 1.3f

// Pixels of one unit at a density of 1.
private const val SMALLEST_WIDE = .44f
private const val SMALLEST_TALL = .9f
private const val FLAT_BELOW = .65f

// The pen of a small drawing in relation to one in a scene.
private const val SMALL_PEN = .55f
