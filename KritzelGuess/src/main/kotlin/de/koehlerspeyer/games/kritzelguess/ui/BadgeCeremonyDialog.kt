/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.BadgeCeremony
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.game.CEREMONY_TAP_SKIP_AFTER_MS
import de.koehlerspeyer.games.kritzelguess.game.frameAt
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

/**
 * The badge ceremony over the whole screen: each pin is sketched, coloured, named and pinned on Player 1's hat in time
 * with its cue. A tap skips to the end, where all new pins are on the hat; Continue or a further tap closes it. Once it
 * has reached its end, [onFinished] marks its levels as seen. [standings] are the badges as earned, with every pin.
 */
@Composable
internal fun BadgeCeremonyDialog(
    ceremony: BadgeCeremony,
    standings: List<BadgeStanding>,
    sound: BadgeCeremonySound,
    onFinished: () -> Unit,
    onClose: () -> Unit,
) {
    val elapsed = remember(ceremony) { mutableLongStateOf(0L) }
    var isSkipped by remember(ceremony) { mutableStateOf(false) }
    val step by remember(ceremony) { derivedStateOf { ceremony.stepAt(elapsed.longValue) } }
    val isFinished = step.isFinished
    val currentOnFinished by rememberUpdatedState(onFinished)
    CeremonyTimeline(ceremony = ceremony, elapsed = elapsed, isSkipped = isSkipped, sound = sound)
    LaunchedEffect(isFinished) { if (isFinished) currentOnFinished() }
    val advance = {
        if (isFinished) onClose() else isSkipped = true
    }
    Dialog(
        onDismissRequest = advance,
        properties =
            DialogProperties(
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        CeremonyScreen(
            scene =
                CeremonyScene(
                    ceremony = ceremony,
                    step = step,
                    elapsed = elapsed,
                    standings = standings,
                    isMotionReduced = rememberMotionReduced(),
                ),
            onTap = { if (isFinished || elapsed.longValue >= CEREMONY_TAP_SKIP_AFTER_MS) advance() },
            onSkip = { isSkipped = true },
            onClose = onClose,
        )
    }
}

/** The parts of a frame that change the screen's content: a few times per pin rather than every frame. */
internal data class CeremonyStep(val pin: Int, val landed: Int, val isNamed: Boolean, val isFinished: Boolean)

private fun BadgeCeremony.stepAt(elapsedMs: Long): CeremonyStep {
    val frame = frameAt(elapsedMs)
    val isNamed = frame.pinMs >= pins[frame.pin].cue.nameMs
    return CeremonyStep(pin = frame.pin, landed = frame.landed, isNamed = isNamed, isFinished = frame.isFinished)
}

/** What every part of the ceremony screen draws from. [elapsed] changes every frame; only drawing reads it. */
internal class CeremonyScene(
    val ceremony: BadgeCeremony,
    val step: CeremonyStep,
    val elapsed: LongState,
    val standings: List<BadgeStanding>,
    val isMotionReduced: Boolean,
) {
    /** When each pin starts, in milliseconds from the ceremony's start. */
    val starts: List<Long> = ceremony.pins.runningFold(0L) { start, pin -> start + pin.cue.endMs }

    /** The current pin's time, read while drawing. */
    fun pinMs(): Long = elapsed.longValue - starts[step.pin]
}

// Runs the clock from frame to frame and starts each pin's cue and its haptic tap on time. Skipping stops the sound.
@Composable
private fun CeremonyTimeline(
    ceremony: BadgeCeremony,
    elapsed: MutableLongState,
    isSkipped: Boolean,
    sound: BadgeCeremonySound,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(ceremony, isSkipped) {
        if (isSkipped) {
            sound.stop()
            elapsed.longValue = ceremony.durationMs
        } else {
            sound.prepare(ceremony.pins.map { it.cue }.toSet())
            ceremony.runClock(elapsed, sound, haptics)
        }
    }
}

private suspend fun BadgeCeremony.runClock(
    elapsed: MutableLongState,
    sound: BadgeCeremonySound,
    haptics: HapticFeedback,
) {
    var cued = -1
    var tapped = -1
    val start = withFrameMillis { it } - elapsed.longValue
    do {
        elapsed.longValue = withFrameMillis { it } - start
        val frame = frameAt(elapsed.longValue)
        val cue = pins[frame.pin].cue
        if (!frame.isFinished && frame.pin > cued && frame.pinMs >= cue.cueMs) {
            cued = frame.pin
            sound.play(cue)
        }
        if (!frame.isFinished && frame.pin > tapped && frame.pinMs >= cue.colorMs) {
            tapped = frame.pin
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    } while (!frame.isFinished)
}

@Composable
private fun CeremonyScreen(scene: CeremonyScene, onTap: () -> Unit, onSkip: () -> Unit, onClose: () -> Unit) {
    val title = stringResource(R.string.badge_ceremony_title)
    val currentOnTap by rememberUpdatedState(onTap)
    val flight = remember { FlightPoints() }
    Box(
        Modifier.fillMaxSize()
            .background(Scrim)
            .semantics { paneTitle = title }
            .pointerInput(Unit) { detectTapGestures { currentOnTap() } }
            .testTag("badge_ceremony"),
    ) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.Center) {
            StickerCard(Modifier.widthIn(max = CARD_MAX_WIDTH).heightIn(max = CARD_MAX_HEIGHT)) {
                CeremonyCard(scene = scene, flight = flight, onSkip = onSkip, onClose = onClose)
            }
        }
        CeremonyEffects(scene = scene, flight = flight, modifier = Modifier.fillMaxSize())
    }
}

