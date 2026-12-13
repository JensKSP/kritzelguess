/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeLevel
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.badgeCeremony
import de.koehlerspeyer.games.kritzelguess.game.badgeStandings
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The ceremony card on a small phone with 200 % text, the Galaxy S25, phones held sideways and a tablet, in English and
 * German. The pin keeps its room, and the buttons and the recap stay reachable. Where nothing needs to scroll, the
 * buttons show without scrolling.
 */
@OptIn(ExperimentalTestApi::class)
class BadgeCeremonyLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var shown by mutableStateOf<CeremonyCase?>(null)

    @Test
    fun cardKeepsPinAndButtonsInReach() {
        compose.setContent {
            shown?.let { case ->
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(case.size.viewport) then
                        DeviceConfigurationOverride.FontScale(case.size.fontScale) then
                        DeviceConfigurationOverride.Locales(LocaleList(case.locale)),
                ) {
                    KritzelGuessTheme {
                        key(case) { CeremonyScreen(scene = case.scene(), onTap = {}, onSkip = {}, onClose = {}) }
                    }
                }
            }
        }
        val cases =
            listOf("en", "de").flatMap { locale ->
                CeremonySize.entries.flatMap { size ->
                    listOf(false, true).map { CeremonyCase(locale = locale, size = size, isFinished = it) }
                }
            }
        cases.forEach { case ->
            shown = case
            compose.waitForIdle()
            check(case)
        }
    }

    private fun check(case: CeremonyCase) {
        val button = if (case.isFinished) "ceremony_continue" else "ceremony_skip"
        if (case.size.isFitting) {
            // Nothing to scroll: the button shows as the card opens.
            compose.onNodeWithTag(button).assertIsDisplayed()
        }
        if (case.isFinished) {
            compose.onNodeWithTag("ceremony_recap", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        } else {
            val pin = compose.onNodeWithTag("ceremony_pin", useUnmergedTree = true).fetchSemanticsNode()
            val height = with(pin.layoutInfo.density) { pin.size.height.toDp() }
            assertTrue("$case: the pin is only $height high", height >= MIN_PIN_HEIGHT)
        }
        compose.onNodeWithTag(button).performScrollTo().assertIsDisplayed()
    }
}

private data class CeremonyCase(val locale: String, val size: CeremonySize, val isFinished: Boolean)

private fun CeremonyCase.scene(): CeremonyScene {
    val ceremony = requireNotNull(badgeCeremony(UNSEEN))
    val step =
        if (isFinished) {
            CeremonyStep(
                pin = ceremony.pins.lastIndex,
                landed = ceremony.pins.size,
                isNamed = true,
                isFinished = true,
            )
        } else {
            CeremonyStep(pin = 0, landed = 0, isNamed = true, isFinished = false)
        }
    return CeremonyScene(
        ceremony = ceremony,
        step = step,
        elapsed = mutableLongStateOf(if (isFinished) ceremony.durationMs else NAMED_MS),
        standings = STATS.badgeStandings(),
        isMotionReduced = false,
    )
}

private enum class CeremonySize(val viewport: DpSize, val fontScale: Float = 1f, val isFitting: Boolean = false) {
    SMALL_LARGE_TEXT(DpSize(width = 320.dp, height = 480.dp), fontScale = 2f),
    GALAXY_S25(DpSize(width = 360.dp, height = 697.dp), isFitting = true),
    PHONE_SIDEWAYS(DpSize(width = 697.dp, height = 360.dp), isFitting = true),
    PHONE_SIDEWAYS_LARGE_TEXT(DpSize(width = 697.dp, height = 360.dp), fontScale = 2f),
    // A narrow window, as in split screen.
    NARROW(DpSize(width = 220.dp, height = 480.dp)),
    // Short and wide, but too narrow for two columns.
    SMALL_SIDEWAYS(DpSize(width = 360.dp, height = 320.dp)),
    TABLET_LANDSCAPE(DpSize(width = 1280.dp, height = 752.dp), isFitting = true),
}

// Speed Sweep has the longest reason; the levelled Lightning adds its level line.
private val UNSEEN =
    listOf(
        BadgeLevel(Badge.SPEED_SWEEP, 1),
        BadgeLevel(Badge.LIGHTNING, 1),
        BadgeLevel(Badge.FULL_HOUSE, 1),
        BadgeLevel(Badge.PHOTO_FINISH, 1),
        BadgeLevel(Badge.REGULAR, 2),
    )
private val STATS = PlayerStats(badges = UNSEEN.associate { it.badge to it.level }, unseen = UNSEEN)
private const val NAMED_MS = 6_000L
private val MIN_PIN_HEIGHT = 95.dp
