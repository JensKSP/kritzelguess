/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.DarkMode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.ui.FakePromptSpeaker
import de.koehlerspeyer.games.kritzelguess.ui.LocalPromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.PromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme

/** The free area of a Galaxy S25 between its system bars. */
internal val PHONE = DpSize(width = 360.dp, height = 697.dp)
internal val PHONE_LANDSCAPE = DpSize(width = 697.dp, height = 344.dp)
internal val TABLET = DpSize(width = 1200.dp, height = 720.dp)

/** How a test shows the journey. */
internal data class StageLook(
    val size: DpSize = PHONE,
    val locale: String = "en",
    val fontScale: Float = 1f,
    val isDark: Boolean = false,
    val direction: LayoutDirection = LayoutDirection.Ltr,
)

/** A text of the app in the language of this look, whatever the device speaks. */
internal fun StageLook.text(id: Int, word: String? = null): String {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val configuration = Configuration(context.resources.configuration)
    configuration.setLocales(android.os.LocaleList.forLanguageTags(locale))
    return context.createConfigurationContext(configuration).getString(id, word)
}

/** The whole journey on a window of the given size, with a voice for its words. */
@OptIn(ExperimentalTestApi::class)
@Composable
internal fun JourneyStage(
    journey: FakeJourney,
    look: StageLook = StageLook(),
    speaker: FakePromptSpeaker = FakePromptSpeaker(),
    onHome: () -> Unit = {},
) {
    DeviceConfigurationOverride(
        DeviceConfigurationOverride.ForcedSize(look.size) then
            DeviceConfigurationOverride.FontScale(look.fontScale) then
            DeviceConfigurationOverride.DarkMode(look.isDark) then
            DeviceConfigurationOverride.Locales(LocaleList(look.locale)) then
            DeviceConfigurationOverride.LayoutDirection(look.direction),
    ) {
        CompositionLocalProvider(LocalPromptVoice provides PromptVoice(speaker)) {
            KritzelGuessTheme {
                CampaignRoute(state = journey.state, document = journey.document, actions = journey, onHome = onHome)
            }
        }
    }
}
