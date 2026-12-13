/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R

/**
 * The card's parts, side by side on short, wide windows such as a phone held sideways, otherwise stacked. Where large
 * text leaves the pin too little room, the parts scroll instead of squeezing the pin or clipping the buttons.
 */
@Composable
internal fun ColumnScope.CeremonyCard(
    scene: CeremonyScene,
    flight: FlightPoints,
    onSkip: () -> Unit,
    onClose: () -> Unit,
) {
    BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth()) {
        // Each pin and the recap start scrolled to the top, so a new pin never plays out of view.
        val scrollKey = scene.step.pin to scene.step.isFinished
        val isSideBySide = maxWidth > maxHeight && maxHeight < SIDE_BY_SIDE_HEIGHT && maxWidth >= SIDE_BY_SIDE_WIDTH
        val viewport = maxHeight
        val stage: @Composable () -> Unit = { CeremonyStage(scene, flight, Modifier.fillMaxWidth()) }
        val buttons: @Composable () -> Unit = { CeremonyButtons(scene.step.isFinished, onSkip, onClose) }
        if (isSideBySide) {
            val hatWidth =
                minOf(a = maxWidth / 2, b = HAT_MAX_WIDTH, c = maxHeight * SIDE_HAT_HEIGHT_SHARE / HAT_ASPECT)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP)) {
                CeremonyStack(
                    viewport = viewport,
                    isStageGrowing = scene.step.isFinished,
                    modifier = Modifier.weight(1f).verticalScroll(key(scrollKey) { rememberScrollState() }),
                    parts = CeremonyParts(top = { CeremonyHeadline(scene) }, stage = stage) { PinText(scene) },
                )
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(key(scrollKey) { rememberScrollState() }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(STACK_GAP, Alignment.CenterVertically),
                ) {
                    CeremonyHat(scene, flight, hatWidth)
                    buttons()
                }
            }
        } else {
            val hatWidth = minOf(a = maxWidth, b = HAT_MAX_WIDTH, c = maxHeight * HAT_HEIGHT_SHARE / HAT_ASPECT)
            CeremonyStack(
                viewport = viewport,
                isStageGrowing = scene.step.isFinished,
                modifier = Modifier.fillMaxWidth().verticalScroll(key(scrollKey) { rememberScrollState() }),
                parts =
                    CeremonyParts(top = { CeremonyHeadline(scene) }, stage = stage) {
                        PinText(scene)
                        CeremonyHat(scene, flight, hatWidth)
                        buttons()
                    },
            )
        }
    }
}

/** What a [CeremonyStack] stacks: the parts above the stage, the stage, and the parts below it. */
private data class CeremonyParts(
    val top: @Composable () -> Unit,
    val stage: @Composable () -> Unit,
    val bottom: @Composable () -> Unit,
)

// Stacks the parts, centred, with a gap between any two. The stage gets the height the others leave of the viewport,
// but never less than the pin needs; then the stack is taller than the viewport and its scroll shows the rest. A
// growing stage, the recap, may also be taller than that share.
@Composable
private fun CeremonyStack(viewport: Dp, isStageGrowing: Boolean, modifier: Modifier, parts: CeremonyParts) {
    Layout(contents = listOf(parts.top, parts.stage, parts.bottom), modifier = modifier) { slots, constraints ->
        val (above, stages, below) = slots
        val gap = STACK_GAP.roundToPx()
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val tops = above.map { it.measure(loose) }
        val bottoms = below.map { it.measure(loose) }
        val gaps = gap * (above.size + stages.size + below.size - 1).coerceAtLeast(0)
        val share =
            (viewport.roundToPx() - gaps - (tops + bottoms).sumOf { it.height }).coerceAtLeast(
                MIN_STAGE_HEIGHT.roundToPx(),
            )
        val stageConstraints =
            Constraints(
                maxWidth = width,
                minHeight = share,
                maxHeight = if (isStageGrowing) Constraints.Infinity else share,
            )
        val placeables = tops + stages.map { it.measure(stageConstraints) } + bottoms
        val height = gaps + placeables.sumOf { it.height }
        layout(width, height.coerceIn(minimumValue = constraints.minHeight, maximumValue = constraints.maxHeight)) {
            var y = 0
            placeables.forEach { part ->
                part.placeRelative(x = (width - part.width) / 2, y = y)
                y += part.height + gap
            }
        }
    }
}

@Composable
private fun CeremonyHat(scene: CeremonyScene, flight: FlightPoints, width: Dp) {
    val worn = scene.hatStandings()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ProfileHat(
            standings = worn,
            modifier = Modifier.width(width).reportHat(flight),
            isEmptyNoteShown = false,
            hatTag = "ceremony_hat",
        )
        Text(
            text = stringResource(R.string.profile_badge_count, worn.count { it.isEarned }, worn.size),
            modifier = Modifier.testTag("ceremony_badge_count"),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun CeremonyButtons(isFinished: Boolean, onSkip: () -> Unit, onClose: () -> Unit) {
    if (isFinished) {
        Button(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp).testTag("ceremony_continue")) {
            Text(stringResource(R.string.badge_ceremony_continue))
        }
    } else {
        TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp).testTag("ceremony_skip")) {
            Text(stringResource(R.string.skip))
        }
    }
}

private val STACK_GAP = 8.dp
private val HAT_MAX_WIDTH = 340.dp
private val SIDE_BY_SIDE_HEIGHT = 520.dp
private val COLUMN_GAP = 16.dp

// Side by side only where the stage's column can hold the smallest pin.
private val SIDE_BY_SIDE_WIDTH = MIN_PIN_SIZE / STAGE_WIDTH_SHARE * 2 + COLUMN_GAP
private const val HAT_HEIGHT_SHARE = .3f
private const val SIDE_HAT_HEIGHT_SHARE = .6f
