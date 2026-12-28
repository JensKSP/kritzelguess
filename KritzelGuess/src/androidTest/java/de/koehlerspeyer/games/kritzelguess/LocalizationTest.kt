/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.LocaleConfig
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.AppLanguage
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalizationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var originalLanguage: String? = null

    @After
    fun restoreLanguage() {
        originalLanguage?.let { tag -> compose.runOnIdle { AppLanguage.select(compose.activity, tag) } }
    }

    @Test
    fun completeLocalizedResources() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val expected =
            listOf(
                Triple(first = "en", second = "Play", third = "Cat"),
                Triple(first = "de", second = "Spielen", third = "Katze"),
                Triple(first = "es", second = "Jugar", third = "Gato"),
                Triple(first = "fr", second = "Jouer", third = "Chat"),
                Triple(first = "ja", second = "あそぶ", third = "ネコ"),
                Triple(first = "zh-Hans", second = "开始游戏", third = "猫"),
                Triple(first = "ko", second = "플레이", third = "고양이"),
                Triple(first = "fil", second = "Maglaro", third = "Pusa"),
                Triple(first = "sv", second = "Spela", third = "Katt"),
                Triple(first = "pt-BR", second = "Jogar", third = "Gato"),
                Triple(first = "id", second = "Main", third = "Kucing"),
            )
        val canonicalNames = context.resources.getStringArray(R.array.doodle_ids)
        val canonicalIds = canonicalNames.toSet()
        assertEquals(950, canonicalIds.size)
        val pools =
            DrawingDifficulty.entries.flatMap { difficulty ->
                val ids =
                    context.assets.open("ml/${difficulty.name.lowercase()}.txt").bufferedReader().use { it.readLines() }
                assertEquals(difficulty.classCount, ids.size)
                ids
            }
        assertEquals(950, pools.size)
        assertEquals(canonicalIds, pools.toSet())
        expected.forEach { (tag, play, cat) ->
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocales(LocaleList.forLanguageTags(tag))
            val localized = context.createConfigurationContext(configuration)
            val labels = localized.resources.getStringArray(R.array.doodle_names)
            assertEquals("Label count for $tag", canonicalIds.size, labels.size)
            assertTrue("Blank label for $tag", labels.all { it.isNotBlank() })
            assertEquals(play, localized.getString(R.string.play))
            assertEquals(cat, DoodleNames(localized).displayName("cat"))
            assertNotEquals(
                "A single drum and a drum kit need distinct labels in $tag",
                DoodleNames(localized).displayName("drum"),
                DoodleNames(localized).displayName("drum_kit"),
            )
            assertEquals(
                DoodleNames(localized).displayName("coffee pot"),
                DoodleNames(localized).displayName("COFFEE_POT"),
            )
            // Formatting must remain valid in every translation, including reordered placeholders.
            assertTrue(localized.getString(R.string.round_label, 1, 3).isNotBlank())
            assertTrue(localized.getString(R.string.time_value, 2.5).isNotBlank())
            assertTrue(localized.getString(R.string.privacy_policy).contains(context.getString(R.string.author_email)))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = requireNotNull(LocaleConfig(context).supportedLocales)
            val tags = (0 until locales.size()).map { locales[it].toLanguageTag() }.toSet()
            assertEquals(expected.map { it.first }.toSet(), tags)
        }
    }

    @Test
    fun languagePickerPersists() {
        originalLanguage = AppLanguage.selected(compose.activity)
        val languages = listOf("pt-BR" to "Jogar", "id" to "Main")
        val targets = if (originalLanguage == "pt-BR") languages.asReversed() else languages
        targets.forEach { (tag, play) ->
            compose.openOptions()
            selectAndVerify(target = tag, expected = play)
        }
    }

    private fun selectAndVerify(target: String, expected: String) {
        compose.onNodeWithTag("language_setting").performScrollTo().performClick()
        compose.onNodeWithTag("language_$target").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            AppLanguage.selected(compose.activity) == target && compose.activity.getString(R.string.play) == expected
        }
        // The options stay open in the new language, also after a restart of the activity.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("language_setting").assertExists()
        compose.tapPageBack()
        compose.onNodeWithTag("play").assertTextEquals(expected)
        assertEquals(target, AppLanguage.selected(compose.activity))
    }
}
