/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.campaign.JourneyDoorPicture
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

private val DOORS_MAX_WIDTH = 560.dp
private val DOOR_GAP = 14.dp
private val SHORT_DOOR_GAP = 10.dp
private val SMALLEST_TITLE = 15.sp
private const val JOURNEY_PICTURE_RATIO = 2.15f
private const val SHORT_JOURNEY_PICTURE_RATIO = 2.9f
private const val DISABLED_DOOR_ALPHA = .5f

/**
 * The ways to play, from the biggest to the smallest door: the picture journey, the game across several devices and the
 * quick game on this one. On a [isShort] phone the picture on the first door is flatter and the doors are closer
 * together, so all doors fit without scrolling.
 */
@Composable
internal fun HomeDoors(state: GameState, actions: HomeActions, isShort: Boolean = false, onQuickGame: () -> Unit) {
    Column(
        // The shadows of the doors stay inside.
        Modifier.widthIn(max = DOORS_MAX_WIDTH).fillMaxWidth().padding(end = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isShort) SHORT_DOOR_GAP else DOOR_GAP),
    ) {
        // A started quick game may still wait for the model, and the journey must not open over that game.
        JourneyDoor(actions.journey, isLoading = state.isLoading, isShort = isShort)
        TogetherDoor(actions.onTogether)
        QuickGameDoor(onQuickGame)
        DemoNotice(state.isDemo, centered = true)
    }
}

/** How a door looks, and the [tag] that tests find it by. */
internal data class DoorLook(val tag: String, val color: Color, val isEnabled: Boolean = true)

/** A big button like a sticker on the page. */
@Composable
internal fun HomeDoor(look: DoorLook, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Surface(
        onClick = onClick,
        enabled = look.isEnabled,
        modifier =
            Modifier.fillMaxWidth()
                .alpha(if (look.isEnabled) 1f else DISABLED_DOOR_ALPHA)
                .comicShadow(shape, LocalDoodlePalette.current.shadow, 5.dp)
                .testTag(look.tag),
        shape = shape,
        color = look.color,
        border = inkBorder(),
        content = content,
    )
}

// The last open stop as the player left it, so the journey continues where the picture is.
@Composable
private fun JourneyDoor(journey: HomeJourney, isLoading: Boolean, isShort: Boolean) {
    val look = DoorLook(tag = "play", color = MaterialTheme.colorScheme.primary, isEnabled = !isLoading)
    HomeDoor(look, onClick = journey.onOpen) {
        Column {
            val ratio = if (isShort) SHORT_JOURNEY_PICTURE_RATIO else JOURNEY_PICTURE_RATIO
            JourneyDoorPicture(journey.progress, Modifier.fillMaxWidth().aspectRatio(ratio))
            Spacer(Modifier.fillMaxWidth().height(2.dp).background(LocalDoodlePalette.current.outline))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                if (isLoading) {
                    LoadingMark()
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(PLAY_ICON))
                }
                Text(stringResource(R.string.play), style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

// Takes the place of the Play icon, so nothing moves once the model is ready.
@Composable
private fun LoadingMark() {
    val loading = stringResource(R.string.loading)
    CircularProgressIndicator(
        modifier = Modifier.size(PLAY_ICON).padding(4.dp).semantics { stateDescription = loading },
        color = LocalContentColor.current,
    )
}

private val PLAY_ICON = 34.dp

// Loden green, like the jackets at a village fair. Three players with their own devices show what it is about.
@Composable
private fun TogetherDoor(onClick: () -> Unit) {
    HomeDoor(DoorLook(tag = "play_together", color = MaterialTheme.colorScheme.tertiary), onClick) {
        Row(
            Modifier.heightIn(min = 96.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PlayersWithDevices()
            DoorText(title = stringResource(R.string.mp_play_together), hint = stringResource(R.string.together_hint))
        }
    }
}

/** A door's name above a few words about it. A long word gets smaller letters rather than a break. */
@Composable
internal fun RowScope.DoorText(title: String, hint: String) {
    BoxWithConstraints(Modifier.weight(1f)) {
        val width = maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style =
                    wordFittingStyle(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        width = width,
                        smallest = SMALLEST_TITLE,
                    ),
            )
            Text(text = hint, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PlayersWithDevices() {
    Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(PlayerSymbol.HAT, PlayerSymbol.STAG, PlayerSymbol.PRETZEL).forEachIndexed { seat, symbol ->
            Surface(
                modifier = Modifier.size(width = 38.dp, height = 62.dp).rotate((seat - 1) * DEVICE_TILT_DEGREES),
                shape = RoundedCornerShape(9.dp),
                color = Paper,
                border = inkBorder(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PlayerAvatar(name = "", seat = seat, symbol = symbol, status = null, size = 28.dp)
                }
            }
        }
    }
}

private const val DEVICE_TILT_DEGREES = 5f

@Composable
private fun QuickGameDoor(onClick: () -> Unit) {
    HomeDoor(DoorLook(tag = "quick_game", color = MaterialTheme.colorScheme.secondaryContainer), onClick) {
        Row(
            Modifier.heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(30.dp))
            Text(stringResource(R.string.quick_game), style = MaterialTheme.typography.titleLarge)
        }
    }
}