// Side by side on short, wide windows such as a phone held sideways; otherwise stacked.
@Composable
private fun ColumnScope.CeremonyCard(
    scene: CeremonyScene,
    flight: FlightPoints,
    onSkip: () -> Unit,
    onClose: () -> Unit,
) {
    BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth()) {
        val isSideBySide = maxWidth > maxHeight && maxHeight < SIDE_BY_SIDE_HEIGHT
        val buttons: @Composable () -> Unit = { CeremonyButtons(scene.step.isFinished, onSkip, onClose) }
        if (isSideBySide) {
            val hatWidth =
                minOf(a = maxWidth / 2, b = HAT_MAX_WIDTH, c = maxHeight * SIDE_HAT_HEIGHT_SHARE / HAT_ASPECT)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CeremonyHeadline(scene)
                    CeremonyStage(scene, flight, Modifier.weight(1f).fillMaxWidth())
                    PinText(scene)
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                    CeremonyHat(scene, flight, hatWidth)
                    buttons()
                }
            }
        } else {
            val hatWidth = minOf(a = maxWidth, b = HAT_MAX_WIDTH, c = maxHeight * HAT_HEIGHT_SHARE / HAT_ASPECT)
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CeremonyHeadline(scene)
                CeremonyStage(scene, flight, Modifier.weight(1f).fillMaxWidth())
                PinText(scene)
                CeremonyHat(scene, flight, hatWidth)
                buttons()
            }
        }
    }
}

// The headline is the ceremony's live region: TalkBack announces each pin, and at the end the whole ceremony.
@Composable
private fun CeremonyHeadline(scene: CeremonyScene) {
    val pin = scene.ceremony.pins[scene.step.pin]
    val text =
        when {
            scene.step.isFinished -> stringResource(R.string.badge_ceremony_done)
            pin.isUpgrade -> stringResource(R.string.badge_ceremony_upgrade, stringResource(pin.standing().levelLabel))
            else -> stringResource(R.string.badge_ceremony_new)
        }
    val announcement = listOf(text) + scene.announcedPins()
    Text(
        text = text,
        modifier =
            Modifier.fillMaxWidth()
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = announcement.joinToString(separator = "\n")
                }
                .testTag("ceremony_headline"),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = LocalDoodlePalette.current.aside,
        textAlign = TextAlign.Center,
    )
}

// The named pin while it is shown; at the end every pin and how many more joined the hat.
@Composable
private fun CeremonyScene.announcedPins(): List<String> {
    val shown =
        when {
            step.isFinished -> ceremony.pins
            step.isNamed -> listOf(ceremony.pins[step.pin])
            else -> emptyList()
        }
    val pins = shown.map { pin ->
        val level = if (pin.level.badge.isLevelled) stringResource(pin.standing().levelLabel) else null
        val reason = if (step.isFinished) null else pin.reason()
        listOfNotNull(stringResource(pin.level.badge.title), level, reason).joinToString(separator = ", ")
    }
    val more = ceremony.more.size.takeIf { step.isFinished && it > 0 }
    return pins + listOfNotNull(more?.let { stringResource(R.string.badge_ceremony_more, it) })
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

// System setting "Remove animations": pins fade onto the hat instead of flying, and nothing is thrown around.
@Composable
private fun rememberMotionReduced(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

private val Scrim = Ink.copy(alpha = .6f)
private val CARD_MAX_WIDTH = 560.dp
private val CARD_MAX_HEIGHT = 780.dp
private val HAT_MAX_WIDTH = 340.dp
private val SIDE_BY_SIDE_HEIGHT = 520.dp
private const val HAT_HEIGHT_SHARE = .3f
private const val SIDE_HAT_HEIGHT_SHARE = .6f
