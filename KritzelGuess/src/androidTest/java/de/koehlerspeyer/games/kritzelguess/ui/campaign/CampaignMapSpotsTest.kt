/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The small drawings on the map stay in sight between its signs and buttons. */
@OptIn(ExperimentalTestApi::class)
class CampaignMapSpotsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var look by mutableStateOf(StageLook())
    private lateinit var density: Density

    @Test
    fun signsHideNoDrawing() {
        val journey = FakeJourney()
        val stops = CampaignRoute.stops
        val finished = farmProgress(stops.flatMap { it.places }).copy(openedStops = stops.map { it.id }.toSet())
        journey.state = mapState(finished)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(look.size) then
                    DeviceConfigurationOverride.Locales(LocaleList(look.locale)),
            ) {
                density = LocalDensity.current
                KritzelGuessTheme {
                    // A new map for each look, so it starts at its lower end.
                    key(look) {
                        CampaignMapScreen(
                            state = journey.state,
                            actions = journey,
                            insets = WindowInsets(),
                            onBack = {},
                        )
                    }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val found =
            listOf(PHONE, PHONE_LANDSCAPE, TABLET).flatMap { size ->
                locales.flatMap { locale ->
                    compose.runOnIdle { look = StageLook(size, locale) }
                    hiddenDrawings().map { "${size.width} $locale: $it" }
                }
            }
        assertEquals(emptyList<String>(), found)
    }

    private fun hiddenDrawings(): List<String> {
        val screen = bounds("journey_map")
        val layout = density.mapLayout(screen.size, Rect(offset = screen.topLeft, size = screen.size))
        val scrolled = layout.size.height - screen.height
        val signs = CampaignRoute.stops.map { "journey_stop_${it.id}" }.associateWith(::bounds)
        val buttons = listOf("journey_back", "journey_continue").associateWith(::bounds)
        return layout.land.drawings.flatMap { (place, spot) ->
            // The edges of the room are mostly empty.
            val room = layout.area(spot.room).translate(translateX = 0f, translateY = -scrolled)
            val ink = room.deflate(room.height * EMPTY_EDGE)
            (signs + buttons).filterValues { it.overlaps(ink) }.keys.map { "$it hides $place" }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private companion object {
        const val EMPTY_EDGE = .2f
    }
}
