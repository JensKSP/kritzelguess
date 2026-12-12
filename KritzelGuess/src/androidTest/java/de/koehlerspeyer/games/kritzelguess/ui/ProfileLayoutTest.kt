/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The profile page in every language on a small phone, the Galaxy S25 and a tablet in both orientations: every badge
 * card and statistic stays inside the page and keeps its text inside its card, and a landscape tablet puts the hat
 * beside the badges.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var shown by mutableStateOf<ProfileCase?>(null)

    @Test
    fun pageFitsPhonesAndTablets() {
        compose.setContent {
            shown?.let { case ->
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(case.size.viewport) then
                        DeviceConfigurationOverride.FontScale(1f) then
                        DeviceConfigurationOverride.Locales(LocaleList(case.locale)),
                ) {
                    KritzelGuessTheme {
                        key(case) { ProfileScreen(profile = PROFILE, stats = STATS, onSave = { false }, onBack = {}) }
                    }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val problems =
            locales
                .flatMap { locale -> PageSize.entries.map { ProfileCase(locale = locale, size = it) } }
                .flatMap { case ->
                    shown = case
                    compose.waitForIdle()
                    problems(case)
                }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private fun problems(case: ProfileCase): List<String> {
        val page = compose.onNodeWithTag("profile_page").fetchSemanticsNode().layoutBounds()
        val cards =
            compose
                .onAllNodes(tagStartsWith("badge_") or tagStartsWith("stat_"), useUnmergedTree = true)
                .fetchSemanticsNodes()
        val outside = cards.mapNotNull { card ->
            val bounds = card.layoutBounds()
            "$case: ${card.tag} leaves the page"
                .takeIf {
                    bounds.left < page.left - TOLERANCE || bounds.right > page.right + TOLERANCE
                }
        }
        val spilled = cards.flatMap { card ->
            val bounds = card.layoutBounds()
            card.descendants().mapNotNull { child ->
                "$case: text in ${card.tag} spills out".takeUnless { bounds.inflate(TOLERANCE).contains(child) }
            }
        }
        val besides =
            if (case.size == PageSize.TABLET_LANDSCAPE) {
                val hat = compose.onNodeWithTag("profile_hat").fetchSemanticsNode().layoutBounds()
                val badge = compose.onNodeWithTag("badge_regular").fetchSemanticsNode().layoutBounds()
                listOfNotNull("$case: the hat is not beside the badges".takeIf { hat.right > badge.left })
            } else {
                emptyList()
            }
        return outside + spilled.distinct() + besides
    }

    private fun tagStartsWith(prefix: String) =
        SemanticsMatcher("test tag starts with $prefix") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
        }

    private companion object {
        const val TOLERANCE = 1f
        val PROFILE = PlayerProfile("Maximilian", PlayerSymbol.STAG)

        // Some earned, new and secret badges, so every kind of card and pin is on the page.
        val STATS =
            PlayerStats(
                badges = mapOf(Badge.REGULAR to 2, Badge.LIGHTNING to 3, Badge.FIRST_DOODLE to 1, Badge.COMEBACK to 1),
                unseen = emptyList(),
            )
    }
}

private val SemanticsNode.tag: String
    get() = config.getOrNull(SemanticsProperties.TestTag).orEmpty()

// Unclipped bounds: a child cut off by its card would otherwise look as if it fit.
private fun SemanticsNode.layoutBounds(): Rect {
    val coordinates = layoutInfo.coordinates
    return Rect(offset = coordinates.positionInRoot(), size = coordinates.size.toSize())
}

private fun SemanticsNode.descendants(): List<Rect> = children.flatMap { listOf(it.layoutBounds()) + it.descendants() }

private fun Rect.contains(other: Rect): Boolean =
    other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

private data class ProfileCase(val locale: String, val size: PageSize) {
    override fun toString() = "${size.name.lowercase()} [$locale]"
}

private enum class PageSize(val viewport: DpSize) {
    SMALL_PHONE(DpSize(width = 320.dp, height = 640.dp)),
    GALAXY_S25(DpSize(width = 360.dp, height = 697.dp)),
    TABLET_PORTRAIT(DpSize(width = 800.dp, height = 1232.dp)),
    TABLET_LANDSCAPE(DpSize(width = 1280.dp, height = 752.dp)),
}
