/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.BadgeLevel
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.game.CeremonyPin
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import kotlin.math.roundToInt

/** The pin as the ceremony earned it. */
internal fun CeremonyPin.standing(): BadgeStanding = level.standing()

private fun BadgeLevel.standing(): BadgeStanding =
    BadgeStanding(badge = badge, level = level, progress = 0, isNew = true)

/**
 * The hat with the pins that have [landed]: pins still to come wear their previous level, which is none for a new pin.
 * At the end every pin is on it, the further ones included.
 */
internal fun CeremonyScene.hatStandings(landed: Int = step.landed): List<BadgeStanding> {
    if (step.isFinished && landed >= ceremony.pins.size) return standings
    val pending = ceremony.pins.drop(landed).map { it.level } + ceremony.more
    val before = pending.associate { it.badge to it.previous }
    return standings.map { standing -> before[standing.badge]?.let { standing.copy(level = it) } ?: standing }
}

/** The current pin, big, or at the end the pins of this ceremony in a list. */
@Composable
internal fun CeremonyStage(scene: CeremonyScene, flight: FlightPoints, modifier: Modifier) {
    if (scene.step.isFinished) {
        Recap(scene, modifier)
        return
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // At least the smallest pin where the width allows, so a narrow window does not shrink it further.
        val byWidth = (maxWidth * STAGE_WIDTH_SHARE).coerceAtLeast(minOf(a = MIN_PIN_SIZE, b = maxWidth))
        // The sketch pencil reaches above the pin's rim; the stage keeps that room free of the headline.
        val size = minOf(a = maxHeight / (1 + PENCIL_SHARE), b = byWidth, c = PIN_MAX_SIZE)
        Box(Modifier.padding(top = size * PENCIL_SHARE)) { key(scene.step.pin) { PinOnStage(scene, flight, size) } }
    }
}

@Composable
private fun PinOnStage(scene: CeremonyScene, flight: FlightPoints, size: Dp) {
    val pin = scene.ceremony.pins[scene.step.pin]
    val cue = pin.cue
    val isReduced = scene.isMotionReduced
    Box(
        // The whole pin, also where the card's scroll clips it.
        Modifier.size(size)
            .onGloballyPositioned { flight.stage = Rect(offset = it.positionInRoot(), size = it.size.toSize()) }
            .testTag("ceremony_pin"),
        contentAlignment = Alignment.Center,
    ) {
        PinBeforeColour(scene, pin, size)
        BadgePin(
            standing = pin.standing(),
            size = size,
            modifier =
                Modifier.graphicsLayer {
                    val ms = scene.pinMs().toFloat()
                    alpha = cue.colouredAlpha(ms, isReduced)
                    scaleX = 1f + POP_SCALE * cue.pop(ms, isReduced)
                    scaleY = scaleX
                },
        )
    }
}

// Before the colour: the sketch of a new pin, or the pin at its previous level for an upgrade.
@Composable
private fun PinBeforeColour(scene: CeremonyScene, pin: CeremonyPin, size: Dp) {
    val cue = pin.cue
    val isReduced = scene.isMotionReduced
    Box(Modifier.graphicsLayer { alpha = cue.sketchAlpha(scene.pinMs().toFloat(), isReduced) }) {
        if (pin.isUpgrade) {
            BadgePin(pin.standing().copy(level = pin.level.previous), size)
        } else {
            PinSketch(
                badge = pin.level.badge,
                size = size,
                outline = LocalDoodlePalette.current.outline,
                isMotionReduced = isReduced,
            ) {
                scene.pinMs().toFloat().progressIn(0f..cue.colorMs.toFloat())
            }
        }
    }
}

