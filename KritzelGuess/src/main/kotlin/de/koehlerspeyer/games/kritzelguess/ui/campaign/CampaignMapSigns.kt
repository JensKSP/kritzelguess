/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.maxStars
import de.koehlerspeyer.games.kritzelguess.game.campaign.picturesIn
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.DoodlePen
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.syllableBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

/** A wooden sign beside the road with the name of a stop and how far the player has come there. */
@Composable
internal fun StopSign(look: StopLook, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val locked = stringResource(R.string.campaign_locked)
    Column(
        // Everything on the map keeps its colours in the dark theme, like a picture.
        modifier
            .clickable(enabled = look.isOpen, role = Role.Button, onClick = onClick)
            .semantics { if (!look.isOpen) stateDescription = locked }
            .testTag("journey_stop_${look.stop.id}")
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Surface(shape = BoardShape, color = Board, contentColor = Ink, border = BorderStroke(2.dp, Holzbraun)) {
            BoardContent(look)
        }
        Spacer(Modifier.size(width = 7.dp, height = 9.dp).background(Holzbraun))
    }
}

@Composable
private fun BoardContent(look: StopLook) {
    val letters = with(LocalDensity.current) { look.letters.toDp() }
    Row(
        Modifier.padding(horizontal = letters * BOARD_SIDES, vertical = letters * BOARD_ENDS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(letters * BOARD_GAP),
    ) {
        if (!look.isOpen) PadLock(letters * LOCK_LETTERS)
        // A long name wraps above the counts, so the board of an open stop hides none of the drawings beside it.
        val width =
            if (look.isOpen) Modifier.width(IntrinsicSize.Min) else Modifier.widthIn(max = letters * NAME_LETTERS)
        Column(width, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stopName(look.stop.id),
                style = signStyle(look.letters).syllableBreaks(),
                textAlign = TextAlign.Center,
            )
            if (look.isOpen) PlaceCount(look, letters * COUNT_LETTERS)
        }
    }
}

@Composable
private fun signStyle(letters: TextUnit): TextStyle =
    MaterialTheme.typography.titleSmall.copy(fontSize = letters, lineHeight = letters * LINE_LETTERS)

// How many pictures are there, with the pin of the stop once none is missing, and how many stars.
@Composable
private fun PlaceCount(look: StopLook, size: Dp) {
    val (stop, progress) = look
    val pictures = progress.picturesIn(stop)
    val stars = progress.stars(stop)
    val description =
        stringResource(R.string.campaign_pictures, pictures, stop.places.size) +
            ", " +
            stringResource(R.string.campaign_stars, stars, stop.maxStars)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(size * COUNT_GAP),
    ) {
        val style = signStyle(look.letters * COUNT_LETTERS)
        if (pictures == stop.places.size) {
            StopPin(stop, progress, size * PIN_SHARE)
        } else {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(size))
        }
        Text("$pictures/${stop.places.size}", style = style)
        Spacer(Modifier.width(size * COUNT_SPACE))
        GoldenStar(size * COUNT_STAR)
        Text("$stars/${stop.maxStars}", style = style)
    }
}

@Composable
private fun PadLock(height: Dp) {
    Canvas(Modifier.size(width = height * LOCK_WIDTH / LOCK_HEIGHT, height = height)) {
        scale(size.height / LOCK_HEIGHT, pivot = Offset.Zero) {
            translate(left = LOCK_WIDTH / 2, top = LOCK_TOP) { LockLayers.forEach { drawLayer(it) } }
        }
    }
}

private val LockLayers by lazy {
    listOf(
        DoodleLayer("M-5,-1 V-5 a5,5 0 0 1 10,0 V-1", pen = DoodlePen(2.2f)),
        DoodleLayer(
            "M-7,-1.5 h14 v9 q0,2 -2,2 h-10 q-2,0 -2,-2 Z",
            fill = Senf,
            pen = DoodlePen(1.4f),
        ),
    )
}

private val BoardShape = RoundedCornerShape(4.dp)
private val Board = Color(0xFFF3DFB4)
internal val DoneGreen = Color(0xFF3F7A4B)

// Everything on a board is as large as its letters demand.
private const val BOARD_SIDES = .55f
private const val BOARD_ENDS = .22f
private const val BOARD_GAP = .45f
private const val LOCK_LETTERS = 1.25f
private const val COUNT_LETTERS = .84f
private const val LINE_LETTERS = 1.15f
private const val PIN_SHARE = 1.9f
private const val COUNT_GAP = .2f
private const val COUNT_SPACE = .3f
private const val COUNT_STAR = 1.1f

// A longer name of a locked stop takes a second line.
private const val NAME_LETTERS = 9.5f
private const val LOCK_WIDTH = 16f
private const val LOCK_HEIGHT = 22.5f
private const val LOCK_TOP = 11.8f
