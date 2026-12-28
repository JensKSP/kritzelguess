/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalWindowInfo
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
import androidx.compose.ui.unit.dp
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
    // It plays once its window has the focus, so a window that opens over it at the start holds it back.
    var hasBeenFocused by remember(ceremony) { mutableStateOf(false) }
    CeremonyTimeline(
        ceremony = ceremony,
        elapsed = elapsed,
        isStarted = hasBeenFocused,
        isSkipped = isSkipped,
        sound = sound,
    )
    val advance = {
        if (isFinished) onClose() else isSkipped = true
    }
    FullScreenDialog(
        onDismissRequest = advance,
        properties =
            DialogProperties(
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        val isFocused = LocalWindowInfo.current.isWindowFocused
        LaunchedEffect(isFocused) { if (isFocused) hasBeenFocused = true }
        CeremonyEndEffect(
            isFinished = isFinished,
            isCovered = hasBeenFocused && !isFocused,
            onFinished = onFinished,
            onCovered = onClose,
        )
        // A replay on Home can outlast a short screen timeout; the recap may let the screen go dark.
        KeepScreenOnEffect(isOn = !isFinished)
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

// The end marks the levels as seen. Another dialog that opens over the ceremony takes the focus from its window: then
// it closes unseen and plays again once that dialog has gone. An end reached while covered counts once it shows again.
@Composable
private fun CeremonyEndEffect(isFinished: Boolean, isCovered: Boolean, onFinished: () -> Unit, onCovered: () -> Unit) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentOnCovered by rememberUpdatedState(onCovered)
    LaunchedEffect(key1 = isFinished, key2 = isCovered) {
        when {
            isCovered && !isFinished -> currentOnCovered()
            isFinished && !isCovered -> currentOnFinished()
        }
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

// Once started, runs the clock from frame to frame and starts each pin's cue and its haptic tap on time. Skipping
// stops the sound.
@Composable
private fun CeremonyTimeline(
    ceremony: BadgeCeremony,
    elapsed: MutableLongState,
    isStarted: Boolean,
    isSkipped: Boolean,
    sound: BadgeCeremonySound,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(key1 = ceremony, key2 = isStarted, key3 = isSkipped) {
        if (isSkipped) {
            sound.stop()
            elapsed.longValue = ceremony.durationMs
        } else if (isStarted) {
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
            sound.play(cue = cue, offsetMs = frame.pinMs - cue.cueMs)
        }
        if (!frame.isFinished && frame.pin > tapped && frame.pinMs >= cue.colorMs) {
            tapped = frame.pin
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    } while (!frame.isFinished)
}

@Composable
internal fun CeremonyScreen(scene: CeremonyScene, onTap: () -> Unit, onSkip: () -> Unit, onClose: () -> Unit) {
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
        Box(
            Modifier.fillMaxSize().windowInsetsPadding(gameInsets()).padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            StickerCard(Modifier.widthIn(max = CARD_MAX_WIDTH).heightIn(max = CARD_MAX_HEIGHT)) {
                CeremonyCard(scene = scene, flight = flight, onSkip = onSkip, onClose = onClose)
            }
        }
        CeremonyEffects(scene = scene, flight = flight, modifier = Modifier.fillMaxSize())
    }
}

// The headline is the ceremony's live region: TalkBack announces each pin, and at the end the whole ceremony.
@Composable
internal fun CeremonyHeadline(scene: CeremonyScene) {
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