/** The name, level and reason of the current pin. TalkBack hears them through the headline instead. */
@Composable
internal fun PinText(scene: CeremonyScene) {
    if (scene.step.isFinished) return
    val pin = scene.ceremony.pins[scene.step.pin]
    val isNamed = scene.step.isNamed
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = if (isNamed) 1f else 0f }.clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(pin.level.badge.title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (pin.level.badge.isLevelled) {
            Text(stringResource(pin.standing().levelLabel), style = MaterialTheme.typography.labelLarge)
        }
        Text(
            text = pin.reason(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What earned the pin: the reached goal of a levelled badge, the feat of a one-time badge. */
@Composable
internal fun CeremonyPin.reason(): String {
    val badge = level.badge
    val rule = stringResource(badge.rule)
    return if (badge.isLevelled) {
        stringResource(R.string.badge_ceremony_goal, rule, badge.goals[level.level - 1])
    } else {
        rule
    }
}

@Composable
private fun Recap(scene: CeremonyScene, modifier: Modifier) {
    Column(
        // TalkBack hears the recap through the headline. A tag chained after this would be cleared with the rest.
        modifier.clearAndSetSemantics { testTag = "ceremony_recap" },
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The rows share one left edge, so the pins line up under each other.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            scene.ceremony.pins.forEach { pin ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BadgePin(pin.standing(), RECAP_PIN_SIZE)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(stringResource(pin.level.badge.title), style = MaterialTheme.typography.titleSmall)
                        if (pin.level.badge.isLevelled) {
                            Text(
                                text = stringResource(pin.standing().levelLabel),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
        if (scene.ceremony.more.isNotEmpty()) {
            Text(
                text = stringResource(R.string.badge_ceremony_more, scene.ceremony.more.size),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** Crayon shavings on the first hit and the pin's flight to the hat, drawn over the card. */
@Composable
internal fun CeremonyEffects(scene: CeremonyScene, flight: FlightPoints, modifier: Modifier) {
    if (scene.step.isFinished || scene.isMotionReduced) return
    val stage = flight.stage?.takeUnless { it.isEmpty } ?: return
    val pin = scene.ceremony.pins[scene.step.pin]
    val cue = pin.cue
    val burst = remember(pin) { ConfettiBurst(seed = pin.level.badge.ordinal) }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            with(burst) { draw(origin = stage.center, ageMs = scene.pinMs() - cue.colorMs) }
        }
        val size = with(LocalDensity.current) { stage.width.toDp() }
        val hop = with(LocalDensity.current) { HOP.toPx() }
        BadgePin(
            standing = pin.standing(),
            size = size,
            modifier =
                // Measured from the screen's left edge, in either layout direction.
                Modifier.align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset {
                        val share = scene.pinMs().toFloat().progressIn(cue.liftMs.toFloat()..cue.landMs.toFloat())
                        val at =
                            flightPosition(
                                from = stage.center,
                                to = flight.landing(scene) ?: stage.center,
                                share = share,
                                hop = hop,
                            )
                        IntOffset(x = (at.x - stage.width / 2).roundToInt(), y = (at.y - stage.height / 2).roundToInt())
                    }
                    .graphicsLayer {
                        val ms = scene.pinMs()
                        alpha = if (ms >= cue.liftMs && ms < cue.landMs) 1f else 0f
                        val share = easeInOut(ms.toFloat().progressIn(cue.liftMs.toFloat()..cue.landMs.toFloat()))
                        val landed = flight.hatWidth * HAT_PIN_SHARE / stage.width
                        scaleX = 1f + (landed - 1f) * share
                        scaleY = scaleX
                    },
        )
    }
}

private val PIN_MAX_SIZE = 200.dp
internal val MIN_PIN_SIZE = 96.dp

/** The pencil's size as a share of the pin it sketches. */
internal const val PENCIL_SHARE = .26f

/** The least height of a pin's stage: the smallest pin and the pencil above it. */
internal val MIN_STAGE_HEIGHT = MIN_PIN_SIZE * (1 + PENCIL_SHARE)
private val RECAP_PIN_SIZE = 40.dp
private val HOP = 48.dp
internal const val STAGE_WIDTH_SHARE = .6f
private const val POP_SCALE = .25f
